package com.kelin.app.domain.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WizardQuestionCounterTest {
    @Test
    fun counterUsesTheSameTrimmedTextThatWouldBeSubmitted() {
        assertEquals("想问的事写在这里", WizardFormRules.QUESTION_PLACEHOLDER)
        assertEquals("3/200", WizardFormRules.questionCounter("  问一下  "))
        assertEquals("问一下", WizardFormRules.trimmedQuestion("  问一下  "))
        assertFalse(WizardFormRules.questionCounterIsDanger("  问一下  "))
        assertTrue(WizardFormRules.isQuestionAcceptable("  问一下  "))
        assertEquals("2/200", WizardFormRules.questionCounter("e\u0301"))
    }

    @Test
    fun blankStaysSecondaryAndOverTwoHundredTurnsDanger() {
        assertEquals("0/200", WizardFormRules.questionCounter("   "))
        assertFalse(WizardFormRules.questionCounterIsDanger("   "))
        assertFalse(WizardFormRules.isQuestionAcceptable("   "))
        assertEquals("200/200", WizardFormRules.questionCounter("问".repeat(200)))
        assertFalse(WizardFormRules.questionCounterIsDanger("问".repeat(200)))
        assertTrue(WizardFormRules.isQuestionAcceptable("问".repeat(200)))
        assertEquals("201/200", WizardFormRules.questionCounter("问".repeat(201)))
        assertTrue(WizardFormRules.questionCounterIsDanger("问".repeat(201)))
        assertFalse(WizardFormRules.isQuestionAcceptable("问".repeat(201)))
    }
}
