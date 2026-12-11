package com.kelin.app.domain.rules

import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.model.WizardPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WizardResultRulesTest {
    @Test
    fun anEmptyPeachBlockDoesNotBorrowTheNextText() {
        val blocks = WizardResultRules.blocks(
            WizardKind.PEACH,
            listOf("", "日主这段", "", "财运这段", ""),
        )
        assertEquals(listOf("格局", "日主五行纳音", "姻缘", "财运", "事业"), blocks.map { it.title })
        assertTrue(blocks[0].placeholder)
        assertEquals("这次没有写出来", blocks[0].text)
        assertEquals("日主这段", blocks[1].text)
        assertTrue(blocks[2].placeholder)
        assertEquals("财运这段", blocks[3].text)
        assertFalse(blocks[2].text.contains("财运这段"))
    }

    @Test
    fun ziweiKeepsThreeBlocksAndDivinationKeepsTheVerseApartFromTheAnswer() {
        val ziwei = WizardResultRules.titles(WizardKind.ZIWEI)
        assertEquals(listOf("婚姻", "事业", "财运"), ziwei)
        assertFalse(ziwei.contains("格局"))
        assertFalse(ziwei.contains("十二宫"))
        val verse = "坤厚载物守初心，龙战归真道自生。剥极必复春阳动，行止由心万事亨。"
        val blocks = WizardResultRules.blocks(WizardKind.DIVINATION, listOf(verse, ""))
        assertEquals("签语", blocks[0].title)
        assertEquals("坤厚载物守初心，龙战归真道自生。\n剥极必复春阳动，行止由心万事亨。", blocks[0].text)
        assertTrue(blocks[1].placeholder)
        assertFalse(blocks[1].text.contains("坤厚"))
        assertEquals("上上签" to false, WizardResultRules.gradeLine("上上签"))
        assertEquals("这次没有写出来" to true, WizardResultRules.gradeLine(""))
        assertEquals("这次没有写出来" to true, WizardResultRules.gradeLine("大吉"))
    }

    @Test
    fun openingHistorySkipsWaitingAndTheResultHasNoFollowUpActions() {
        val tarot = WizardResultRules.blocks(WizardKind.TAROT, listOf("过去这段", "", "未来这段"))
        assertEquals(listOf("过去", "现在", "未来"), tarot.map { it.title })
        assertEquals("过去这段", tarot[0].text)
        assertTrue(tarot[1].placeholder)
        assertEquals("未来这段", tarot[2].text)
        assertEquals(WizardPhase.RESULT, WizardResultRules.phaseWhenOpeningHistory())
        assertTrue(WizardResultRules.resultActions().isEmpty())
    }
}
