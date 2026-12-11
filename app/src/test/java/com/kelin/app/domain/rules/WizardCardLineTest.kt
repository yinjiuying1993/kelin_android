package com.kelin.app.domain.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WizardCardLineTest {
    @Test
    fun aCardLineKeepsTheGivenNameAndTheFacing() {
        val reversed = WizardResultRules.cardLine("现在", "圣杯Ace", reversed = true)
        assertEquals("现在  圣杯Ace · 逆位", reversed.first)
        assertFalse(reversed.second)
        val upright = WizardResultRules.cardLine("未来", "太阳", reversed = false)
        assertEquals("未来  太阳 · 正位", upright.first)
        val missing = WizardResultRules.cardLine("过去", "", reversed = false)
        assertEquals("这次没有写出来" to true, missing)
        assertEquals("这次没有写出来" to true, WizardResultRules.cardLine("past", "愚者", reversed = false))
    }

    @Test
    fun cardsStayInPastPresentFutureOrderWithoutBorrowingNames() {
        val lines = WizardResultRules.orderedCardLines(
            listOf(
                Triple("未来", "太阳", false),
                Triple("过去", "愚者", false),
                Triple("现在", "", true),
            ),
        )
        assertEquals("过去  愚者 · 正位", lines[0].first)
        assertEquals("这次没有写出来", lines[1].first)
        assertTrue(lines[1].second)
        assertEquals("未来  太阳 · 正位", lines[2].first)
        assertFalse(lines[1].first.contains("太阳"))
        assertFalse(lines[1].first.contains("愚者"))
    }
}
