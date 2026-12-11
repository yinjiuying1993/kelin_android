package com.kelin.app.domain.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WizardVerseRulesTest {
    @Test
    fun verseBreaksAfterTheFirstPeriodAndKeepsTheMarks() {
        val verse = "坤厚载物守初心，龙战归真道自生。剥极必复春阳动，行止由心万事亨。"
        val shown = WizardFormRules.verseDisplay(verse)
        assertFalse(shown.second)
        assertEquals("坤厚载物守初心，龙战归真道自生。\n剥极必复春阳动，行止由心万事亨。", shown.first)
        assertEquals("没有句号的句子", WizardFormRules.verseDisplay("没有句号的句子").first)
        assertEquals("。", WizardFormRules.verseDisplay("。").first)
    }

    @Test
    fun emptyVerseUsesThePlaceholderAndMovingLinesStayLocal() {
        val empty = WizardFormRules.verseDisplay("")
        assertTrue(empty.second)
        assertEquals("这次没有写出来", empty.first)
        assertEquals("动爻 一", WizardFormRules.movingLineTitle(1))
        assertEquals("动爻 六", WizardFormRules.movingLineTitle(6))
        assertEquals("动爻 7", WizardFormRules.movingLineTitle(7))
    }
}
