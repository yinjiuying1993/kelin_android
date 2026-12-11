package com.kelin.app.domain.rules

import com.kelin.app.domain.model.FeedKind
import com.kelin.app.domain.model.QuotaUsage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuotaPresentationRulesTest {
    private val quotas = listOf(
        QuotaUsage("food", used = 1, limit = 3, resetAt = "2026-09-08T16:00:00Z"),
        QuotaUsage("chat", used = 12, limit = 100, resetAt = "2026-09-08T16:00:00Z"),
        QuotaUsage("tts", used = 20, limit = 20, resetAt = "2026-09-08T16:00:00Z"),
    )

    @Test
    fun displaysServerUsedLimitWithoutLocalMath() {
        val food = requireNotNull(QuotaPresentationRules.chip(FeedKind.FOOD, quotas))
        assertEquals("food", food.capability)
        assertEquals(1, food.used)
        assertEquals(3, food.limit)
        assertEquals("今日 1/3", food.text)
        assertFalse(food.isExhausted)
        assertEquals(2, QuotaPresentationRules.remaining(quotas.first()))
    }

    @Test
    fun missingCapabilityYieldsNullChip() {
        assertNull(QuotaPresentationRules.chip(FeedKind.KNOWLEDGE, quotas))
        assertNull(QuotaPresentationRules.chip(FeedKind.EMOTION, quotas))
        assertNull(QuotaPresentationRules.capabilityFor(FeedKind.PROMISE))
    }

    @Test
    fun exhaustedDisablesWithoutLocalBump() {
        val tts = requireNotNull(QuotaPresentationRules.chip("tts", quotas))
        assertTrue(tts.isExhausted)
        assertEquals(0, QuotaPresentationRules.remaining(quotas[2]))
        assertTrue(
            runCatching { FeedSettlementBan.bumpUsedLocally(quotas.first()) }.isFailure,
        )
        assertTrue(
            runCatching { FeedSettlementBan.decrementQuotaLocally(quotas.first()) }.isFailure,
        )
    }
}
