package com.kelin.app.domain.rules

import com.kelin.app.domain.model.PactPhase
import com.kelin.app.domain.model.PactPublic
import com.kelin.app.domain.model.PactSessionResource
import com.kelin.app.domain.model.PactSessionStatus
import com.kelin.app.domain.model.PactStatus
import com.kelin.app.domain.model.PactTheme
import com.kelin.app.domain.model.SpiritStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class PactSubmissionRulesTest {
    @Test
    fun validatesTitleAnswerAndNotesRules() {
        assertEquals("面试准备", PactSubmissionRules.validateTitle(" 面试准备 "))
        assertTrue(runCatching { PactSubmissionRules.validateTitle("") }.isFailure)
        assertTrue(
            runCatching { PactSubmissionRules.validateTitle("啊".repeat(81)) }.isFailure,
        )
        assertEquals("回答", PactSubmissionRules.validateAnswerText(" 回答 "))
        assertNullNotesForInterview()
        assertEquals(
            "00000000-0000-4000-8000-000000000099",
            PactSubmissionRules.requireNotesMemoryId(
                PactTheme.NOTES,
                "00000000-0000-4000-8000-000000000099",
            ),
        )
        assertTrue(
            runCatching {
                PactSubmissionRules.requireNotesMemoryId(PactTheme.NOTES, null)
            }.isFailure,
        )
    }

    @Test
    fun phaseFromServerPactAndSessionOnly() {
        assertEquals(PactPhase.UNSIGNED, PactSubmissionRules.phase(null, null))
        val active = samplePact(PactStatus.ACTIVE)
        assertEquals(PactPhase.ACTIVE, PactSubmissionRules.phase(active, null))
        val ready = sampleSession(PactSessionStatus.READY)
        assertEquals(PactPhase.ACTIVE, PactSubmissionRules.phase(active, ready))
        assertEquals(
            PactPhase.TODAY_COMPLETED,
            PactSubmissionRules.phase(active, sampleSession(PactSessionStatus.SKIPPED)),
        )
        assertEquals(
            PactPhase.COMPLETED,
            PactSubmissionRules.phase(samplePact(PactStatus.COMPLETED), null),
        )
        assertFalse(PactSubmissionRules.allowsPactActions(SpiritStatus.LOST))
        assertTrue(PactSubmissionRules.allowsPactActions(SpiritStatus.HOME))
    }

    @Test
    fun settlementBanBlocksLocalScoreBondAndComplete() {
        assertTrue(runCatching { PactSettlementBan.setScoreLocally(82) }.isFailure)
        assertTrue(runCatching { PactSettlementBan.bumpCompletenessLocally(0, 10) }.isFailure)
        assertTrue(runCatching { PactSettlementBan.bumpCompletedSessionsLocally(0) }.isFailure)
        assertTrue(runCatching { PactSettlementBan.increaseBondOnFinalize(0) }.isFailure)
        assertTrue(runCatching { PactSettlementBan.markFinalizedLocally() }.isFailure)
        assertTrue(runCatching { PactSettlementBan.callCompleteEndpoint() }.isFailure)
        assertEquals(
            PactPresentationRules.skipConfirmTitle,
            "今天不学了？",
        )
        assertEquals(
            PactPresentationRules.skipConfirmMessage,
            "完整度会下降，但不会伤害关系。",
        )
    }

    private fun assertNullNotesForInterview() {
        assertEquals(null, PactSubmissionRules.requireNotesMemoryId(PactTheme.INTERVIEW, null))
        assertTrue(
            runCatching {
                PactSubmissionRules.requireNotesMemoryId(
                    PactTheme.INTERVIEW,
                    "00000000-0000-4000-8000-000000000099",
                )
            }.isFailure,
        )
    }

    private fun samplePact(status: PactStatus) = PactPublic(
        id = UUID.fromString("00000000-0000-4000-8000-0000000000c0"),
        theme = PactTheme.INTERVIEW,
        title = "面试准备",
        notesMemoryId = null,
        questionBankVersion = "interview-v1",
        status = status,
        completedSessions = if (status == PactStatus.COMPLETED) 5 else 0,
        skippedSessions = 0,
        completeness = if (status == PactStatus.COMPLETED) 80 else 0,
        scholarMark = if (status == PactStatus.COMPLETED) "interview-v1" else null,
        weekStart = "2026-09-08",
        startsAt = "2026-09-08T00:00:00Z",
        endsAt = "2026-09-15T00:00:00Z",
        version = 1,
        createdAt = "2026-09-08T00:00:00Z",
    )

    private fun sampleSession(status: PactSessionStatus) = PactSessionResource(
        id = UUID.fromString("00000000-0000-4000-8000-0000000000c1"),
        pactId = UUID.fromString("00000000-0000-4000-8000-0000000000c0"),
        date = "2026-09-08",
        dayIndex = 1,
        explain = null,
        questions = emptyList(),
        questionBankVersion = "interview-v1",
        status = status,
        rowVersion = 1,
    )
}
