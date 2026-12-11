package com.kelin.app.feature.wizard

import com.kelin.app.data.wizard.UnwiredWizardService
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.rules.WizardCalendar
import com.kelin.app.domain.rules.WizardFormRules
import com.kelin.app.domain.rules.WizardGender
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.ZoneId

class WizardFormHistoryScreenTest {
    @Test
    fun theFormHistoryUsesServerSummaryAndOpensOnlyThatDetail() = runTest {
        val service = UnwiredWizardService()
        val birth = WizardBirthForm().apply {
            calendar = WizardCalendar.SOLAR
            gender = WizardGender.FEMALE
            hour = 12
            yearText = "1998"
            monthText = "3"
            dayText = "21"
        }
        val flow = WizardEntryFlow(
            service = service,
            hub = WizardHub(),
            birth = birth,
            divination = WizardDivinationForm(),
            tarot = WizardTarotForm(),
            kind = WizardKind.PEACH,
        )
        assertTrue(flow.open(hasSpirit = true))
        flow.loadHistory()
        assertEquals(WizardFormRules.EMPTY_HISTORY, flow.history.emptyLine())
        flow.send()
        flow.loadHistory()
        val lines = flow.history.lines(ZoneId.of("Asia/Shanghai"))
        assertEquals(1, lines.size)
        assertTrue(lines[0].primary.contains("阳历"))
        assertEquals("11月19日", lines[0].dateLine)
        assertNull(flow.history.emptyLine())
        flow.openRecord(flow.history.items.single())
        assertEquals("样例格局", flow.presented.blocks[0].text)
        val source = formScreenSource()
        assertTrue(source.contains("historyLines"))
        assertTrue(source.contains("onOpenHistory"))
        assertFalse(source.contains("十二宫"))
        assertFalse(source.contains("/wizard"))
        assertFalse(source.contains("pillars"))
    }

    private fun formScreenSource(): String {
        val start = File(requireNotNull(System.getProperty("user.dir")))
        val root = generateSequence(start) { it.parentFile }.take(5).first { dir ->
            File(dir, "app/src/main").isDirectory
        }
        return File(root, "app/src/main/java/com/kelin/app/feature/wizard/WizardEntryFormScreen.kt").readText()
    }
}
