package com.kelin.app.data.report

import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.ReportLineRequestDto
import com.kelin.app.data.network.dto.ReportSnapshotDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.domain.rules.ReportRules
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.UUID

class ReportServiceTest {
    private val json = KelinJson.api
    private val serializer = ApiEnvelopeDto.serializer(ReportSnapshotDto.serializer())

    @Test
    fun lineBodyCarriesVersionOnly() {
        val clientId = UUID.fromString("50000000-0000-4000-8000-0000000000c1")
        val encoded = json.encodeToJsonElement(
            ReportLineRequestDto.serializer(),
            ReportPaths.lineBody(clientId, 3),
        ) as JsonObject
        assertEquals(clientId.toString(), encoded.getValue("client_id").jsonPrimitive.content)
        assertEquals("3", encoded.getValue("expected_version").jsonPrimitive.content)
        assertFalse(encoded.containsKey("line"))
        assertFalse(encoded.containsKey("bond"))
        assertFalse(encoded.containsKey("stage"))
        assertEquals("/report", ReportPaths.READ_PATH)
        assertEquals("/report/line", ReportPaths.LINE_PATH)
    }

    @Test
    fun fixturesKeepEligibilityAndFrozenCard() {
        val locked = ReportMapper.toDomain(load("fixtures/report/locked.json"))
        assertEquals("还要等 2 天，再聊 3 轮。", ReportRules.emptyCopy(locked))
        assertNull(locked.card)

        val partial = ReportMapper.toDomain(load("fixtures/report/partial.json"))
        assertEquals("灯还亮着", partial.card!!.topMemories.first().summary)
        assertEquals(
            ReportRules.UNAVAILABLE_MEMORY,
            ReportRules.memoryLine(partial.card.topMemories.last()),
        )
        val ready = ReportMapper.toDomain(load("fixtures/report/line_ready.json"))
        assertEquals("灯还在。", ready.card!!.line)
        org.junit.Assert.assertTrue(ReportRules.sameFrozenFace(partial.card, ready.card))
    }

    private fun load(path: String): ReportSnapshotDto {
        val envelope = json.decodeFromString(serializer, read(path))
        return requireNotNull(envelope.data)
    }

    private fun read(path: String): String {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return stream.bufferedReader().use { it.readText() }
    }
}
