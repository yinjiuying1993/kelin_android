package com.kelin.app.feature.wizard

import com.kelin.app.core.error.AppError
import com.kelin.app.domain.rules.WizardSubmitRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WizardWaitingScreenTest {
    @Test
    fun theWaitingCopyAndRetryMatchTheSubmitRules() {
        assertEquals("正在写", WizardSubmitRules.waitingLine(null))
        assertEquals("连不上，再试一次", WizardSubmitRules.waitingLine(AppError.NetworkUnavailable))
        assertTrue(WizardSubmitRules.showsRetry(AppError.NetworkUnavailable))
        assertEquals("这次没排出来", WizardSubmitRules.waitingLine(AppError.ChartFailed))
        assertEquals("这句话不能发", WizardSubmitRules.waitingLine(AppError.ModerationRejected))
        assertFalse(WizardSubmitRules.showsRetry(AppError.ModerationRejected))
        val source = waitingScreenSource()
        assertTrue(source.contains("WizardSubmitRules.waitingLine"))
        assertTrue(source.contains("再试一次"))
        assertFalse(source.contains("返回"))
        assertFalse(source.contains("/wizard"))
        assertFalse(source.contains("pillars"))
        assertFalse(source.contains("十二宫"))
    }

    private fun waitingScreenSource(): String {
        val start = File(requireNotNull(System.getProperty("user.dir")))
        val root = generateSequence(start) { it.parentFile }.take(5).first { dir ->
            File(dir, "app/src/main").isDirectory
        }
        return File(root, "app/src/main/java/com/kelin/app/feature/wizard/WizardWaitingScreen.kt").readText()
    }
}
