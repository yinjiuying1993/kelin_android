package com.kelin.app.feature.chat

import com.kelin.app.core.session.BootstrapSession
import com.kelin.app.core.session.SessionStore
import com.kelin.app.data.bootstrap.BootstrapCoordinator
import com.kelin.app.data.chat.ChatHistoryCache
import com.kelin.app.data.chat.ChatService
import com.kelin.app.data.chat.FakeChatService
import com.kelin.app.data.chat.HttpChatServices
import com.kelin.app.data.local.InMemoryBootstrapLocalStore
import com.kelin.app.data.network.AccessTokenProvider
import com.kelin.app.data.network.KelinApiClient
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.domain.model.ChatMessageStatus
import com.kelin.app.domain.model.ChatMutationError
import com.kelin.app.domain.model.ChatRole
import com.kelin.app.domain.model.ChatSessionOverlay
import com.kelin.app.domain.model.ChatContext
import com.kelin.app.domain.model.ChatSource
import com.kelin.app.domain.model.ChatTurnResult
import com.kelin.app.domain.model.RoomHostUiState
import com.kelin.app.domain.model.SessionPatch
import com.kelin.app.feature.launch.BootstrapDestination
import com.kelin.app.feature.launch.BootstrapStartup
import com.kelin.app.feature.launch.RoomChatServices
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.UUID
import java.util.concurrent.TimeUnit

class RoomChatIntegrationTest {
    private val account = UUID(1, 1)
    private val store = SessionStore()
    private lateinit var server: MockWebServer
    private lateinit var startup: BootstrapStartup
    private lateinit var services: RoomChatServices
    private val cache = ChatHistoryCache()

    @Before
    fun setup() {
        server = MockWebServer().apply { start() }
        val api = KelinApiClient(server.url("/").toUri(), AccessTokenProvider { "chat-fixture-token" })
        val http = HttpChatServices(api)
        services = RoomChatServices(http, http, cache)
        startup = BootstrapStartup(BootstrapSession(store, InMemoryBootstrapLocalStore(), BootstrapCoordinator()) {
            val dto = KelinJson.api.decodeFromString(
                ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer()), fixture("bootstrap/just_created"),
            )
            BootstrapMapper.toDomain(dto)
        })
    }

    @After
    fun stop() = server.shutdown()

    @Test
    fun retryReusesWireBodyAndPublishesServerPatchToTheRoom() = runBlocking {
        val room = startup.open(account) as BootstrapDestination.Room
        val chat = startup.chat(room.owner, services)
        reply(
            """{"ok":false,"error":{"code":"DEPENDENCY_UNAVAILABLE","message":"hidden"},"request_id":"r1","server_time":"2026-09-10T08:00:02Z"}""",
            503,
        )
        chat.submit("亮着。今天还下雨了。")
        val first = recorded()
        val originalId = cache.loadCachedMessages(account).single().clientId
        assertEquals(ChatMessageStatus.QUEUED, chat.messages.single().status)
        assertEquals(1, store.snapshotVersion)
        assertFalse(chat.messages.any { it.role == ChatRole.SPIRIT })

        val patched = fixture("chat/ordinary_success").replace(
            "\"room\": null",
            """"room": {"stage_image_key":"formed_image","letter_key":null,"text_status":"测试房间已更新","status":"home"}""",
        )
        reply(patched)
        chat.resumeQueued()
        val second = recorded()
        assertEquals("POST", second.method)
        assertEquals("/api/v1/chat", second.path)
        assertEquals("Bearer chat-fixture-token", second.getHeader("Authorization"))
        val body = second.body.readUtf8()
        assertEquals(first.body.readUtf8(), body)
        val keys = KelinJson.api.parseToJsonElement(body).jsonObject.keys
        assertEquals(setOf("client_message_id", "content", "source", "context"), keys)
        assertTrue(body.contains(originalId.toString()))
        assertEquals(originalId, chat.messages.first { it.role == ChatRole.USER }.clientId)
        assertEquals("雨下得大的时候，屋檐下会很安静。", chat.messages.first { it.role == ChatRole.SPIRIT }.content)
        assertEquals(2, store.snapshotVersion)
        val updated = startup.projectRoom(room, store.snapshots.value)?.state as RoomHostUiState.Ready
        assertEquals("测试房间已更新", updated.fourPiece?.textStatus)
    }

    @Test
    fun historyFollowsAnOpaqueCursorWithoutSendingMessagesAndStopsAtTheLastPage() = runBlocking {
        val chat = startup.chat((startup.open(account) as BootstrapDestination.Room).owner, services)
        val page = fixture("chat/messages_page_first")
        val opaque = "page+/ &=上海"
        reply(page.replace("cursor-page-1", opaque))
        chat.restore(replayQueued = false)
        assertEquals("/api/v1/messages?limit=30", recorded().path)
        assertEquals(opaque, chat.nextCursor)
        assertEquals(2, chat.messages.size)

        reply(page.replace("\"has_more\": true", "\"has_more\": false"))
        chat.loadMoreHistory()
        val request = recorded()
        assertEquals("GET", request.method)
        assertEquals(opaque, request.requestUrl?.queryParameter("cursor"))
        assertEquals(2, chat.messages.size)
        assertNull(chat.nextCursor)
        chat.loadMoreHistory()
        assertEquals(2, server.requestCount)
    }

    @Test
    fun staleChatPatchDoesNotRollbackRoomOrAppendAReply() = runBlocking {
        val room = startup.open(account) as BootstrapDestination.Room
        val chat = startup.chat(room.owner, services)
        store.apply(SessionPatch(snapshotVersion = 10))
        reply(fixture("chat/ordinary_success"))
        chat.submit("亮着。今天还下雨了。")
        assertEquals(10, store.snapshotVersion)
        assertTrue(store.needsBootstrapRefresh)
        assertEquals(ChatMutationError.Conflict, chat.mutationError)
        assertTrue(chat.messages.none { it.role == ChatRole.SPIRIT })
    }

    @Test
    fun aPreviousAccountsChatModelCannotPostOrProjectTheNewRoom() = runBlocking {
        val room = startup.open(account) as BootstrapDestination.Room
        val oldChat = startup.chat(room.owner, services)
        startup.open(UUID(1, 2))
        oldChat.submit("旧账号")
        oldChat.restore(replayQueued = false)
        assertEquals(0, server.requestCount)
        assertEquals(ChatMutationError.NotAllowed, oldChat.mutationError)
        assertNull(startup.projectRoom(room, store.snapshot))
    }

    @Test
    fun generatingAllowsQueueingButDoesNotStartConcurrentSends() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val complete = CompletableDeferred<Unit>()
        val order = mutableListOf<String>()
        val fake = FakeChatService()
        val delayed = object : ChatService {
            override suspend fun sendMessage(
                clientMessageId: UUID,
                content: String,
                context: ChatContext,
                source: ChatSource,
                overlay: ChatSessionOverlay,
            ): ChatTurnResult {
                order += content
                if (order.size == 1) {
                    started.complete(Unit)
                    complete.await()
                }
                return fake.sendMessage(clientMessageId, content, context, source, overlay)
            }
        }
        val chat = startup.chat((startup.open(account) as BootstrapDestination.Room).owner, services.copy(chat = delayed))
        val generating = launch { chat.submit("第一条") }
        started.await()
        assertTrue(chat.isGenerating)
        chat.submit("第二条")
        assertEquals(listOf("第一条"), order)
        assertEquals(ChatMessageStatus.QUEUED, chat.messages.single { it.content == "第二条" }.status)
        complete.complete(Unit)
        generating.join()
        assertEquals(listOf("第一条", "第二条"), order)
        assertFalse(chat.isGenerating)
    }

    private fun recorded() = checkNotNull(server.takeRequest(2, TimeUnit.SECONDS))
    private fun reply(body: String, status: Int = 200) {
        server.enqueue(MockResponse().setResponseCode(status).setBody(body))
    }
    private fun fixture(path: String): String =
        checkNotNull(javaClass.getResourceAsStream("/fixtures/$path.json")).bufferedReader().use { it.readText() }
}
