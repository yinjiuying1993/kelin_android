package com.kelin.app.feature.wizard

import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.mapper.ApiErrorMapper
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.model.WizardPhase
import com.kelin.app.domain.model.WizardRequestException
import com.kelin.app.domain.rules.WizardSubmitRules
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WizardClientIdRulesTest {
    @Test
    fun onlyTheListedFailuresReplayTheSameClientId() {
        assertEquals(500L, WizardSubmitRules.RETRY_AFTER_MS)
        listOf(
            AppError.ChartFailed,
            AppError.CastFailed,
            AppError.DrawFailed,
            AppError.IdempotencyInProgress,
            AppError.RateLimited,
            AppError.NetworkUnavailable,
            AppError.TimedOut,
        ).forEach { error ->
            assertTrue(WizardSubmitRules.replaysSameClientId(error))
            assertTrue(WizardSubmitRules.showsRetry(error))
            assertFalse(WizardSubmitRules.clearsClientId(error))
        }
        assertFalse(WizardSubmitRules.replaysSameClientId(AppError.ModerationRejected))
        assertFalse(WizardSubmitRules.replaysSameClientId(AppError.Unauthenticated))
        assertFalse(WizardSubmitRules.replaysSameClientId(AppError.InvalidInput(null)))
        assertEquals("身份已失效，请重新进入。", WizardSubmitRules.waitingLine(AppError.Unauthenticated))
        assertEquals("", WizardSubmitRules.waitingLine(AppError.InvalidInput("leap_month")))
        val mapped = ApiErrorMapper.map(
            code = "CHART_FAILED",
            details = JsonObject(mapOf("question" to JsonPrimitive("秘密问题"))),
            requestId = "req-1",
        )
        assertEquals(AppError.ChartFailed, mapped)
    }

    @Test
    fun invalidInputReturnsToTheFormAndDropsTheClientId() = runTest {
        val model = WizardSubmitModel(WizardKind.DIVINATION) { _, _ ->
            throw WizardRequestException(AppError.InvalidInput("leap_month"))
        }
        model.submit()
        assertEquals(WizardPhase.FORM, model.phase)
        assertNull(model.clientId)
        assertNull(model.readingId)
        assertFalse(model.showsRetry)
    }

    @Test
    fun aBadCursorReloadsTheFirstPageOnce() {
        val list = WizardReadingList(WizardKind.TAROT)
        list.replaceCursor("page-2")
        assertTrue(list.onInvalidCursor())
        assertNull(list.cursor)
        assertNull(list.loadError)
        assertFalse(list.onInvalidCursor())
        assertEquals(AppError.InvalidCursor, list.loadError)
        list.onKindChanged()
        assertNull(list.cursor)
        assertNull(list.loadError)
        assertTrue(list.onInvalidCursor())
    }
}
