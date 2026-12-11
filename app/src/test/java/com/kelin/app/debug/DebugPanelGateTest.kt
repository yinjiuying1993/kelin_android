package com.kelin.app.debug

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DebugPanelGateTest {
    @Test
    fun releaseBuildShowsNothing() {
        assertFalse(DebugPanelGate.allows(isDebugBuild = false))
        assertTrue(DebugPanelGate.lines("dev", isDebugBuild = false).isEmpty())
    }

    @Test
    fun debugBuildShowsEnvironmentOnly() {
        assertTrue(DebugPanelGate.allows(isDebugBuild = true))
        assertEquals(listOf("env=dev"), DebugPanelGate.lines("dev", isDebugBuild = true))
    }

    @Test
    fun debugLineDropsTokenShapedEnvironment() {
        val jwt = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9." +
            "eyJzdWIiOiIxMjM0NTY3ODkwIn0.dozjgNryP4J3jVmNHl0w5N_XgL0n3I9PlFUP0THsR8U"
        assertTrue(DebugPanelGate.lines(jwt, isDebugBuild = true).isEmpty())
    }

    @Test
    fun releaseHostSourceHasNoPanelAndDebugHostHasNoSettlementActions() {
        val debug = sourceFile("src/debug/java/com/kelin/app/debug/DebugPanelHost.kt").readText()
        val release = sourceFile("src/release/java/com/kelin/app/debug/DebugPanelHost.kt").readText()
        assertTrue(debug.contains("调试"))
        assertFalse(release.contains("调试"))
        assertFalse(release.contains("Text("))
        listOf("见闻", "百炼", "羁绊", "饱食", "心情", "五维").forEach { phrase ->
            assertFalse(debug.contains(phrase))
            assertFalse(release.contains(phrase))
        }
    }

    private fun sourceFile(relative: String): File {
        val start = File(requireNotNull(System.getProperty("user.dir")))
        generateSequence(start) { it.parentFile }.take(5).forEach { dir ->
            listOf(relative, "app/$relative").forEach { name ->
                val candidate = File(dir, name)
                if (candidate.isFile) return candidate
            }
        }
        error("missing $relative from ${start.absolutePath}")
    }
}
