package com.kelin.app.data.recall

import com.kelin.app.data.network.dto.MutationResultDto
import com.kelin.app.data.network.dto.RecallRequestDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.domain.model.RecallMethod
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID


class RecallServiceTest {
    private val json = KelinJson.api

    @Test
    fun requestBodyIsFoodOnlyWithoutSightOrVitals() {
        val clientId = UUID.fromString("00000000-0000-4000-8000-0000000000c1")
        val body = RecallPaths.createBody(clientId)
        val encoded = json.encodeToJsonElement(RecallRequestDto.serializer(), body) as JsonObject
        assertEquals("food", encoded.getValue("method").jsonPrimitive.content)
        assertEquals(clientId.toString(), encoded.getValue("client_id").jsonPrimitive.content)
        assertFalse(encoded.containsKey("memory_id"))
        assertFalse(encoded.containsKey("hunger"))
        assertFalse(encoded.containsKey("bond"))
        assertFalse(encoded.containsKey("status"))
        assertEquals("/recall", RecallPaths.CREATE_PATH)
        assertTrue(
            runCatching {
                RecallPaths.createBody(clientId, method = RecallMethod.FOOD)
            }.isSuccess,
        )
    }

    @Test
    fun fixtureMapsRecallFoodResource() {
        val serializer = ApiEnvelopeDto.serializer(MutationResultDto.serializer())
        val envelope = json.decodeFromString(
            serializer,
            readResource("fixtures/recall/success.json"),
        )
        val mutation = RecallMutationMapper.toDomain(requireNotNull(envelope.data))
        assertEquals(RecallMethod.FOOD, mutation.resource.method)
        assertEquals(
            UUID.fromString("00000000-0000-4000-8000-0000000000c1"),
            mutation.resource.id,
        )
        assertTrue(mutation.patch.events.any { it.type == "recall.returned" })
        assertEquals("你离开过", mutation.patch.memoriesUpsert.single().summary)
    }

    private fun readResource(path: String): String {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return stream.bufferedReader().use { it.readText() }
    }
}
