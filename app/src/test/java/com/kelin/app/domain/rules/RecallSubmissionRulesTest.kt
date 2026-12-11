package com.kelin.app.domain.rules

import com.kelin.app.domain.model.RecallMethod
import com.kelin.app.domain.model.SpiritStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecallSubmissionRulesTest {
    @Test
    fun foodOnlyWhenLostAndRejectsSight() {
        assertTrue(RecallSubmissionRules.allows(SpiritStatus.LOST))
        assertFalse(RecallSubmissionRules.allows(SpiritStatus.HOME))
        assertFalse(RecallSubmissionRules.allows(SpiritStatus.AWAY))
        assertEquals(RecallMethod.FOOD, RecallSubmissionRules.allowedMethod)
        assertTrue(runCatching { RecallSubmissionRules.rejectSightMemoryMethod("sight_memory") }.isFailure)
        assertTrue(runCatching { RecallSubmissionRules.rejectSightMemoryMethod("sight") }.isFailure)
        RecallSubmissionRules.requireFoodOnly(RecallMethod.FOOD)
        assertTrue(runCatching { RecallSettlementBan.treatFeedFoodAsRecall() }.isFailure)
        assertTrue(runCatching { RecallSettlementBan.submitSightMemoryRecall() }.isFailure)
        assertTrue(runCatching { RecallSettlementBan.setStatusHomeLocally() }.isFailure)
        assertTrue(runCatching { RecallSettlementBan.inventLeftMemory() }.isFailure)
    }

    @Test
    fun lostLetterMarksDisplayLostWithoutElapsed() {
        assertTrue(LostPresentationRules.isLostLetter("lost_recall"))
        assertTrue(LostPresentationRules.isLostLetter("room.letter.lost"))
        assertFalse(LostPresentationRules.isLostLetter("promise_due"))
        assertEquals(
            SpiritStatus.LOST,
            LostPresentationRules.displayStatus(SpiritStatus.HOME, "lost_recall"),
        )
        assertEquals(
            SpiritStatus.HOME,
            LostPresentationRules.displayStatus(SpiritStatus.HOME, null),
        )
        assertEquals("叫它回来", RecallPresentationRules.foodButton)
        assertFalse(
            LostPresentationRules.guideCopyContainsForbidden(RecallPresentationRules.message),
        )
    }
}
