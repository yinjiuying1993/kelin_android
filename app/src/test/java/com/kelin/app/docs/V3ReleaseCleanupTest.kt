package com.kelin.app.docs

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * A3X-T21. Release sources do not ship ask/craft fakes or a lab IP.
 * The manual walkthrough stays unticked.
 */
class V3ReleaseCleanupTest {
    @Test
    fun releaseSourcesOmitFakesLabIpAndV3Placeholder() {
        val root = moduleRoot()
        val main = File(root, "app/src/main")
        val release = File(root, "app/src/release")
        val mainText = kotlinText(main)
        val releaseText = kotlinText(release)
        listOf(mainText, releaseText).forEach { text ->
            assertFalse(text.contains("/api/v1/v3"))
            assertFalse(text.contains("/v3/"))
            assertFalse(text.contains("192.168."))
            assertFalse(text.contains("10.0.2.2"))
            assertFalse(text.contains("class FakeAskService"))
            assertFalse(text.contains("class FakeCraftService"))
            assertFalse(text.contains("先烧开，再放凉到大约八十度。"))
        }
        val preview = File(root, "app/src/debug/java/com/kelin/app/KelinPlaceholderPreview.kt")
        assertTrue(preview.isFile)
        assertTrue(preview.readText().contains("10.0.2.2"))
        val gradle = File(root, "app/build.gradle.kts").readText()
        val releaseBlock = gradle.substringAfter("release {").substringBefore("compileOptions")
        assertFalse(releaseBlock.contains("10.0.2.2"))
        assertFalse(releaseBlock.contains("192.168."))
        assertTrue(File(root, "app/src/test/java/com/kelin/app/data/ask/FakeAskService.kt").isFile)
        assertTrue(File(root, "app/src/test/java/com/kelin/app/data/craft/FakeCraftService.kt").isFile)
    }

    @Test
    fun implementationChecklistLeavesTheWalkthroughUnticked() {
        val root = moduleRoot()
        val development = File(root, "docs/DEVELOPMENT.md").readText()
        assertTrue(development.contains("## 传艺 / 问艺实现清单（A3X-T21）"))
        assertTrue(development.contains("- [x] DTO 与路径可严格解码。未知键失败"))
        assertTrue(development.contains("- [ ] 联调清单人工验收（真机 + 本机 API，记录 `request_id`）"))
        val walkthrough = File(root, "docs/V3_MANUAL_ACCEPTANCE.md").readText()
        assertFalse(walkthrough.contains("- [x]"))
        assertFalse(walkthrough.contains("- [X]"))
    }

    private fun kotlinText(dir: File): String {
        if (!dir.isDirectory) return ""
        return dir.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .joinToString("\n") { it.readText() }
    }

    private fun moduleRoot(): File {
        val start = File(requireNotNull(System.getProperty("user.dir")))
        generateSequence(start) { it.parentFile }.take(5).forEach { dir ->
            if (File(dir, "app/src/main").isDirectory && File(dir, "docs/DEVELOPMENT.md").isFile) {
                return dir
            }
        }
        error("android module root not found from ${start.absolutePath}")
    }
}
