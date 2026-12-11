package com.kelin.app.feature.chat

import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asPatchApplier
import com.kelin.app.core.session.asReader
import com.kelin.app.data.chat.ChatHistoryCache
import com.kelin.app.data.chat.FakeChatService
import com.kelin.app.data.chat.FakeMessagesService
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.dto.ChatMutationResultDto
import com.kelin.app.data.network.dto.MessagesPageDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.data.network.mapper.ChatMapper
import com.kelin.app.domain.model.ChatMessageStatus
import com.kelin.app.domain.model.ChatMutationError
import com.kelin.app.domain.model.ChatRole
import com.kelin.app.domain.model.ChatSessionOverlay
import com.kelin.app.domain.rules.ChatOverlayRules
import com.kelin.app.domain.rules.ChatSettlementBan
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class ChatPatchApplyTest {
    private val json = KelinJson.api
    private val bootstrapSerializer =
        ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())
    private val chatSerializer =
        ApiEnvelopeDto.serializer(ChatMutationResultDto.serializer())
    private val messagesSerializer =
        ApiEnvelopeDto.serializer(MessagesPageDto.serializer())
    private val account = UUID.fromString("10000000-0000-4000-8000-000000000001")

    @Test
    fun sendMergesServerPatchAndCachesMessages() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val cache = ChatHistoryCache()
        val service = FakeChatService { clientId, content ->
            val envelope = json.decodeFromString(
                chatSerializer,
                readResource("fixtures/chat/ordinary_success.json"),
            )
            val turn = ChatMapper.toDomain(requireNotNull(envelope.data), envelope.serverTime)
            turn.copy(
                resource = turn.resource.copy(
                    userMessage = turn.resource.userMessage.copy(
                        clientId = clientId,
                        content = content,
                    ),
                ),
            )
        }
        val feature = ChatFeatureModel(
            session = store.asReader(),
            patchApplier = store.asPatchApplier(),
            chatService = service,
            historyCache = cache,
            accountUserId = account,
        )
        assertTrue(feature.allowsNormalChat)
        feature.submit("亮着。今天还下雨了。")

        assertEquals(2, store.snapshotVersion)
        assertEquals("/chat", service.lastPath)
        assertFalse(service.lastRequestHadOverlayField)
        assertNull(feature.mutationError)
        assertEquals(2, feature.messages.size)
        assertEquals(ChatMessageStatus.ACCEPTED, feature.messages.first { it.role == ChatRole.USER }.status)
        assertEquals(ChatMessageStatus.GENERATED, feature.messages.first { it.role == ChatRole.SPIRIT }.status)
        assertEquals(2, cache.loadCachedMessages(account).size)
        assertEquals(1, store.snapshot?.quotas?.single { it.capability == "chat" }?.used)

        val methods = ChatFeatureModel::class.java.methods.map { it.name }
        for (banned in listOf("inventSpirit", "bumpChatQuota", "writeOverlay")) {
            assertFalse(methods.any { it.contains(banned, ignoreCase = true) })
        }
        assertTrue(runCatching { ChatSettlementBan.inventSpiritReply("x") }.isFailure)
    }

    @Test
    fun queueFullBlocksFourthSubmitAndOverlayStaysOutOfMemory() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val service = FakeChatService()
        val feature = ChatFeatureModel(
            session = store.asReader(),
            patchApplier = store.asPatchApplier(),
            chatService = service,
            historyCache = ChatHistoryCache(),
            accountUserId = account,
        )
        service.failWith = ChatMutationError.NetworkUnavailable
        feature.submit("一")
        assertEquals(ChatMutationError.NetworkUnavailable, feature.mutationError)
        feature.submit("二")
        feature.submit("三")
        assertEquals(3, feature.messages.count { it.status == ChatMessageStatus.QUEUED })
        assertTrue(feature.queueIsFull)

        feature.submit("四")
        assertEquals(ChatMutationError.QueueFull, feature.mutationError)
        assertEquals(3, feature.messages.count { it.role == ChatRole.USER })
        assertEquals(emptyList<String>(), ChatOverlayRules.memoryRows(feature.sessionOverlay))
        assertTrue(
            runCatching {
                ChatSettlementBan.writeOverlayToMemoryList(ChatSessionOverlay(address = "阿年"))
            }.isFailure,
        )
        assertEquals(1, store.snapshotVersion)
    }

    @Test
    fun restoreMergesRemoteMessagesPage() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val messages = FakeMessagesService()
        val page = ChatMapper.toDomain(
            requireNotNull(
                json.decodeFromString(
                    messagesSerializer,
                    readResource("fixtures/chat/messages_page_first.json"),
                ).data,
            ),
        )
        messages.enqueue(page)
        val cache = ChatHistoryCache()
        val feature = ChatFeatureModel(
            session = store.asReader(),
            patchApplier = store.asPatchApplier(),
            chatService = FakeChatService(),
            messagesService = messages,
            historyCache = cache,
            accountUserId = account,
        )
        feature.restore()
        assertEquals("/messages?limit=30", messages.lastPath)
        assertEquals(2, feature.messages.size)
        assertEquals("cursor-page-1", feature.nextCursor)
        assertEquals(2, cache.loadCachedMessages(account).size)
    }

    @Test
    fun studyPresenceBlocksComposer() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/full_user.json"))
        val feature = ChatFeatureModel(
            session = store.asReader(),
            patchApplier = store.asPatchApplier(),
            chatService = FakeChatService(),
        )
        assertTrue(feature.allowsNormalChat)
        feature.isOffline = true
        feature.submit("离线")
        assertEquals(ChatMutationError.OfflineBlocked, feature.mutationError)
        assertEquals(0, feature.messages.size)
    }

    private fun loadBootstrap(path: String) =
        BootstrapMapper.toDomain(json.decodeFromString(bootstrapSerializer, readResource(path)))

    private fun readResource(path: String): String {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return stream.bufferedReader().use { it.readText() }
    }
}
