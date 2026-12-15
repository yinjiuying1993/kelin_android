package com.kelin.app.feature.settings

import com.kelin.app.core.error.AppError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsAndFeedbackTest {

    @Test
    fun feedbackLengthCountsUnicodeScalars() {
        assertEquals(0, SettingsPresentationRules.unicodeScalarLength("   "))
        assertEquals(3, SettingsPresentationRules.unicodeScalarLength(" 你好！ "))
        // Emoji is 1 Unicode scalar (2 UTF-16 code units).
        assertEquals(1, SettingsPresentationRules.unicodeScalarLength("\uD83D\uDE0A"))
    }

    @Test
    fun canSubmitFeedbackRespectsBoundsAndSubmittingState() {
        assertFalse(SettingsPresentationRules.canSubmitFeedback("", isSubmitting = false))
        assertFalse(SettingsPresentationRules.canSubmitFeedback("   ", isSubmitting = false))
        assertTrue(SettingsPresentationRules.canSubmitFeedback("很好用", isSubmitting = false))
        assertFalse(SettingsPresentationRules.canSubmitFeedback("很好用", isSubmitting = true))
        assertTrue(SettingsPresentationRules.canSubmitFeedback("a".repeat(1000), isSubmitting = false))
        assertFalse(SettingsPresentationRules.canSubmitFeedback("a".repeat(1001), isSubmitting = false))
    }

    @Test
    fun feedbackErrorCopyMatchesIosParity() {
        assertEquals("这句话不能发" to true, SettingsPresentationRules.feedbackErrorCopy(AppError.ModerationRejected))
        assertEquals("字数需要在 1 到 1000 之间" to false, SettingsPresentationRules.feedbackErrorCopy(AppError.InvalidInput("text")))
        assertEquals("稍后再试一次" to false, SettingsPresentationRules.feedbackErrorCopy(AppError.RateLimited))
        assertEquals("稍后再试一次" to false, SettingsPresentationRules.feedbackErrorCopy(AppError.IdempotencyInProgress))
        assertEquals("需要重新连接" to false, SettingsPresentationRules.feedbackErrorCopy(AppError.Unauthenticated))
        assertEquals("没送出，再试一次" to false, SettingsPresentationRules.feedbackErrorCopy(AppError.IdempotencyConflict))
        assertEquals("连不上，再试一次" to false, SettingsPresentationRules.feedbackErrorCopy(AppError.NetworkUnavailable))
    }
}
