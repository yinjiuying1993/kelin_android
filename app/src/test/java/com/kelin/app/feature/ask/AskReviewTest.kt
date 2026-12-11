package com.kelin.app.feature.ask

import com.kelin.app.core.error.AppError
import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asReader
import com.kelin.app.data.ask.AskMapper
import com.kelin.app.data.ask.AskPaths
import com.kelin.app.data.ask.FakeAskService
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.AskRateRequestDto
import com.kelin.app.data.network.dto.AskRatingDto
import com.kelin.app.data.network.dto.AskRateResultDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.data.v3.V3ClientIdStore
import com.kelin.app.domain.model.AskQuestion
import com.kelin.app.domain.model.BootstrapSnapshot
import com.kelin.app.domain.rules.AskRatingChoice
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class AskReviewTest {
    private val json = KelinJson.api
    private val account = UUID.fromString("00000000-0000-4000-8000-0000000000a1")
    private val questionId = UUID.fromString("40000000-0000-4000-8000-0000000000c1")
    private val clientId = UUID.fromString("40000000-0000-4000-8000-0000000000d1")

    @Test
    fun ratingUsesTheThreeLabelsAndHasNoPoints() {
        assertEquals("不满意", AskRatingChoice.UNSATISFIED.wireName)
        assertEquals("满意", AskRatingChoice.SATISFIED.wireName)
        assertEquals("非常满意", AskRatingChoice.VERY_SATISFIED.wireName)
        assertEquals(AskRatingChoice.VERY_SATISFIED, AskRatingChoice.fromWire("非常满意"))

        val decoded = json.decodeFromString(
            AskRateResultDto.serializer(),
            """{"question_id":"40000000-0000-4000-8000-0000000000c1","rating":"满意"}""",
        )
        val result = AskMapper.toDomain(decoded)
        assertEquals(questionId, result.questionId)
        assertEquals("满意", result.rating)
        assertThrows(SerializationException::class.java) {
            json.decodeFromString(
                AskRateResultDto.serializer(),
                """{"question_id":"40000000-0000-4000-8000-0000000000c1","rating":"满意","points":5}""",
            )
        }

        val body = AskMapper.ratingRequest(clientId, AskRatingChoice.VERY_SATISFIED)
        val keys = json.encodeToJsonElement(AskRateRequestDto.serializer(), body).jsonObject.keys
        assertEquals(setOf("client_id", "rating"), keys)
        assertEquals("/ask/questions/$questionId/rating", AskPaths.rating(questionId))
    }

    @Test
    fun submitLocksTheReturnedRatingAndReloadsTheDetail() = runTest {
        val service = FakeAskService()
        service.seed(sample(rated = false, rating = null))
        service.returnedRating = "满意"
        val ids = V3ClientIdStore()
        val session = store("fixtures/bootstrap/just_created.json")
        val model = model(session, service, ids)
        model.load()
        model.selection = AskRatingChoice.VERY_SATISFIED
        assertTrue(model.submit())
        assertEquals("满意", model.lockedRating)
        assertEquals(AskRatingChoice.SATISFIED, model.selection)
        assertEquals(AskRatingDto.VERY_SATISFIED, service.ratingBodies.single().rating)
        assertTrue(model.question?.rated == true)
        assertEquals("满意", model.question?.rating)
        assertFalse(model.canSubmit)
        assertEquals(AskPaths.question(questionId), service.lastPath)
        assertTrue(service.listCalls.isEmpty())
        model.submit()
        assertEquals(1, service.ratingBodies.size)
        assertNull(ids.peek(V3ClientIdStore.askRating(questionId), account))
        assertEquals(1, session.snapshotVersion)
    }

    @Test
    fun aRepeatReturnsTheFirstRating() = runTest {
        val service = FakeAskService()
        service.seed(sample(rated = false, rating = null))
        val first = service.submitRating(questionId, AskMapper.ratingRequest(clientId, AskRatingChoice.SATISFIED))
        val second = service.submitRating(
            questionId,
            AskMapper.ratingRequest(UUID.randomUUID(), AskRatingChoice.VERY_SATISFIED),
        )
        assertEquals("满意", first.rating)
        assertEquals("满意", second.rating)
        assertEquals("满意", service.fetchQuestion(questionId).rating)
    }

    @Test
    fun anExistingRatingDoesNotSendAgain() = runTest {
        val service = FakeAskService()
        service.seed(sample(rated = true, rating = "满意"))
        val model = model(store("fixtures/bootstrap/just_created.json"), service, V3ClientIdStore())
        model.load()
        assertEquals("满意", model.lockedRating)
        assertFalse(model.canSubmit)
        assertFalse(model.submit())
        assertTrue(service.ratingBodies.isEmpty())
    }

    @Test
    fun missingSpiritAndOfflineDoNotSend() = runTest {
        val service = FakeAskService()
        service.seed(sample(rated = false, rating = null))
        val blocked = AskReviewModel(
            questionId = questionId,
            session = store("fixtures/bootstrap/no_spirit.json").asReader(),
            askService = service,
        )
        blocked.load()
        assertEquals("还问不了艺", blocked.statusMessage)
        assertNull(service.lastPath)

        val offline = model(store("fixtures/bootstrap/just_created.json"), service, V3ClientIdStore())
        offline.isOffline = true
        offline.load()
        assertEquals(AppError.NetworkUnavailable, offline.submitError)
        assertTrue(service.ratingBodies.isEmpty())
    }

    private fun sample(rated: Boolean, rating: String?) = AskQuestion(
        id = questionId,
        question = "评价测试",
        spiritName = "雾生",
        spiritId = null,
        official = false,
        rankName = "门边学徒",
        skillTitle = null,
        rated = rated,
        rating = rating,
        turns = emptyList(),
    )

    private fun model(session: SessionStore, service: FakeAskService, ids: V3ClientIdStore) =
        AskReviewModel(
            questionId = questionId,
            session = session.asReader(),
            askService = service,
            clientIds = ids,
            accountUserId = account,
        )

    private fun store(path: String): SessionStore = SessionStore().also { it.replace(load(path)) }

    private fun load(path: String): BootstrapSnapshot {
        val envelope = ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return BootstrapMapper.toDomain(json.decodeFromString(envelope, stream.bufferedReader().use { it.readText() }))
    }
}
