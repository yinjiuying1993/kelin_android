package com.kelin.app.feature.wizard

import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.rules.WizardCalendar
import com.kelin.app.domain.rules.WizardFormRules
import com.kelin.app.domain.rules.WizardGender
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WizardEntryFormScreenTest {
    @Test
    fun theStartButtonStaysClosedUntilTheDraftIsReady() {
        val birth = WizardBirthForm()
        assertFalse(birth.canStart(inFlight = false))
        birth.calendar = WizardCalendar.SOLAR
        birth.gender = WizardGender.FEMALE
        birth.hour = 12
        birth.yearText = "1998"
        birth.monthText = "3"
        birth.dayText = "21"
        assertTrue(birth.canStart(inFlight = false))

        val divination = WizardDivinationForm()
        assertFalse(divination.canStart(inFlight = false))
        divination.setFirst("8")
        divination.setSecond("16")
        divination.question = "问一下"
        assertTrue(divination.canStart(inFlight = false))

        val tarot = WizardTarotForm()
        assertFalse(tarot.canStart(inFlight = false))
        tarot.question = "问一下"
        assertTrue(tarot.canStart(inFlight = false))
        assertEquals("0/200", WizardFormRules.questionCounter(""))
    }

    @Test
    fun theFormScreenKeepsTheStartCopyAndLeavesOutExtraPages() {
        val source = formScreenSource()
        assertTrue(source.contains("启盘排演 · 测算正缘"))
        assertTrue(source.contains("启盘排演 · 推演紫微"))
        assertTrue(source.contains("开始解卦 · 灵数定爻"))
        assertTrue(source.contains("开始抽牌 · 感应牌阵"))
        assertTrue(source.contains("WizardFormRules.QUESTION_PLACEHOLDER"))
        assertTrue(source.contains("WizardFormRules.EMPTY_HISTORY"))
        assertTrue(source.contains("WizardFormRules.showsLeapSwitch"))
        assertFalse(source.contains("十二宫"))
        assertFalse(source.contains("大运"))
        assertFalse(source.contains("随缘定数"))
        assertFalse(source.contains("/wizard"))
        assertFalse(source.contains("pillars"))
        assertEquals("桃花", WizardHub.ENTRIES.first { it.kind == WizardKind.PEACH }.title)
    }

    private fun formScreenSource(): String {
        val start = File(requireNotNull(System.getProperty("user.dir")))
        val root = generateSequence(start) { it.parentFile }.take(5).first { dir ->
            File(dir, "app/src/main").isDirectory
        }
        return File(root, "app/src/main/java/com/kelin/app/feature/wizard/WizardEntryFormScreen.kt").readText()
    }
}
