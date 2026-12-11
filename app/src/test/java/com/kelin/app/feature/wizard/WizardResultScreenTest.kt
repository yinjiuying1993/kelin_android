package com.kelin.app.feature.wizard

import com.kelin.app.data.wizard.UnwiredWizardService
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.rules.WizardCalendar
import com.kelin.app.domain.rules.WizardGender
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WizardResultScreenTest {
    @Test
    fun aFinishedWriteOpensPresentedBlocksAndEmptyOnesStayApart() = runTest {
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
        flow.send()
        val page = flow.presented
        assertEquals(
            listOf("格局", "日主五行纳音", "姻缘", "财运", "事业"),
            page.blocks.map { it.title },
        )
        assertEquals("样例格局", page.blocks[0].text)
        assertTrue(page.blocks[3].placeholder)
        assertEquals("这次没有写出来", page.blocks[3].text)
        assertFalse(page.blocks[3].text.contains("样例事业"))
        val source = resultScreenSource()
        assertTrue(source.contains("presented.blocks"))
        assertTrue(source.contains("返回"))
        assertFalse(source.contains("十二宫"))
        assertFalse(source.contains("大运"))
        assertFalse(source.contains("/wizard"))
        assertFalse(source.contains("pillars"))
    }

    private fun resultScreenSource(): String {
        val start = File(requireNotNull(System.getProperty("user.dir")))
        val root = generateSequence(start) { it.parentFile }.take(5).first { dir ->
            File(dir, "app/src/main").isDirectory
        }
        return File(root, "app/src/main/java/com/kelin/app/feature/wizard/WizardResultScreen.kt").readText()
    }
}
