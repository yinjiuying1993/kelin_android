package com.kelin.app.docs

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * A10-T03. The checklist exists and stays unticked.
 * A unit test does not perform the device walkthrough.
 */
class ManualAcceptanceChecklistTest {
    @Test
    fun checklistCoversFivePathsAndIsUnticked() {
        val text = checklist().readText()
        listOf("## 启动", "## 孵化", "## 房间", "## 聊天", "## 记忆").forEach { heading ->
            assertTrue(text.contains(heading))
        }
        assertTrue(text.contains("占位页"))
        assertTrue(text.contains("- [ ]"))
        assertFalse(text.contains("- [x]"))
        assertFalse(text.contains("- [X]"))
        assertTrue(text.contains("不是阶段通过"))
    }

    private fun checklist(): File {
        val start = File(requireNotNull(System.getProperty("user.dir")))
        generateSequence(start) { it.parentFile }.take(5).forEach { dir ->
            listOf(
                "docs/MANUAL_ACCEPTANCE.md",
                "5_android/docs/MANUAL_ACCEPTANCE.md",
            ).forEach { name ->
                val candidate = File(dir, name)
                if (candidate.isFile) return candidate
            }
        }
        error("MANUAL_ACCEPTANCE.md not found from ${start.absolutePath}")
    }
}
