package com.kelin.app.domain.rules

import com.kelin.app.domain.model.ReportEligibility
import com.kelin.app.domain.model.ReportMemory
import com.kelin.app.domain.model.ReportSnapshot
import com.kelin.app.domain.model.ReportStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class ReportRulesTest {
    @Test
    fun ineligibleCopyNamesWhatIsLeft() {
        val locked = snapshot(eligible = false, days = 2, rounds = 3, status = ReportStatus.LOCKED)
        assertEquals("还要等 2 天，再聊 3 轮。", ReportRules.emptyCopy(locked))
        assertFalse(ReportRules.showsCard(locked))
        assertFalse(ReportRules.canRequestLine(locked))
        assertEquals(
            "还要再聊 1 轮。",
            ReportRules.emptyCopy(snapshot(false, 0, 1, ReportStatus.LOCKED)),
        )
        assertTrue(runCatching { ReportSettlementBan.computeEligibilityLocally() }.isFailure)
        assertTrue(runCatching { ReportSettlementBan.recomputeTopMemories() }.isFailure)
        assertTrue(runCatching { ReportSettlementBan.rewriteTraits() }.isFailure)
    }

    @Test
    fun unavailableMemoryDoesNotEchoABody() {
        val hidden = ReportMemory(
            id = UUID.fromString("50000000-0000-4000-8000-0000000000a2"),
            unavailable = true,
            type = null,
            summary = null,
        )
        assertEquals(ReportRules.UNAVAILABLE_MEMORY, ReportRules.memoryLine(hidden))
        assertTrue(
            runCatching {
                ReportRules.memoryLine(hidden.copy(summary = "不该出现"))
            }.isFailure,
        )
        assertNull(ReportRules.emptyCopy(snapshot(true, 0, 0, ReportStatus.READY)))
    }

    private fun snapshot(
        eligible: Boolean,
        days: Int,
        rounds: Int,
        status: ReportStatus,
    ): ReportSnapshot =
        ReportSnapshot(
            status = status,
            reportId = null,
            eligibility = ReportEligibility(
                isEligible = eligible,
                eligibleAt = "2026-09-15T00:00:00Z",
                daysRemaining = days,
                requiredDialogueRounds = 10,
                completedDialogueRounds = 10 - rounds,
                dialogueRoundsRemaining = rounds,
            ),
            card = null,
        )
}
