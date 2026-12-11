package com.kelin.app.data.feed

import com.kelin.app.data.network.dto.FeedCreateRequestDto
import com.kelin.app.data.network.dto.FeedKindDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.domain.model.FeedEmotionKind
import com.kelin.app.domain.model.FeedKind
import com.kelin.app.domain.model.FeedMutationError
import com.kelin.app.domain.model.FeedPayload
import com.kelin.app.domain.rules.FeedSubmissionRules
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class FeedServiceTest {
    private val json = KelinJson.api

    @Test
    fun createBodiesMatchHandoffPayloadShapes() {
        val clientId = UUID.fromString("70000000-0000-4000-8000-000000000001")
        val food = FeedPaths.createBody(clientId, FeedPayload.Food)
        assertEquals(FeedKindDto.FOOD, food.kind)
        assertTrue(food.payload.isEmpty())
        assertEquals("/feed", FeedPaths.CREATE_PATH)

        val knowledge = FeedPaths.createBody(
            clientId,
            FeedPayload.Knowledge("Kotlin 协程"),
        )
        val knowledgeJson = json.encodeToJsonElement(
            FeedCreateRequestDto.serializer(),
            knowledge,
        ) as JsonObject
        assertEquals("knowledge", knowledgeJson.getValue("kind").jsonPrimitive.content)
        assertEquals(
            "Kotlin 协程",
            (knowledgeJson.getValue("payload") as JsonObject)
                .getValue("text").jsonPrimitive.content,
        )
        assertFalse(knowledgeJson.containsKey("sight"))

        val emotion = FeedPaths.createBody(
            clientId,
            FeedPayload.Emotion(FeedEmotionKind.CALM, note = null),
        )
        val emotionPayload = emotion.payload
        assertEquals("calm", emotionPayload.getValue("emotion").jsonPrimitive.content)
        assertEquals(JsonNull, emotionPayload.getValue("note"))
        assertEquals(FeedKind.EMOTION, FeedSubmissionRules.kindOf(
            FeedPayload.Emotion(FeedEmotionKind.CALM, null),
        ))
    }

    @Test
    fun fakeCreateIsIdempotentForSameClientId() = runTest {
        val service = FakeFeedService()
        val clientId = UUID.fromString("70000000-0000-4000-8000-000000000010")
        val first = service.create(FeedPayload.Food, clientId)
        service.nextSnapshotVersion = 9
        val second = service.create(FeedPayload.Food, clientId)
        assertEquals(first.resource.id, second.resource.id)
        assertEquals(first.patch.snapshotVersion, second.patch.snapshotVersion)
        assertEquals(2, service.callCount)
        assertEquals("/feed", service.lastPath)
    }

    @Test
    fun fakeRejectsInvalidKnowledge() = runTest {
        val service = FakeFeedService()
        val error = runCatching {
            service.create(FeedPayload.Knowledge(""), UUID.randomUUID())
        }.exceptionOrNull()
        assertTrue(error is FeedMutationError.InvalidInput)
    }
}
