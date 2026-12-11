package com.kelin.app.docs

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * A10-T04. The command index is the one command this phase actually ran.
 */
class CommandIndexFreezeTest {
    private val frozen =
        """.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon"""

    @Test
    fun readmeAndDevelopmentIndexTheSameCommand() {
        val readme = section(readme(), "## 构建与测试", "### 验证记录")
        val development = section(development(), "## 命令索引", "## 配置")
        assertTrue(readme.contains(frozen))
        assertTrue(development.contains(frozen))
        assertTrue(readme.contains("connectedDebugAndroidTest` 没有跑过"))
        assertTrue(development.contains("`connectedDebugAndroidTest` 没有跑过"))
        assertFalse(readme.contains(":app:assembleRelease"))
        assertFalse(development.contains(":app:assembleRelease"))
        assertFalse(development.contains("| Release APK |"))
        assertFalse(development.contains("connectedDebugAndroidTest` |"))
    }

    private fun section(text: String, start: String, end: String): String {
        val from = text.indexOf(start)
        val to = text.indexOf(end, from + start.length)
        assertTrue(from >= 0)
        assertTrue(to > from)
        return text.substring(from, to)
    }

    private fun readme(): String = repoFile("README.md").readText()

    private fun development(): String = repoFile("docs/DEVELOPMENT.md").readText()

    private fun repoFile(relative: String): File {
        val start = File(requireNotNull(System.getProperty("user.dir")))
        generateSequence(start) { it.parentFile }.take(5).forEach { dir ->
            listOf(relative, "5_android/$relative").forEach { name ->
                val candidate = File(dir, name)
                if (candidate.isFile && candidate.readText().contains("刻灵 Android")) return candidate
            }
        }
        error("$relative not found from ${start.absolutePath}")
    }
}
