package com.kelin.app.domain.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WizardLeapSwitchTest {
    @Test
    fun solarHidesTheSwitchAndDropsARequestedLeapMonth() {
        assertFalse(WizardFormRules.showsLeapSwitch(WizardCalendar.SOLAR))
        assertFalse(WizardFormRules.showsLeapSwitch(null))
        assertFalse(WizardFormRules.leapSwitchEnabled(WizardCalendar.SOLAR, 2020, 4))
        assertFalse(WizardFormRules.settledLeapMonth(WizardCalendar.SOLAR, 1998, 3, true))
        val key = WizardFormRules.birthDraftKey(
            calendar = WizardCalendar.SOLAR,
            year = 1998,
            month = 3,
            day = 21,
            hour = 12,
            leapMonth = WizardFormRules.settledLeapMonth(WizardCalendar.SOLAR, 1998, 3, true),
            gender = WizardGender.FEMALE,
        )
        assertTrue(key != null && key.contains("false"))
    }

    @Test
    fun lunarSwitchOpensOnlyForARealLeapMonthAndClosesWhenTheMonthChanges() {
        assertTrue(WizardFormRules.showsLeapSwitch(WizardCalendar.LUNAR))
        assertTrue(WizardFormRules.leapSwitchEnabled(WizardCalendar.LUNAR, 2020, 4))
        assertTrue(WizardFormRules.settledLeapMonth(WizardCalendar.LUNAR, 2020, 4, true))
        assertFalse(WizardFormRules.leapSwitchEnabled(WizardCalendar.LUNAR, 1998, 3))
        assertFalse(WizardFormRules.leapSwitchEnabled(WizardCalendar.LUNAR, null, 4))
        assertFalse(WizardFormRules.settledLeapMonth(WizardCalendar.LUNAR, 2020, 5, true))
        assertTrue(
            WizardFormRules.isValidBirth(
                calendar = WizardCalendar.LUNAR,
                year = 2020,
                month = 4,
                day = 1,
                hour = 12,
                leapMonth = true,
                gender = WizardGender.FEMALE,
            ),
        )
    }

    @Test
    fun hourLabelHasNoLeadingZeroAndAnEmptyListUsesTheLocalLine() {
        assertEquals("0时", WizardFormRules.hourLabel(0))
        assertEquals("12时", WizardFormRules.hourLabel(12))
        assertEquals("23时", WizardFormRules.hourLabel(23))
        assertNull(WizardFormRules.hourLabel(24))
        assertNull(WizardFormRules.hourLabel(null))
        assertEquals("还没有记录", WizardFormRules.EMPTY_HISTORY)
    }
}
