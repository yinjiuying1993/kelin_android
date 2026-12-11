package com.kelin.app.data.local

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.core.session.BootstrapOpenResult
import com.kelin.app.core.session.BootstrapSession
import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asPatchApplier
import com.kelin.app.core.session.asReader
import com.kelin.app.data.auth.AuthApi
import com.kelin.app.data.auth.AuthSession
import com.kelin.app.data.auth.AuthSessionStore
import com.kelin.app.data.auth.SupabaseSessionManager
import com.kelin.app.data.bootstrap.BootstrapCoordinator
import com.kelin.app.data.chat.ChatService
import com.kelin.app.data.chat.FakeChatService
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.data.sync.PendingOperation
import com.kelin.app.data.sync.PendingOperationKind
import com.kelin.app.data.sync.PendingOperationState
import com.kelin.app.data.sync.PendingReplayResult
import com.kelin.app.data.sync.SyncCoordinator
import com.kelin.app.domain.model.ChatContext
import com.kelin.app.domain.model.ChatMessage
import com.kelin.app.domain.model.ChatMessageStatus
import com.kelin.app.domain.model.ChatMutationError
import com.kelin.app.domain.model.ChatRole
import com.kelin.app.domain.model.ChatSource
import com.kelin.app.domain.model.ChatSessionOverlay
import com.kelin.app.domain.model.ChatTurnResult
import com.kelin.app.feature.chat.ChatFeatureModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.time.Instant
import java.util.UUID

class AccountDiskStorageTest {
    @get:Rule val folder = TemporaryFolder()
    private val alice = UUID(0, 1)
    private val bob = UUID(0, 2)

    @Test
    fun coldOfflineStartupUsesOnlyTheMatchingSnapshotFromDisk() = runTest {
        val snapshot = fixture("full_user")
        AccountDiskStorage(folder.root).bootstrap.upsert(alice, snapshot)
        val disk = AccountDiskStorage(folder.root)
        val projection = SessionStore()
        val session = BootstrapSession(projection, disk.bootstrap, BootstrapCoordinator()) {
            throw ApiRequestException(AppError.NetworkUnavailable)
        }

        assertEquals(snapshot, (session.open(alice) as BootstrapOpenResult.CachedFallback).snapshot)
        assertEquals(snapshot, projection.snapshot)
        assertTrue(session.isOffline)
        assertTrue(runCatching { session.open(bob) }.exceptionOrNull() is ApiRequestException)
        assertNull(projection.snapshot)
        assertEquals(snapshot, disk.bootstrap.fetch(alice))
    }

    @Test
    fun messageCacheSurvivesReopenWithoutDroppingUnsettledRowsOrMixingAccounts() = runTest {
        val source = AccountDiskStorage(folder.root)
        val history = (1..55).map { message(it, ChatMessageStatus.ACCEPTED) }
        val draft = message(0, ChatMessageStatus.SENDING).copy(outboundContext = ChatContext("Asia/Shanghai", 8, "unknown"))
        source.chatHistory.persistMessages(history + draft, alice)
        source.chatHistory.persistMessages(listOf(message(0, ChatMessageStatus.FAILED)), bob)

        val reopened = AccountDiskStorage(folder.root)
        val cached = reopened.chatHistory.loadCachedMessages(alice)
        assertEquals(draft, cached.first())
        assertEquals(history.takeLast(50), cached.drop(1))
        assertEquals(ChatMessageStatus.FAILED, reopened.chatHistory.loadCachedMessages(bob).single().status)
    }

    @Test
    fun chatRestoresTheSameOutboundContextAndIdWithoutPersistingItsOverlay() = runTest {
        val firstContext = ChatContext("Asia/Shanghai", 8, "unknown")
        val cached = AccountDiskStorage(folder.root)
        val firstProjection = SessionStore().apply { replace(fixture("just_created")) }
        val first = ChatFeatureModel(
            firstProjection.asReader(), firstProjection.asPatchApplier(),
            chatService = FakeChatService().apply { failWith = ChatMutationError.NetworkUnavailable },
            historyCache = cached.chatHistory, accountUserId = alice, makeContext = { firstContext },
        )
        first.submit("你好")
        val pending = cached.chatHistory.loadCachedMessages(alice).single()
        assertEquals(ChatMessageStatus.QUEUED, pending.status)

        val newProjection = SessionStore().apply { replace(fixture("just_created")) }
        val service = object : ChatService {
            override suspend fun sendMessage(
                clientMessageId: UUID,
                content: String,
                context: ChatContext,
                source: ChatSource,
                overlay: ChatSessionOverlay,
            ): ChatTurnResult {
                assertEquals(pending.clientId, clientMessageId)
                assertEquals(pending.content, content)
                assertEquals(firstContext, context)
                assertEquals(ChatSessionOverlay.EMPTY, overlay)
                return FakeChatService().sendMessage(clientMessageId, content, context, source, overlay)
            }
        }
        val reopened = AccountDiskStorage(folder.root)
        ChatFeatureModel(
            newProjection.asReader(), newProjection.asPatchApplier(), chatService = service,
            historyCache = reopened.chatHistory, accountUserId = alice,
            makeContext = { error("Do not recompute the request") },
        ).restore()
        val accepted = reopened.chatHistory.loadCachedMessages(alice).first { it.role == ChatRole.USER }
        assertEquals(ChatMessageStatus.ACCEPTED, accepted.status)
        assertEquals(pending.clientId, accepted.clientId)
        assertNull(accepted.outboundContext)
    }

    @Test
    fun replayAfterReopenUsesTheOriginalIdAndExactRequestBytes() = runTest {
        val firstStore = AccountDiskStorage(folder.root).pending
        val interrupted = operation(alice).copy(state = PendingOperationState.IN_FLIGHT)
        firstStore.upsert(interrupted)
        firstStore.upsert(interrupted.copy(clientId = UUID(9, 9), payload = byteArrayOf(99)))
        firstStore.upsert(operation(bob))
        val reopened = AccountDiskStorage(folder.root).pending
        val replayed = mutableListOf<PendingOperation>()
        val coordinator = SyncCoordinator(reopened, { record ->
            replayed += record
            PendingReplayResult.Success
        }, this)
        coordinator.accountUserId = alice
        coordinator.resumePendingOperations()

        assertEquals(interrupted.id, replayed.single().id)
        assertEquals(interrupted.clientId, replayed.single().clientId)
        assertArrayEquals(interrupted.payload, replayed.single().payload)
        assertTrue(reopened.fetch(alice).isEmpty())
        assertEquals(operation(bob), reopened.fetch(bob).single())
    }

    @Test
    fun switchOrSignOutStopsLateReplayAndCannotRecreateTheClearedQueue() = runTest {
        val disk = AccountDiskStorage(folder.root)
        disk.pending.upsert(operation(alice))
        disk.pending.upsert(operation(alice).copy(id = UUID(2, 2)))
        disk.pending.upsert(operation(bob))
        val started = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        val attempts = mutableListOf<UUID>()
        val coordinator = SyncCoordinator(disk.pending, { record ->
            attempts += record.accountUserId
            if (record.accountUserId == alice) {
                withContext(NonCancellable) {
                    started.complete(Unit)
                    finish.await()
                }
                PendingReplayResult.RetryableFailure("NETWORK")
            } else {
                PendingReplayResult.Success
            }
        }, this)
        coordinator.accountUserId = alice
        val previous = launch { coordinator.resumePendingOperations() }
        started.await()
        coordinator.accountUserId = bob
        disk.clearAccount(alice)
        finish.complete(Unit)
        previous.join()
        coordinator.resumePendingOperations()

        assertEquals(listOf(alice, bob), attempts)
        assertTrue(disk.pending.fetch(alice).isEmpty())
        assertTrue(disk.pending.fetch(bob).isEmpty())
    }

    @Test
    fun signOutClearsPrivateDiskBeforeTheRemoteCallEvenIfOffline() = runTest {
        val disk = AccountDiskStorage(folder.root)
        disk.bootstrap.upsert(alice, fixture("full_user"))
        disk.chatHistory.persistMessages(listOf(message(0, ChatMessageStatus.ACCEPTED)), alice)
        disk.pending.upsert(operation(alice))
        disk.pending.upsert(operation(bob))
        val partial = File(folder.root, "$alice.tmp").apply { writeText("interrupted") }
        val credential = AuthSession(alice.toString(), "access-test", "refresh-test", Long.MAX_VALUE)
        val authStore = object : AuthSessionStore {
            var stored: AuthSession? = credential
            override suspend fun load(): AuthSession? = stored
            override suspend fun save(session: AuthSession) { stored = session }
            override suspend fun clear() { stored = null }
        }
        val api = object : AuthApi {
            override suspend fun signInAnonymously(): AuthSession = error("Unexpected sign-in")
            override suspend fun refresh(refreshToken: String): AuthSession = error("Unexpected refresh")
            override suspend fun signOut(accessToken: String) {
                assertNull(authStore.stored)
                assertNull(disk.bootstrap.fetch(alice))
                assertTrue(disk.chatHistory.loadCachedMessages(alice).isEmpty())
                assertTrue(disk.pending.fetch(alice).isEmpty())
                assertFalse(partial.exists())
                throw ApiRequestException(AppError.NetworkUnavailable)
            }
        }
        val auth = SupabaseSessionManager(api, authStore, this, onAccountCleared = disk::clearAccount)
        assertTrue(runCatching { auth.signOut() }.exceptionOrNull() is ApiRequestException)
        assertEquals(operation(bob), disk.pending.fetch(bob).single())
    }

    @Test
    fun copiedOrInterruptedAccountFilesNeverBecomeAnotherAccountsCacheOrReplay() = runTest {
        val disk = AccountDiskStorage(folder.root)
        disk.bootstrap.upsert(alice, fixture("full_user"))
        disk.pending.upsert(operation(alice))
        val aliceFile = File(folder.root, "$alice.json")
        val bobFile = File(folder.root, "$bob.json")
        aliceFile.copyTo(bobFile)
        File(folder.root, "$alice.tmp").writeText("{")

        assertEquals(operation(alice), disk.pending.fetch(alice).single())
        assertTrue(runCatching { disk.pending.fetch(bob) }.exceptionOrNull() is IOException)
        val projection = SessionStore()
        val remote = fixture("no_spirit")
        val session = BootstrapSession(projection, disk.bootstrap, BootstrapCoordinator()) { remote }
        assertEquals(BootstrapOpenResult.Fresh(remote), session.open(bob) { error("Another account's cache") })
        assertEquals(remote, projection.snapshot)
        assertArrayEquals(aliceFile.readBytes(), bobFile.readBytes()) // A fresh response cannot silently replace the unreadable journal.
    }

    private fun fixture(name: String) = BootstrapMapper.toDomain(
        KelinJson.api.decodeFromString(
            ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer()),
            checkNotNull(javaClass.getResourceAsStream("/fixtures/bootstrap/$name.json")).bufferedReader().use { it.readText() },
        ),
    )

    private fun message(index: Int, status: ChatMessageStatus) = ChatMessage(
        UUID(0, index.toLong()), UUID(1, index.toLong()), ChatRole.USER, "message-$index",
        ChatSource.TEXT, status, createdAt = Instant.ofEpochSecond(index.toLong()).toString(),
    )

    private fun operation(account: UUID) = PendingOperation(
        UUID(2, 1), account, PendingOperationKind.CHAT, UUID(3, 1),
        byteArrayOf(7, 0, -42), Instant.EPOCH,
    )
}
