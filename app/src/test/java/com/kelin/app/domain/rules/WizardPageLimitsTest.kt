package com.kelin.app.domain.rules

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WizardPageLimitsTest {
    @Test
    fun thePhoneDoesNotChartCastOrDraw() {
        assertFalse(WizardPageLimits.phoneCharts)
        assertFalse(WizardPageLimits.phoneCasts)
        assertFalse(WizardPageLimits.phoneDraws)
    }

    @Test
    fun wizardSourcesLeaveOutTheExcludedPages() {
        val texts = wizardSources().map { it.readText() }
        assertTrue(texts.isNotEmpty())
        listOf(
            "蛋温",
            "五维",
            "阶段进化",
            "大运",
            "旺衰",
            "十二宫",
            "大限",
            "神煞",
            "体用",
            "互卦",
            "时间起卦",
            "外应",
            "三数起卦",
            "五牌阵",
            "月亮牌阵",
            "马蹄形",
            "凯尔特",
            "提示词",
            "重选形象",
            "pillars",
            "/wizard",
            "CHART_FAILED",
            "CAST_FAILED",
            "DRAW_FAILED",
        ).forEach { phrase ->
            texts.forEach { text ->
                assertFalse("$phrase in wizard source", text.contains(phrase))
            }
        }
    }

    private fun wizardSources(): List<File> {
        val main = File(moduleRoot(), "app/src/main/java/com/kelin/app")
        val feature = File(main, "feature/wizard").walkTopDown().filter { it.extension == "kt" }
        val rules = File(main, "domain/rules").listFiles().orEmpty()
            .filter { it.isFile && it.extension == "kt" && it.name.startsWith("Wizard") }
        val model = File(main, "domain/model/WizardModels.kt")
        return feature.toList() + rules + listOf(model)
    }

    private fun moduleRoot(): File {
        val start = File(requireNotNull(System.getProperty("user.dir")))
        generateSequence(start) { it.parentFile }.take(5).forEach { dir ->
            if (File(dir, "app/src/main").isDirectory) return dir
        }
        error("android module root not found from ${start.absolutePath}")
    }
}
