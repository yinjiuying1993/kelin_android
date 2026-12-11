package com.kelin.app.feature.ask

import com.kelin.app.core.error.AppError
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asReader
import com.kelin.app.data.ask.AskMapper
import com.kelin.app.data.ask.AskPaths
import com.kelin.app.data.ask.FakeAskService
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.AskSubmitResultDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.data.v3.V3ClientIdStore
import com.kelin.app.domain.model.AskMatchOutcome
import com.kelin.app.domain.model.BootstrapSnapshot
import com.kelin.app.domain.model.CraftRequestException
import com.kelin.app.domain.rules.AskQuestionRules
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class AskMatchTest {
    private val json = KelinJson.api
    private val account = UUID.fromString("00000000-0000-4000-8000-0000000000a1")
    private val clientId = UUID.fromString("40000000-0000-4000-8000-0000000000d1")

    @Test
    fun submitDecodesTheQuestionAndAnUnmatchedNull() {
        val matched = json.decodeFromString(
            ApiEnvelopeDto.serializer(AskSubmitResultDto.serializer()),
            """
            {
              "ok": true,
              "data": {
                "matched": true,
                "question": {
                  "id": "40000000-0000-4000-8000-0000000000a1",
                  "question": "茶叶用多少度的水",
                  "spirit_name": "雾生",
                  "official": false,
                  "rank_name": "门边学徒",
                  "rated": false,
                  "rating": null,
                  "turns": [
                    {"role": "user", "text": "茶叶用多少度的水"},
                    {"role": "spirit", "text": "先烧开，再放凉到大约八十度。"}
                  ]
                }
              },
              "request_id": "req-ask-submit",
              "server_time": "2026-11-04T00:00:00Z"
            }
            """.trimIndent(),
        )
        val result = AskMapper.toDomain(requireNotNull(matched.data))
        val question = requireNotNull(result.question)
        assertEquals("茶叶用多少度的水", question.question)
        assertEquals("雾生", question.spiritName)
        assertEquals(listOf("先烧开，再放凉到大约八十度。"), question.spiritReplies)
        assertNull(question.spiritId)
        assertNull(question.skillTitle)
        assertFalse(question.official)

        val unmatched = json.decodeFromString(
            AskSubmitResultDto.serializer(),
            """{"matched": false, "question": null}""",
        )
        val empty = AskMapper.toDomain(unmatched)
        assertFalse(empty.matched)
        assertNull(empty.question)

        val body = AskMapper.submitRequest(clientId, "茶叶用多少度的水")
        val keys = json.encodeToJsonElement(
            com.kelin.app.data.network.dto.AskSubmitRequestDto.serializer(),
            body,
        ).jsonObject.keys
        assertEquals(setOf("client_id", "text"), keys)
        assertEquals("/ask/questions", AskPaths.QUESTIONS)
    }

    @Test
    fun questionTextIsOneToFiveHundredCharacters() {
        assertThrows(CraftRequestException::class.java) {
            AskQuestionRules.normalizedQuestionText(" ")
        }
        val text = "问".repeat(500)
        assertEquals(text, AskQuestionRules.normalizedQuestionText("  $text  "))
        assertThrows(CraftRequestException::class.java) {
            AskQuestionRules.normalizedQuestionText("a".repeat(501))
        }
    }

    @Test
    fun unmatchedStopsWithoutAnotherClientId() = runTest {
        val service = FakeAskService()
        service.unmatched = true
        val ids = V3ClientIdStore()
        val session = store("fixtures/bootstrap/just_created.json")
        val model = AskMatchModel(session.asReader(), service, clientIds = ids, accountUserId = account)
        model.submit("  接不住这个问题  ")
        val outcome = model.outcome as AskMatchOutcome.Unmatched
        assertEquals("接不住这个问题", outcome.questionText)
        assertEquals(1, service.bodies.size)
        assertEquals(AskPaths.QUESTIONS, service.lastPath)
        assertNull(ids.peek(V3ClientIdStore.ASK_MATCH, account))
        model.submit("再试一次")
        assertEquals(1, service.bodies.size)
        assertEquals(1, session.snapshotVersion)
    }

    @Test
    fun inProgressKeepsTheSameClientIdUntilTheQuestionReturns() = runTest {
        val service = FakeAskService()
        service.failures += AppError.IdempotencyInProgress
        service.failures += AppError.IdempotencyInProgress
        val ids = V3ClientIdStore()
        val model = AskMatchModel(
            store("fixtures/bootstrap/just_created.json").asReader(),
            service,
            clientIds = ids,
            accountUserId = account,
        )
        model.submit("茶叶用多少度的水")
        val matched = model.outcome as AskMatchOutcome.Matched
        assertEquals("茶叶用多少度的水", matched.question.question)
        assertEquals(listOf("先烧开，再放凉到大约八十度。"), matched.question.spiritReplies)
        assertEquals(3, service.bodies.size)
        assertEquals(1, service.bodies.map { it.clientId }.toSet().size)
        assertNull(ids.peek(V3ClientIdStore.ASK_MATCH, account))
    }

    @Test
    fun rejectedTextKeepsTheClientIdAndDoesNotMatch() = runTest {
        val service = FakeAskService()
        service.failWith = AppError.ModerationRejected
        val ids = V3ClientIdStore()
        val model = AskMatchModel(
            store("fixtures/bootstrap/just_created.json").asReader(),
            service,
            clientIds = ids,
            accountUserId = account,
        )
        model.submit("不行")
        assertNull(model.outcome)
        assertEquals("这件它收不下", ErrorCopy.app(requireNotNull(model.loadError)).message)
        assertEquals(1, service.bodies.size)
        assertTrue(ids.peek(V3ClientIdStore.ASK_MATCH, account) != null)

        val blocked = AskMatchModel(
            store("fixtures/bootstrap/no_spirit.json").asReader(),
            service,
            clientIds = ids,
            accountUserId = account,
        )
        blocked.submit("茶叶用多少度的水")
        assertEquals("还问不了艺", blocked.statusMessage)
        assertEquals(1, service.bodies.size)
    }

    @Test
    fun sameClientIdReplaysAndADifferentQuestionConflicts() = runTest {
        val service = FakeAskService()
        val body = AskMapper.submitRequest(clientId, "茶叶用多少度的水")
        val first = service.submitQuestion(body)
        val again = service.submitQuestion(body)
        assertEquals(first.question?.id, again.question?.id)
        val conflict = try {
            service.submitQuestion(AskMapper.submitRequest(clientId, "换一个问题"))
            null
        } catch (error: CraftRequestException) {
            error
        }
        assertEquals(AppError.IdempotencyConflict, requireNotNull(conflict).error)
    }

    private fun store(path: String): SessionStore = SessionStore().also { it.replace(load(path)) }

    private fun load(path: String): BootstrapSnapshot {
        val json = KelinJson.api
        val envelope = ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        val raw = stream.bufferedReader().use { it.readText() }
        return BootstrapMapper.toDomain(json.decodeFromString(envelope, raw))
    }
}
