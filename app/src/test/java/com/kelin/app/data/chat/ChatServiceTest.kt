package com.kelin.app.data.chat

import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.ChatMutationResultDto
import com.kelin.app.data.network.dto.ChatRequestDto
import com.kelin.app.data.network.dto.MessagesPageDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.ChatMapper
import com.kelin.app.domain.model.ChatContext
import com.kelin.app.domain.model.ChatSessionOverlay
import com.kelin.app.domain.model.ChatSource
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class ChatServiceTest {
    private val json = KelinJson.api
    private val chatSerializer = ApiEnvelopeDto.serializer(ChatMutationResultDto.serializer())
    private val messagesSerializer = ApiEnvelopeDto.serializer(MessagesPageDto.serializer())

    @Test
    fun requestBodyHasNoOverlayFields() {
        val clientId = UUID.fromString("00000000-0000-4000-8000-0000000000a1")
        val body = ChatPaths.createBody(
            clientMessageId = clientId,
            content = "以后叫我阿年",
            context = ChatContext(
                timezone = "Asia/Shanghai",
                localHour = 8,
                weather = "rain",
            ),
        )
        val encoded = json.encodeToJsonElement(ChatRequestDto.serializer(), body) as JsonObject
        assertEquals(clientId.toString(), encoded.getValue("client_message_id").jsonPrimitive.content)
        assertEquals("text", encoded.getValue("source").jsonPrimitive.content)
        assertFalse(encoded.containsKey("overlay"))
        assertFalse(encoded.containsKey("address"))
        assertFalse(encoded.containsKey("do_not_remember"))
        assertFalse(encoded.containsKey("forbidden_address"))
        assertFalse(encoded.containsKey("correction"))
        assertEquals("/chat", ChatPaths.CREATE_PATH)
        assertEquals("/messages?limit=30", ChatPaths.messagesPath())
        assertEquals(
            "/messages?limit=30&cursor=cursor-page-1",
            ChatPaths.messagesPath(cursor = "cursor-page-1"),
        )
    }

    @Test
    fun fixtureMapsChatTurnAndMessagesPage() {
        val chatEnvelope = json.decodeFromString(
            chatSerializer,
            readResource("fixtures/chat/ordinary_success.json"),
        )
        val turn = ChatMapper.toDomain(
            requireNotNull(chatEnvelope.data),
            serverTime = chatEnvelope.serverTime,
        )
        assertEquals("亮着。今天还下雨了。", turn.resource.userMessage.content)
        assertEquals("雨下得大的时候，屋檐下会很安静。", turn.resource.spiritMessage.content)
        assertEquals("stub", turn.resource.generationSource)
        assertEquals(2, turn.patch.snapshotVersion)
        assertEquals(1, turn.patch.quotas!!.single { it.capability == "chat" }.used)

        val messagesEnvelope = json.decodeFromString(
            messagesSerializer,
            readResource("fixtures/chat/messages_page_first.json"),
        )
        val page = ChatMapper.toDomain(requireNotNull(messagesEnvelope.data))
        assertEquals(2, page.items.size)
        assertEquals("cursor-page-1", page.nextCursor)
        assertTrue(page.hasMore)
        assertEquals("知道了，阿年。", page.items.first().content)
    }

    @Test
    fun fakeServiceKeepsOverlayOffWire() = runTest {
        val service = FakeChatService()
        val overlay = ChatSessionOverlay(address = "阿年")
        val result = service.sendMessage(
            clientMessageId = UUID.fromString("00000000-0000-4000-8000-0000000000a1"),
            content = "你好",
            context = ChatContext(timezone = "Asia/Shanghai", localHour = 9, weather = "clear"),
            source = ChatSource.TEXT,
            overlay = overlay,
        )
        assertEquals("/chat", service.lastPath)
        assertEquals(overlay, service.lastOverlay)
        assertFalse(service.lastRequestHadOverlayField)
        assertEquals("你好", result.resource.userMessage.content)
        assertNull(result.resource.spiritMessage.sourceRefs.firstOrNull())
    }

    private fun readResource(path: String): String {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return stream.bufferedReader().use { it.readText() }
    }
}
