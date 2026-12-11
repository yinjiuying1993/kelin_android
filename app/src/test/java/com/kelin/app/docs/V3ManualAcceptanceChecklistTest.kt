package com.kelin.app.docs

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * A3X-T20. The V3 walkthrough exists and stays unticked.
 * A unit test does not call the API or walk a device.
 */
class V3ManualAcceptanceChecklistTest {
    @Test
    fun checklistCoversTenStepsAndIsUnticked() {
        val text = checklist().readText()
        listOf(
            "## 1. 空列表",
            "## 2. 创建",
            "## 3. 保存",
            "## 4. 自测",
            "## 5. 提问",
            "## 6. 记录、追问、评分",
            "## 7. 分数与帮助次数",
            "## 8. 公开页",
            "## 9. 私密后再问",
            "## 10. 删除",
        ).forEach { heading ->
            assertTrue(text.contains(heading))
        }
        assertTrue(text.contains("占位页"))
        assertTrue(text.contains("不是阶段通过"))
        assertTrue(text.contains("request_id"))
        assertTrue(text.contains("官方精灵"))
        assertTrue(text.contains("matched false"))
        assertTrue(text.contains("- [ ]"))
        assertFalse(text.contains("- [x]"))
        assertFalse(text.contains("- [X]"))
    }

    private fun checklist(): File {
        val start = File(requireNotNull(System.getProperty("user.dir")))
        generateSequence(start) { it.parentFile }.take(5).forEach { dir ->
            listOf(
                "docs/V3_MANUAL_ACCEPTANCE.md",
                "5_android/docs/V3_MANUAL_ACCEPTANCE.md",
            ).forEach { name ->
                val candidate = File(dir, name)
                if (candidate.isFile) return candidate
            }
        }
        error("V3_MANUAL_ACCEPTANCE.md not found from ${start.absolutePath}")
    }
}
