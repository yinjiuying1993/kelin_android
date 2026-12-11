package com.kelin.app.domain.rules

import com.kelin.app.core.error.AppError
import com.kelin.app.core.error.ErrorCopy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WizardWaitingCopyTest {
    @Test
    fun waitingShowsOnlyTheWritingLine() {
        val line = WizardSubmitRules.waitingLine(null)
        assertEquals("正在写", line)
        assertFalse(line.contains("四柱"))
        assertFalse(line.contains("牌"))
    }

    @Test
    fun chartCastAndDrawKeepTheirLinesAndARetry() {
        assertEquals("这次没排出来", WizardSubmitRules.waitingLine(AppError.ChartFailed))
        assertEquals("这次没排出来", WizardSubmitRules.waitingLine(AppError.CastFailed))
        assertEquals("这次没抽出来", WizardSubmitRules.waitingLine(AppError.DrawFailed))
        assertTrue(WizardSubmitRules.showsRetry(AppError.ChartFailed))
        assertTrue(WizardSubmitRules.showsRetry(AppError.DrawFailed))
    }

    @Test
    fun connectionRetriesAndARejectedSentenceDoesNot() {
        assertEquals("连不上，再试一次", WizardSubmitRules.waitingLine(AppError.NetworkUnavailable))
        assertEquals("连不上，再试一次", WizardSubmitRules.waitingLine(AppError.TimedOut))
        assertEquals("连不上，再试一次", WizardSubmitRules.waitingLine(AppError.IdempotencyInProgress))
        assertTrue(WizardSubmitRules.showsRetry(AppError.NetworkUnavailable))
        assertEquals("这句话不能发", WizardSubmitRules.waitingLine(AppError.ModerationRejected))
        assertFalse(WizardSubmitRules.waitingLine(AppError.ModerationRejected) == ErrorCopy.SIGHT_REJECTED)
        assertFalse(WizardSubmitRules.showsRetry(AppError.ModerationRejected))
        assertEquals("", WizardSubmitRules.waitingLine(AppError.IdempotencyConflict))
        assertEquals("", WizardSubmitRules.waitingLine(AppError.NotFound))
    }
}
