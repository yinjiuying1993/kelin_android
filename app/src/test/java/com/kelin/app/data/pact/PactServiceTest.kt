package com.kelin.app.data.pact

import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.PactAnswerRequestDto
import com.kelin.app.data.network.dto.PactCreateRequestDto
import com.kelin.app.data.network.dto.PactMutationResultDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.PactMapper
import com.kelin.app.domain.model.PactTheme
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class PactServiceTest {
    private val json = KelinJson.api
    private val envelopeSerializer =
        ApiEnvelopeDto.serializer(PactMutationResultDto.serializer())

    @Test
    fun requestBodiesHaveNoScoreCompletenessOrCompletePath() {
        val clientId = UUID.fromString("70000000-0000-4000-8000-000000000001")
        val create = PactPaths.createBody(
            clientId = clientId,
            theme = PactTheme.INTERVIEW,
            title = "面试准备",
            notesMemoryId = null,
        )
        val createJson = json.encodeToJsonElement(PactCreateRequestDto.serializer(), create) as JsonObject
        assertEquals("interview", createJson.getValue("theme").jsonPrimitive.content)
        assertFalse(createJson.containsKey("score"))
        assertFalse(createJson.containsKey("completeness"))
        assertFalse(createJson.containsKey("finalized"))

        val answer = PactPaths.answerBody(
            clientId = clientId,
            sessionId = UUID.fromString("00000000-0000-4000-8000-0000000000c1"),
            expectedSessionVersion = 1,
            questionId = "interview-v1-q1",
            text = "因为方向匹配",
        )
        val answerJson = json.encodeToJsonElement(PactAnswerRequestDto.serializer(), answer) as JsonObject
        assertEquals(1, answer.expectedSessionVersion)
        assertFalse(answerJson.containsKey("score"))
        assertEquals("/pact-answer", PactPaths.ANSWER_PATH)
        assertEquals("/pacts", PactPaths.CREATE_PATH)
        assertEquals("/pact-session", PactPaths.SESSION_PATH)
        assertEquals("/pact-skip", PactPaths.SKIP_PATH)
        assertTrue(
            PactPaths.forbiddenCompletePath(
                UUID.fromString("00000000-0000-4000-8000-0000000000c0"),
            ).endsWith("/complete"),
        )
    }

    @Test
    fun fixturesDecodeWithoutPromptFieldAndMapPactPatch() {
        val create = load("fixtures/pact/create_success.json")
        assertEquals("pact", create.resourceType)
        assertEquals(0, create.pact?.completeness)
        assertEquals(3, create.patch.snapshotVersion)

        val session = load("fixtures/pact/session_success.json")
        assertEquals(3, session.session?.questions?.size)
        assertTrue(session.session!!.questions.none { "prompt" in it.questionId })

        val answer = load("fixtures/pact/answer_success.json")
        assertFalse(answer.answer!!.finalized)
        assertEquals(null, answer.answer!!.score)

        val finalize = load("fixtures/pact/answer_finalize.json")
        assertTrue(finalize.answer!!.finalized)
        assertEquals(82, finalize.answer!!.score)
        assertEquals(80, finalize.patch.pact?.completeness)
    }

    private fun load(path: String) =
        PactMapper.toDomain(
            requireNotNull(json.decodeFromString(envelopeSerializer, readResource(path)).data),
        )

    private fun readResource(path: String): String {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return stream.bufferedReader().use { it.readText() }
    }
}
