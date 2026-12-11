package com.kelin.app.feature.pact

import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asPatchApplier
import com.kelin.app.core.session.asReader
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.dto.PactMutationResultDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.data.network.mapper.PactMapper
import com.kelin.app.data.pact.FakePactService
import com.kelin.app.data.pact.PactClientIdStore
import com.kelin.app.data.pact.PactPaths
import com.kelin.app.domain.model.PactPhase
import com.kelin.app.domain.model.PactStatus
import com.kelin.app.domain.model.PactTheme
import com.kelin.app.domain.rules.PactSettlementBan
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class PactPatchApplyTest {
    private val json = KelinJson.api
    private val bootstrapSerializer =
        ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())
    private val pactSerializer =
        ApiEnvelopeDto.serializer(PactMutationResultDto.serializer())
    private val account = UUID.fromString("10000000-0000-4000-8000-000000000001")

    @Test
    fun createSessionAnswerAppliesServerPactWithoutLocalScore() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val service = FakePactService(
            createFactory = { loadMutation("fixtures/pact/create_success.json") },
            sessionFactory = { loadMutation("fixtures/pact/session_success.json") },
            answerFactory = { loadMutation("fixtures/pact/answer_success.json") },
            skipFactory = { loadMutation("fixtures/pact/skip_success.json") },
        )
        val feature = PactFeatureModel(
            session = store.asReader(),
            pactService = service,
            patchApplier = store.asPatchApplier(),
            clientIds = PactClientIdStore(),
            accountUserId = account,
        )
        feature.titleDraft = "面试准备"
        feature.themeDraft = PactTheme.INTERVIEW
        feature.submitCreate()

        assertEquals(3, store.snapshotVersion)
        assertEquals(PactStatus.ACTIVE, store.snapshot?.activePact?.status)
        assertEquals(PactPhase.ACTIVE, feature.phase)
        assertEquals("/pacts", service.lastPath)
        assertTrue(feature.canOpenSession)

        feature.submitOpenSession()
        assertEquals(3, feature.todaySession?.questions?.size)
        assertEquals(1, feature.todaySession?.rowVersion)
        assertEquals("/pact-session", service.lastPath)
        assertTrue(feature.canAnswer)

        feature.answerDraft = "因为方向匹配"
        feature.submitAnswer()
        assertEquals(1, feature.answeredCount)
        assertEquals(2, feature.todaySession?.rowVersion)
        assertFalse(feature.lastAnswer!!.finalized)
        assertNull(feature.lastAnswer!!.score)
        assertEquals(0, store.snapshot?.activePact?.completedSessions)
        assertEquals("/pact-answer", service.lastPath)

        val methods = PactFeatureModel::class.java.methods.map { it.name }
        for (banned in listOf("setScore", "bumpCompleteness", "increaseBond", "callComplete")) {
            assertFalse(methods.any { it.contains(banned, ignoreCase = true) })
        }
        assertTrue(runCatching { PactSettlementBan.setScoreLocally(99) }.isFailure)
        assertTrue(runCatching { PactSettlementBan.callCompleteEndpoint() }.isFailure)
        assertFalse(service.lastPath!!.contains("complete"))
        assertTrue(
            PactPaths.forbiddenCompletePath(store.snapshot!!.activePact!!.id)
                .contains("/complete"),
        )
    }

    @Test
    fun finalizeAnswerMergesCompletedPactFromServerOnly() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val service = FakePactService(
            createFactory = { loadMutation("fixtures/pact/create_success.json") },
            sessionFactory = { loadMutation("fixtures/pact/session_success.json") },
            answerFactory = { loadMutation("fixtures/pact/answer_finalize.json") },
            skipFactory = { loadMutation("fixtures/pact/skip_success.json") },
        )
        val feature = PactFeatureModel(
            session = store.asReader(),
            pactService = service,
            patchApplier = store.asPatchApplier(),
            clientIds = PactClientIdStore(),
            accountUserId = account,
        )
        feature.titleDraft = "面试准备"
        feature.submitCreate()
        // Authority merge: last-question finalize patch replaces activePact from server only.
        store.apply(loadMutation("fixtures/pact/answer_finalize.json").patch)
        assertEquals(PactStatus.COMPLETED, store.snapshot?.activePact?.status)
        assertEquals(80, store.snapshot?.activePact?.completeness)
        assertEquals(5, store.snapshot?.activePact?.completedSessions)
        assertEquals(8, store.snapshotVersion)
        assertEquals(PactPhase.COMPLETED, PactFeatureModel(store.asReader()).phase)
    }

    @Test
    fun skipMergesSkippedSessionsWithoutLocalCompletenessMath() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val service = FakePactService(
            createFactory = { loadMutation("fixtures/pact/create_success.json") },
            sessionFactory = { loadMutation("fixtures/pact/session_success.json") },
            answerFactory = { loadMutation("fixtures/pact/answer_success.json") },
            skipFactory = { loadMutation("fixtures/pact/skip_success.json") },
        )
        val feature = PactFeatureModel(
            session = store.asReader(),
            pactService = service,
            patchApplier = store.asPatchApplier(),
            clientIds = PactClientIdStore(),
            accountUserId = account,
        )
        feature.titleDraft = "面试准备"
        feature.submitCreate()
        feature.submitOpenSession()
        feature.submitSkip()
        assertEquals(1, store.snapshot?.activePact?.skippedSessions)
        assertEquals(50, store.snapshot?.activePact?.completeness)
        assertEquals(0, store.snapshot?.activePact?.completedSessions)
        assertEquals("/pact-skip", service.lastPath)
        assertEquals(PactPhase.TODAY_COMPLETED, feature.phase)
    }

    private fun loadBootstrap(path: String) =
        BootstrapMapper.toDomain(json.decodeFromString(bootstrapSerializer, readResource(path)))

    private fun loadMutation(path: String) =
        PactMapper.toDomain(
            requireNotNull(json.decodeFromString(pactSerializer, readResource(path)).data),
        )

    private fun readResource(path: String): String {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return stream.bufferedReader().use { it.readText() }
    }
}
