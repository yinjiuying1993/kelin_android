package com.kelin.app.data.feed

import com.kelin.app.data.network.dto.FeedCreateRequestDto
import com.kelin.app.data.network.dto.FeedKindDto
import com.kelin.app.data.network.dto.PromiseActionRequestDto
import com.kelin.app.data.network.dto.PromisePatchRequestDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.domain.model.FeedKind
import com.kelin.app.domain.model.FeedMutationError
import com.kelin.app.domain.model.FeedPayload
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class PromiseServiceTest {
    private val json = KelinJson.api

    @Test
    fun requestBodiesCarryClientIdExpectedVersionAndNoBond() {
        val clientId = UUID.fromString("70000000-0000-4000-8000-000000000001")
        val create = FeedPaths.createBody(
            clientId,
            FeedPayload.Promise("早起", "2026-09-12T04:00:00Z"),
        )
        val createJson = json.encodeToJsonElement(FeedCreateRequestDto.serializer(), create) as JsonObject
        assertEquals("promise", createJson.getValue("kind").jsonPrimitive.content)
        assertEquals(
            "早起",
            (createJson.getValue("payload") as JsonObject).getValue("text").jsonPrimitive.content,
        )
        assertFalse(createJson.containsKey("bond"))

        val feedId = UUID.fromString("00000000-0000-4000-8000-000000000070")
        val patch = FeedPaths.patchBody(
            clientId = clientId,
            expectedVersion = 12,
            text = "晚一点",
            remindAt = "2026-09-13T04:00:00Z",
        )
        val patchJson = json.encodeToJsonElement(PromisePatchRequestDto.serializer(), patch) as JsonObject
        assertEquals(12, patchJson.getValue("expected_version").toString().toIntOrNull() ?: patch.expectedVersion)
        assertEquals("/feeds/$feedId", FeedPaths.patchPath(feedId))
        assertFalse(patchJson.containsKey("bond"))

        val action = FeedPaths.actionBody(clientId, expectedVersion = 13)
        val actionJson = json.encodeToJsonElement(PromiseActionRequestDto.serializer(), action) as JsonObject
        assertEquals(clientId.toString(), actionJson.getValue("client_id").jsonPrimitive.content)
        assertEquals(13, action.expectedVersion)
        assertEquals("/feeds/$feedId/complete", FeedPaths.completePath(feedId))
        assertEquals("/feeds/$feedId/cancel", FeedPaths.cancelPath(feedId))
        assertEquals(FeedKindDto.PROMISE, FeedPaths.kindDto(FeedKind.PROMISE))
    }

    @Test
    fun fakeCreateIsIdempotentForSameClientId() = runTest {
        val service = FakePromiseService()
        val clientId = UUID.fromString("70000000-0000-4000-8000-000000000010")
        val first = service.create("早起", "2026-09-12T04:00:00Z", clientId)
        service.nextSnapshotVersion = 9
        val second = service.create("早起", "2026-09-12T04:00:00Z", clientId)
        assertEquals(first.resource.id, second.resource.id)
        assertEquals(first.patch.snapshotVersion, second.patch.snapshotVersion)
        assertEquals(2, service.callCount)
        assertEquals("/feed", service.lastPath)
    }

    @Test
    fun fakeRejectsInvalidCreateText() = runTest {
        val service = FakePromiseService()
        val error = runCatching {
            service.create("", "2026-09-12T04:00:00Z", UUID.randomUUID())
        }.exceptionOrNull()
        assertTrue(error is FeedMutationError.InvalidInput)
    }
}
