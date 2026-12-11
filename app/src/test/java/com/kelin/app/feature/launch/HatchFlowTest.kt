package com.kelin.app.feature.launch

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.core.session.BootstrapSession
import com.kelin.app.core.session.SessionStore
import com.kelin.app.data.bootstrap.BootstrapCoordinator
import com.kelin.app.data.local.InMemoryBootstrapLocalStore
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.domain.model.EggType
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.util.UUID

class HatchFlowTest {
    @get:Rule val folder = TemporaryFolder()
    private val firstAccount = UUID(0, 1)
    private val secondAccount = UUID(0, 2)
    private val ready = HatchAgreement(aiAccepted = true, termsDisplayed = true, noticeDisplayed = true)
    private val documents = HatchDocuments("ai-1", HatchDocument("terms-2", "Terms"), HatchDocument("notice-3", "Data"))

    @Test
    fun aiIsNotPrecheckedAndBothDocumentsMustHaveBeenShown() = runTest {
        assertFalse(HatchAgreement().aiAccepted)
        val flow = flow { _, _ -> error("Must not create without all consents") }
        for (incomplete in listOf(
            ready.copy(aiAccepted = false),
            ready.copy(termsDisplayed = false),
            ready.copy(noticeDisplayed = false),
        )) {
            assertNull(incomplete.confirmed(documents))
            assertEquals(HatchOutcome.NothingPending, flow.submit(firstAccount, EggType.WARM, incomplete, ::noRoom))
        }
        assertNull(flow.pending(firstAccount))
        assertEquals(HatchConsents("ai-1", "terms-2", "notice-3"), ready.confirmed(documents))
    }

    @Test
    fun timeoutAfterServerCommitReplaysIdenticalRequestAfterRecreationWithoutDuplicateCreation() = runTest {
        val calls = mutableListOf<HatchRequest>()
        val createdIds = mutableSetOf<String>()
        val service: HatchService = HatchService { account, request ->
            assertEquals(firstAccount, account)
            calls += request
            if (createdIds.add(request.clientId)) throw ApiRequestException(AppError.TimedOut)
        }
        val oldFlow = HatchFlow(documents, store(), service)
        assertEquals(HatchOutcome.Retry(AppError.TimedOut), oldFlow.submit(firstAccount, EggType.COLD, ready, ::noRoom))
        val pending = checkNotNull(store().read(firstAccount))
        assertFalse(pending.refreshOnly)
        val newFlow = HatchFlow(documents.copy(aiDisclosureVersion = "latest"), store(), service)
        assertEquals(HatchOutcome.NothingPending, newFlow.retry(secondAccount, ::noRoom))
        assertEquals(pending, newFlow.pending(firstAccount))
        assertNull(newFlow.pending(secondAccount))

        assertTrue(newFlow.retry(firstAccount, ::confirmedRoom) is HatchOutcome.EnterRoom)
        assertEquals(listOf(pending.request, pending.request), calls)
        assertEquals(EggType.COLD, calls.last().egg)
        assertEquals("ai-1", calls.last().consents.aiDisclosureVersion)
        assertEquals(1, createdIds.size)
        assertNull(store().read(firstAccount))
    }

    @Test
    fun confirmedCreateRefreshesAuthoritativeBootstrapWithoutSubmittingAgain() = runTest {
        var creates = 0
        val service = HatchService { _, _ -> creates++ }
        var fixture = "no_spirit"
        val start = startup { fixture }
        assertEquals(BootstrapDestination.NeedsHatch, start.open(firstAccount))
        val failed = HatchFlow(documents, store(), service).submit(firstAccount, EggType.WARM, ready) {
            BootstrapDestination.Retry(AppError.NetworkUnavailable)
        }
        assertEquals(HatchOutcome.Retry(AppError.NetworkUnavailable), failed)
        assertTrue(checkNotNull(store().read(firstAccount)).refreshOnly)

        val reopened = HatchFlow(documents, store(), service)
        assertEquals(HatchOutcome.Retry(null), reopened.retry(firstAccount) { start.open(firstAccount) })
        fixture = "just_created"
        assertTrue(reopened.retry(firstAccount) { start.open(firstAccount) } is HatchOutcome.EnterRoom)
        assertEquals(1, creates)
        assertNull(reopened.pending(firstAccount))
    }

    @Test
    fun concurrentConfirmationDoesNotStartAnotherRequest() = runTest {
        val started = CompletableDeferred<HatchRequest>()
        val finish = CompletableDeferred<Unit>()
        var creates = 0
        val flow = flow { _, request ->
            creates++
            started.complete(request)
            finish.await()
        }
        val submission = async { flow.submit(firstAccount, EggType.WILD, ready, ::confirmedRoom) }
        assertEquals(EggType.WILD, started.await().egg)
        assertEquals(HatchOutcome.Busy, flow.submit(firstAccount, EggType.WARM, ready, ::noRoom))
        assertEquals(HatchOutcome.Busy, flow.retry(firstAccount, ::noRoom))
        finish.complete(Unit)
        assertTrue(submission.await() is HatchOutcome.EnterRoom)
        assertEquals(HatchOutcome.NothingPending, flow.submit(firstAccount, EggType.WARM, ready, ::noRoom))
        assertEquals(1, creates)
    }

    @Test
    fun coldStartupWithAConfirmedRoomClearsOnlyItsOwnUncertainIntentWithoutReplaying() = runTest {
        var creates = 0
        val flow = flow { _, _ ->
            creates++
            throw ApiRequestException(AppError.TimedOut)
        }
        flow.submit(firstAccount, EggType.WARM, ready, ::noRoom)
        flow.submit(secondAccount, EggType.WILD, ready, ::noRoom)
        flow.clearAfterFreshRoom(firstAccount)
        assertNull(flow.pending(firstAccount))
        assertEquals(EggType.WILD, flow.pending(secondAccount)?.request?.egg)
        assertEquals(HatchOutcome.NothingPending, flow.retry(firstAccount, ::noRoom))
        assertEquals(2, creates)
    }

    @Test
    fun idempotencyConflictChecksBootstrapInsteadOfCreatingWithNewId() = runTest {
        var creates = 0
        val flow = flow { _, _ ->
            creates++
            throw ApiRequestException(AppError.IdempotencyConflict)
        }
        assertEquals(HatchOutcome.Retry(null), flow.submit(firstAccount, EggType.COLD, ready, ::noRoom))
        assertTrue(checkNotNull(flow.pending(firstAccount)).refreshOnly)
        assertTrue(flow.retry(firstAccount, ::confirmedRoom) is HatchOutcome.EnterRoom)
        assertEquals(1, creates)
    }

    @Test
    fun definitiveInputRejectionDoesNotLeaveAReplayableRequest() = runTest {
        val error = AppError.InvalidInput("egg")
        val flow = flow { _, _ -> throw ApiRequestException(error) }
        assertEquals(HatchOutcome.Rejected(error), flow.submit(firstAccount, EggType.COLD, ready, ::noRoom))
        assertNull(flow.pending(firstAccount))
    }

    @Test
    fun failureToPersistDoesNotIssueCreate() = runTest {
        val unavailable = object : PendingHatchStore by store() {
            override suspend fun save(accountId: UUID, pending: PendingHatch) {
                throw IOException()
            }
        }
        val flow = HatchFlow(documents, unavailable, HatchService { _, _ -> error("Not durable") })
        assertEquals(HatchOutcome.StorageUnavailable, flow.submit(firstAccount, EggType.COLD, ready, ::noRoom))
        assertNull(flow.pending(firstAccount))
    }

    @Test
    fun cancellationBeforeResponseDoesNotRefreshOrDiscardPendingIntent() = runTest {
        val started = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        var refreshes = 0
        val flow = flow { _, _ ->
            withContext(NonCancellable) {
                started.complete(Unit)
                finish.await()
            }
        }
        val submission = async {
            flow.submit(firstAccount, EggType.COLD, ready) {
                refreshes++
                confirmedRoom()
            }
        }
        started.await()
        submission.cancel()
        finish.complete(Unit)
        submission.cancelAndJoin()
        assertEquals(0, refreshes)
        assertFalse(checkNotNull(store().read(firstAccount)).refreshOnly)
    }

    @Test
    fun corruptPendingFileDoesNotCauseASecondCreate() = runTest {
        val saved = File(folder.root, "$firstAccount.json").apply { writeText("{") }
        val flow = flow { _, _ -> error("Must not replace unreadable pending intent") }
        assertEquals(HatchOutcome.StorageUnavailable, flow.submit(firstAccount, EggType.WARM, ready, ::noRoom))
        assertEquals("{", saved.readText())
    }

    private fun store() = FilePendingHatchStore(folder.root)
    private fun flow(service: HatchService) = HatchFlow(documents, store(), service)
    private suspend fun noRoom(): BootstrapDestination = BootstrapDestination.NeedsHatch
    private suspend fun confirmedRoom(): BootstrapDestination = startup { "just_created" }.open(firstAccount)

    private fun startup(fixture: () -> String): BootstrapStartup = BootstrapStartup(
        BootstrapSession(SessionStore(), InMemoryBootstrapLocalStore(), BootstrapCoordinator()) {
            val raw = checkNotNull(javaClass.getResourceAsStream("/fixtures/bootstrap/${fixture()}.json"))
                .bufferedReader().use { it.readText() }
            val envelope = KelinJson.api.decodeFromString(ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer()), raw)
            BootstrapMapper.toDomain(envelope)
        },
    )
}
