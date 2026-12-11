package com.kelin.app.data.social

import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.VisitCardReplyRequestDto
import com.kelin.app.data.network.dto.VisitCardReplyResultDto
import com.kelin.app.data.network.dto.VisitCardSealedDto
import com.kelin.app.data.network.dto.VisitFootprintPageDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.domain.model.VisitCardBox
import com.kelin.app.domain.model.VisitCardReplyDraft
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.UUID

class VisitCardServiceTest {
    private val json = KelinJson.api

    @Test
    fun replyBodyIsTextOnly() {
        val clientId = UUID.fromString("40000000-0000-4000-8000-0000000000c1")
        val body = VisitCardPaths.replyBody(clientId, VisitCardReplyDraft(body = "灯给你留着。"))
        val encoded = json.encodeToJsonElement(VisitCardReplyRequestDto.serializer(), body) as JsonObject
        assertEquals(clientId.toString(), encoded.getValue("client_id").jsonPrimitive.content)
        assertEquals("灯给你留着。", encoded.getValue("body").jsonPrimitive.content)
        assertFalse(encoded.containsKey("voice_key"))
        assertFalse(encoded.containsKey("image_key"))
        assertFalse(encoded.containsKey("memory"))
        assertEquals(
            "/visit-cards?box=inbox&limit=20",
            VisitCardPaths.listPath(VisitCardBox.INBOX),
        )
    }

    @Test
    fun fixturesStayOnThePublicCard() {
        val page = VisitCardMapper.toDomain(
            requireNotNull(
                json.decodeFromString(
                    ApiEnvelopeDto.serializer(VisitFootprintPageDto.serializer()),
                    readResource("fixtures/visit_cards/inbox.json"),
                ).data,
            ),
        )
        assertEquals("路过你家，灯还亮着。", page.items.single().body)
        assertNull(page.nextCursor)

        val detail = VisitCardMapper.toDomain(
            requireNotNull(
                json.decodeFromString(
                    ApiEnvelopeDto.serializer(VisitCardSealedDto.serializer()),
                    readResource("fixtures/visit_cards/detail.json"),
                ).data,
            ),
        )
        assertEquals("阿年", detail.row.peer.title)
        assertNull(detail.reply)

        val reply = VisitCardMapper.toDomain(
            requireNotNull(
                json.decodeFromString(
                    ApiEnvelopeDto.serializer(VisitCardReplyResultDto.serializer()),
                    readResource("fixtures/visit_cards/reply.json"),
                ).data,
            ),
        )
        assertEquals("灯给你留着。", reply.body)
        assertEquals("returned", reply.status.name.lowercase())
    }

    private fun readResource(path: String): String {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return stream.bufferedReader().use { it.readText() }
    }
}
