package com.kelin.app.feature.wizard

import com.kelin.app.domain.rules.WizardCalendar
import com.kelin.app.domain.rules.WizardGender
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WizardStartFormTest {
    @Test
    fun birthStartsUnsetAndIgnoresALeapMonthOnTheSolarCalendar() {
        val form = WizardBirthForm()
        assertNull(form.calendar)
        assertNull(form.gender)
        assertNull(form.hour)
        assertFalse(form.canStart(inFlight = false))
        form.yearText = "1998"
        form.monthText = "3"
        form.dayText = "21"
        form.hour = 12
        form.leapRequested = true
        assertFalse(form.canStart(inFlight = false))
        form.calendar = WizardCalendar.SOLAR
        form.gender = WizardGender.FEMALE
        val key = form.draftKey()
        assertTrue(form.canStart(inFlight = false))
        assertFalse(form.canStart(inFlight = true))
        assertTrue(key != null && key.contains("false"))
        assertFalse(key!!.contains("甲"))
    }

    @Test
    fun divinationKeepsTwoNumbersAndDropsSigns() {
        val form = WizardDivinationForm()
        form.setFirst("12.9")
        form.setSecond("-16a")
        assertEquals("129", form.firstText)
        assertEquals("16", form.secondText)
        form.question = "  问一下  "
        assertTrue(form.canStart(inFlight = false))
        assertEquals("129\u000016\u0000问一下", form.draftKey())
        form.setFirst("1000")
        assertEquals("999", form.firstText)
        form.setFirst("0")
        assertEquals("0", form.firstText)
        assertFalse(form.canStart(inFlight = false))
    }

    @Test
    fun tarotStartsFromTheQuestionAlone() {
        val form = WizardTarotForm()
        assertFalse(form.canStart(inFlight = false))
        form.question = "  问一下  "
        assertEquals("问一下", form.draftKey())
        assertTrue(form.canStart(inFlight = false))
        assertFalse(form.canStart(inFlight = true))
        form.question = "问".repeat(201)
        assertFalse(form.canStart(inFlight = false))
    }
}
