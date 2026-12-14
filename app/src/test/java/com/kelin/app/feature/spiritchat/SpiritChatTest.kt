package com.kelin.app.feature.spiritchat

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asReader
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.data.spiritchat.SpiritChatClearQueue
import com.kelin.app.data.spiritchat.SpiritChatMapper
import com.kelin.app.data.spiritchat.SpiritChatPaths
import com.kelin.app.data.spiritchat.SpiritChatReadGate
import com.kelin.app.data.spiritchat.SpiritChatSendQueue
import com.kelin.app.data.spiritchat.SpiritChatService
import com.kelin.app.data.spiritchat.SpiritChatSocket
import com.kelin.app.data.spiritchat.SpiritChatSocketListener
import com.kelin.app.domain.model.BootstrapSnapshot
import com.kelin.app.domain.model.SpiritChatMessage
import com.kelin.app.domain.model.SpiritChatMessagePage
import com.kelin.app.domain.model.SpiritChatOpenResult
import com.kelin.app.domain.model.SpiritChatSocketEvent
import com.kelin.app.domain.model.SpiritChatThreadPage
import com.kelin.app.domain.model.SpiritChatThreadSummary
import com.kelin.app.domain.rules.SpiritChatCloseRules
import com.kelin.app.domain.rules.SpiritChatSendRules
import com.kelin.app.feature.ask.AskSpiritProfileModel
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URI
import java.util.UUID

class SpiritChatTest {
    private val json = KelinJson.api
    private val peerSpiritId = UUID.fromString("20000000-0000-4000-8000-0000000000A1")
    private val threadId = UUID.fromString("30000000-0000-4000-8000-0000000000B2")
    private val clientId = UUID.fromString("40000000-0000-4000-8000-0000000000C3")
    private val messageId1 = UUID.fromString("50000000-0000-4000-8000-000000000001")
    private val messageId2 = UUID.fromString("50000000-0000-4000-8000-000000000002")

    @Test
    fun pathsAndStreamUrlMatchBriefContract() {
        assertEquals("/spirit-chats?limit=30", SpiritChatPaths.listPath())
        assertEquals("/spirit-chats?limit=30&cursor=c1", SpiritChatPaths.listPath(cursor = "c1"))
        assertEquals(
            "/spirit-chats/by-spirit/20000000-0000-4000-8000-0000000000a1?limit=30",
            SpiritChatPaths.openBySpiritPath(peerSpiritId),
        )
        assertEquals(
            "/spirit-chats/30000000-0000-4000-8000-0000000000b2/messages?limit=30",
            SpiritChatPaths.messagesPath(threadId),
        )
        assertEquals(
            "/spirit-chats/30000000-0000-4000-8000-0000000000b2/messages?limit=30&cursor=next-2",
            SpiritChatPaths.messagesPath(threadId, cursor = "next-2"),
        )
        assertEquals(
            "wss://api.kelin.example/api/v1/spirit-chats/stream",
            SpiritChatPaths.streamUrl(URI("https://api.kelin.example/")),
        )
        assertEquals(
            "ws://10.0.2.2:8000/api/v1/spirit-chats/stream",
            SpiritChatPaths.streamUrl(URI("http://10.0.2.2:8000")),
        )
    }

    @Test
    fun websocketFramesEncodeAndDecodeCorrectly() {
        assertEquals("""{"type":"ping"}""", SpiritChatMapper.encodePing())

        val sendFrame = SpiritChatMapper.encodeSend(clientId, peerSpiritId, "你好")
        assertTrue(sendFrame.contains(""""type":"message.send""""))
        assertTrue(sendFrame.contains(""""client_id":"40000000-0000-4000-8000-0000000000c3""""))
        assertTrue(sendFrame.contains(""""peer_spirit_id":"20000000-0000-4000-8000-0000000000a1""""))

        val readFrame = SpiritChatMapper.encodeRead(threadId)
        assertTrue(readFrame.contains(""""type":"thread.read""""))
        assertTrue(readFrame.contains(""""thread_id":"30000000-0000-4000-8000-0000000000b2""""))

        val clearFrame = SpiritChatMapper.encodeClear(clientId, threadId)
        assertTrue(clearFrame.contains(""""type":"thread.clear""""))
        assertTrue(clearFrame.contains(""""client_id":"40000000-0000-4000-8000-0000000000c3""""))

        val ackSuccess = SpiritChatMapper.decodeSocketEvent(
            """
            {
              "type": "message.ack",
              "event_id": "$clientId",
              "thread_id": "$threadId",
              "data": {
                "message_id": "$messageId1",
                "seq": 3,
                "text": "你好",
                "created_at": "2026-12-11T07:00:00Z",
                "peer_spirit_id": "$peerSpiritId",
                "display_name": "雾生",
                "avatar_url": null,
                "available": true
              }
            }
            """.trimIndent(),
        ) as SpiritChatSocketEvent.MessageAckSuccess
        assertEquals(clientId, ackSuccess.eventId)
        assertEquals(threadId, ackSuccess.threadId)
        assertEquals(3, ackSuccess.seq)
        assertTrue(ackSuccess.available)

        val ackError = SpiritChatMapper.decodeSocketEvent(
            """
            {
              "type": "message.ack",
              "event_id": "$clientId",
              "data": { "error": { "code": "MODERATION_REJECTED" } }
            }
            """.trimIndent(),
        ) as SpiritChatSocketEvent.MessageAckError
        assertEquals("MODERATION_REJECTED", ackError.code)

        val updated = SpiritChatMapper.decodeSocketEvent(
            """
            {
              "type": "thread.updated",
              "thread_id": "$threadId",
              "data": { "hidden": true, "unread": 0 }
            }
            """.trimIndent(),
        ) as SpiritChatSocketEvent.ThreadUpdated
        assertEquals(true, updated.hidden)
        assertEquals(0, updated.unread)
    }

    @Test
    fun closeAndBackoffRulesMatchBrief() {
        assertTrue(SpiritChatCloseRules.shouldRefreshTokenOnHttpStatus(401))
        assertTrue(SpiritChatCloseRules.shouldRefreshTokenOnHttpStatus(403))
        assertFalse(SpiritChatCloseRules.shouldRefreshTokenOnHttpStatus(500))

        assertTrue(SpiritChatCloseRules.shouldSuspendOnClose(1000, isLocalDisconnect = false))
        assertFalse(SpiritChatCloseRules.shouldSuspendOnClose(1000, isLocalDisconnect = true))
        assertTrue(SpiritChatCloseRules.shouldRefreshTokenOnClose(4402))
        assertFalse(SpiritChatCloseRules.shouldRefreshTokenOnClose(4403))

        assertEquals(1_000L, SpiritChatCloseRules.reconnectDelayMillis(0))
        assertEquals(2_000L, SpiritChatCloseRules.reconnectDelayMillis(1))
        assertEquals(4_000L, SpiritChatCloseRules.reconnectDelayMillis(2))
        assertEquals(8_000L, SpiritChatCloseRules.reconnectDelayMillis(3))
        assertEquals(15_000L, SpiritChatCloseRules.reconnectDelayMillis(4))
        assertEquals(15_000L, SpiritChatCloseRules.reconnectDelayMillis(9))
    }

    @Test
    fun listModelPaginatesWithDedupeAndClearQueueIdempotency() = runTest {
        val service = FakeSpiritChatService()
        val socket = FakeSpiritChatSocket()
        val otherThread = UUID.fromString("30000000-0000-4000-8000-0000000000b9")
        service.listPages += SpiritChatThreadPage(
            items = listOf(threadSummary(threadId, "雾生", unread = 2)),
            unreadTotal = 2,
            hasMore = true,
            nextCursor = "page-2",
        )
        service.listPages += SpiritChatThreadPage(
            items = listOf(
                threadSummary(threadId, "雾生", unread = 2), // duplicate should be deduped
                threadSummary(otherThread, "素纸", unread = 1),
            ),
            unreadTotal = 3,
            hasMore = false,
            nextCursor = null,
        )

        val model = SpiritChatListModel(sessionWithSpirit(), service, socket, idGenerator = { clientId })
        model.load()
        assertEquals(listOf(threadId), model.items.map { it.threadId })
        assertTrue(model.hasMore)

        model.loadMore()
        assertEquals(listOf(threadId, otherThread), model.items.map { it.threadId })
        assertFalse(model.hasMore)

        val firstClearId = model.clearThread(threadId)
        val duplicateClearId = model.clearThread(threadId)
        assertEquals(clientId, firstClearId)
        assertEquals(firstClearId, duplicateClearId)
        assertTrue(socket.clearQueue.contains(threadId))

        model.handleEvent(
            SpiritChatSocketEvent.ThreadUpdated(
                threadId = threadId,
                hidden = true,
                unread = 0,
                peerSpiritId = null,
                displayName = null,
                avatarUrl = null,
                ownAvatarUrl = null,
                available = null,
                text = null,
                createdAt = null,
            ),
        )
        assertFalse(socket.clearQueue.contains(threadId))
        assertEquals(listOf(otherThread), model.items.map { it.threadId })
    }

    @Test
    fun conversationModelOpensLoadsMessagesSendsReadOnceAndHandlesAckReplayAndRollback() = runTest {
        val service = FakeSpiritChatService()
        val socket = FakeSpiritChatSocket()
        service.openResult = SpiritChatOpenResult(
            threadId = threadId,
            peerAvailable = true,
            displayName = "雾生",
            avatarUrl = null,
            ownDisplayName = "我方精灵",
            ownAvatarUrl = null,
            messages = listOf(SpiritChatMessage(messageId1, seq = 1, mine = false, text = "你好", createdAt = "2026-12-11T07:00:00Z")),
            hasMore = false,
            nextCursor = null,
        )
        service.messagePages += SpiritChatMessagePage(
            items = listOf(SpiritChatMessage(messageId1, seq = 1, mine = false, text = "你好", createdAt = "2026-12-11T07:00:00Z")),
            hasMore = true,
            nextCursor = "older-1",
        )

        val model = SpiritChatModel(
            peerSpiritId = peerSpiritId,
            session = sessionWithSpirit(),
            service = service,
            socket = socket,
            idGenerator = { clientId },
        )
        model.load()
        assertEquals(threadId, model.threadId)
        assertEquals(1, service.listMessagesCalls.size)
        assertEquals(listOf(threadId), socket.sentReads)

        // Read gate prevents duplicate thread.read on the same connection
        model.sendReadIfVisible()
        assertEquals(1, socket.sentReads.size)

        // Send a message -> optimistic pending bubble + send queue
        model.updateDraft("  请教一下泡茶  ")
        val sentId = model.send()
        assertEquals(clientId, sentId)
        assertEquals("", model.draftText)
        assertEquals(2, model.messages.size)
        assertTrue(model.messages.last().isPending)
        assertNotNull(socket.sendQueue.get(clientId))

        // Replayable error keeps pending bubble and immediately resends with same client_id
        model.handleEvent(SpiritChatSocketEvent.MessageAckError(clientId, threadId, "IDEMPOTENCY_IN_PROGRESS"))
        assertEquals(2, socket.sentMessages.size)
        assertEquals(clientId, socket.sentMessages.last().first)
        assertTrue(model.messages.last().isPending)

        // Successful ack promotes pending bubble and clears queue
        model.handleEvent(
            SpiritChatSocketEvent.MessageAckSuccess(
                eventId = clientId,
                threadId = threadId,
                messageId = messageId2,
                seq = 2,
                text = "请教一下泡茶",
                createdAt = "2026-12-11T07:01:00Z",
                peerSpiritId = peerSpiritId,
                displayName = "雾生",
                avatarUrl = null,
                available = true,
            ),
        )
        assertNull(socket.sendQueue.get(clientId))
        assertEquals(listOf(1, 2), model.messages.map { it.seq })
        assertFalse(model.messages.any { it.isPending })

        // Non-replayable MODERATION_REJECTED removes pending bubble and restores draft
        val rejectedId = UUID.fromString("40000000-0000-4000-8000-0000000000d9")
        val model2 = SpiritChatModel(peerSpiritId, sessionWithSpirit(), service, socket, idGenerator = { rejectedId })
        model2.load()
        model2.updateDraft("违规内容")
        model2.send()
        model2.handleEvent(SpiritChatSocketEvent.MessageAckError(rejectedId, threadId, "MODERATION_REJECTED"))
        assertEquals("违规内容", model2.draftText)
        assertEquals("这句话不能发", model2.sendErrorMessage)
        assertFalse(model2.messages.any { it.pendingClientId == rejectedId })

        // Non-replayable SPIRIT_UNAVAILABLE also marks peerAvailable = false
        val unavailableId = UUID.fromString("40000000-0000-4000-8000-0000000000da")
        val model3 = SpiritChatModel(peerSpiritId, sessionWithSpirit(), service, socket, idGenerator = { unavailableId })
        model3.load()
        model3.updateDraft("还在吗")
        model3.send()
        model3.handleEvent(SpiritChatSocketEvent.MessageAckError(unavailableId, threadId, "SPIRIT_UNAVAILABLE"))
        assertFalse(model3.peerAvailable)
        assertEquals("这次没有送出", model3.sendErrorMessage)
        assertEquals("还在吗", model3.draftText)
    }

    @Test
    fun openNotFoundMarksMissingAndAskSpiritProfileEntryRespectsGate() = runTest {
        val service = FakeSpiritChatService().apply { openFailure = AppError.NotFound }
        val model = SpiritChatModel(peerSpiritId, sessionWithSpirit(), service)
        model.load()
        assertTrue(model.missing)
        assertFalse(model.peerAvailable)
        assertFalse(model.canSend)

        val nonOfficialProfile = AskSpiritProfileModel(peerSpiritId, sessionWithSpirit(), official = false)
        assertEquals(peerSpiritId, nonOfficialProfile.chatTargetSpiritId())

        val officialProfile = AskSpiritProfileModel(peerSpiritId, sessionWithSpirit(), official = true)
        assertNull(officialProfile.chatTargetSpiritId())

        assertTrue(SpiritChatSendRules.replays("IDEMPOTENCY_IN_PROGRESS"))
        assertTrue(SpiritChatSendRules.replays("PROVIDER_TIMEOUT"))
        assertTrue(SpiritChatSendRules.replays("DEPENDENCY_UNAVAILABLE"))
        assertFalse(SpiritChatSendRules.replays("MODERATION_REJECTED"))
    }

    private fun threadSummary(id: UUID, name: String, unread: Int) = SpiritChatThreadSummary(
        threadId = id,
        spiritId = peerSpiritId,
        displayName = name,
        avatarUrl = null,
        peerAvailable = true,
        text = "最新消息",
        createdAt = "2026-12-11T07:00:00Z",
        unread = unread,
    )

    private fun sessionWithSpirit() = SessionStore().also {
        val envelope = ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream("fixtures/bootstrap/just_created.json"))
        val snapshot: BootstrapSnapshot = BootstrapMapper.toDomain(
            json.decodeFromString(envelope, stream.bufferedReader().use { r -> r.readText() }),
        )
        it.replace(snapshot)
    }.asReader()

    private class FakeSpiritChatService : SpiritChatService {
        val listPages = ArrayDeque<SpiritChatThreadPage>()
        val messagePages = ArrayDeque<SpiritChatMessagePage>()
        val listMessagesCalls = mutableListOf<Pair<UUID, String?>>()
        var openResult: SpiritChatOpenResult? = null
        var openFailure: AppError? = null

        override suspend fun listThreads(cursor: String?): SpiritChatThreadPage =
            listPages.removeFirstOrNull() ?: SpiritChatThreadPage(emptyList(), 0, false, null)

        override suspend fun openBySpirit(spiritId: UUID): SpiritChatOpenResult {
            openFailure?.let { throw ApiRequestException(it) }
            return requireNotNull(openResult)
        }

        override suspend fun listMessages(threadId: UUID, cursor: String?): SpiritChatMessagePage {
            listMessagesCalls += threadId to cursor
            return messagePages.removeFirstOrNull() ?: SpiritChatMessagePage(emptyList(), false, null)
        }
    }

    private class FakeSpiritChatSocket : SpiritChatSocket {
        override var isConnected: Boolean = true
        override var isSuspended: Boolean = false
        override val sendQueue: SpiritChatSendQueue = SpiritChatSendQueue()
        override val clearQueue: SpiritChatClearQueue = SpiritChatClearQueue()
        override val readGate: SpiritChatReadGate = SpiritChatReadGate()

        val sentMessages = mutableListOf<Triple<UUID, UUID, String>>()
        val sentReads = mutableListOf<UUID>()
        val sentClears = mutableListOf<Pair<UUID, UUID>>()
        private val listeners = mutableListOf<SpiritChatSocketListener>()

        override fun connect() { isConnected = true }
        override fun disconnect() { isConnected = false }

        override fun sendMessage(clientId: UUID, peerSpiritId: UUID, text: String): Boolean {
            sentMessages += Triple(clientId, peerSpiritId, text)
            return true
        }

        override fun sendRead(threadId: UUID): Boolean {
            if (!readGate.shouldSend(threadId)) return false
            readGate.markSent(threadId)
            sentReads += threadId
            return true
        }

        override fun sendClear(clientId: UUID, threadId: UUID): Boolean {
            sentClears += clientId to threadId
            return true
        }

        override fun flushPendingSends() = Unit
        override fun flushPendingClears() = Unit
        override fun addListener(listener: SpiritChatSocketListener) { listeners += listener }
        override fun removeListener(listener: SpiritChatSocketListener) { listeners -= listener }
    }
}
