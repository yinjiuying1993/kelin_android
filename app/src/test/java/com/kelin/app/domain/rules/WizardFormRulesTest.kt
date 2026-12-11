package com.kelin.app.domain.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WizardFormRulesTest {
    @Test
    fun solarRejectsAnImpossibleDayAndALeapFlag() {
        assertTrue(WizardFormRules.isValidSolar(1998, 3, 21))
        assertFalse(WizardFormRules.isValidSolar(1998, 2, 30))
        assertFalse(WizardFormRules.isValidSolar(1899, 3, 21))
        assertFalse(
            WizardFormRules.isValidBirth(
                calendar = WizardCalendar.SOLAR,
                year = 1998,
                month = 3,
                day = 21,
                hour = 12,
                leapMonth = true,
                gender = WizardGender.FEMALE,
            ),
        )
        assertTrue(
            WizardFormRules.isValidBirth(
                calendar = WizardCalendar.SOLAR,
                year = 1998,
                month = 3,
                day = 21,
                hour = 12,
                leapMonth = false,
                gender = WizardGender.FEMALE,
            ),
        )
    }

    @Test
    fun lunarLeapMonthMatchesTheKnownYear() {
        assertTrue(WizardFormRules.hasLeapMonth(2020, 4))
        assertFalse(WizardFormRules.hasLeapMonth(1998, 3))
    }

    @Test
    fun calendarLineAndEmptySectionStayLocal() {
        assertEquals(
            "阳历 · 女",
            WizardFormRules.calendarGenderLine(WizardCalendar.SOLAR, false, WizardGender.FEMALE),
        )
        assertEquals(
            "阴历 · 闰月 · 男",
            WizardFormRules.calendarGenderLine(WizardCalendar.LUNAR, true, WizardGender.MALE),
        )
        val empty = WizardFormRules.displaySectionText("")
        assertEquals("这次没有写出来" to true, empty)
        assertEquals("正文" to false, WizardFormRules.displaySectionText("正文"))
    }

    @Test
    fun questionAndNumbersStayInsideTheLocalLimits() {
        assertEquals(3, WizardFormRules.codePointCount("  问一下  "))
        assertEquals(2, WizardFormRules.codePointCount("e\u0301"))
        assertFalse(WizardFormRules.isQuestionAcceptable("   "))
        assertFalse(WizardFormRules.isQuestionAcceptable("问".repeat(201)))
        assertTrue(WizardFormRules.isQuestionAcceptable("问".repeat(200)))
        assertEquals("129", WizardFormRules.digitsOnly("12a9999"))
        assertNull(WizardFormRules.parsedNumber("0"))
        assertNull(WizardFormRules.parsedNumber("1000"))
        assertEquals(8, WizardFormRules.parsedNumber("8"))
        assertEquals(999, WizardFormRules.parsedNumber("999"))
        assertEquals(8 to 16, WizardFormRules.parsedNumbers("8", "16"))
        assertNull(WizardFormRules.parsedNumbers("8", "0"))
    }
}
