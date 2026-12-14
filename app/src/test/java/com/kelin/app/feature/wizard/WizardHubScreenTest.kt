package com.kelin.app.feature.wizard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WizardHubScreenTest {
    @Test
    fun theHubScreenShowsFourEntriesAndMottoCardWithoutNetworkCalls() {
        assertEquals("巫师", WizardHub.PAGE_TITLE)
        assertEquals(
            listOf("桃花", "紫微", "求签", "塔罗"),
            WizardHub.ENTRIES.map { it.title },
        )
        val source = hubScreenSource()
        assertTrue(source.contains("WizardHub.PAGE_TITLE"))
        assertTrue(source.contains("WizardHub.ENTRIES"))
        assertTrue(source.contains("statusLine"))
        assertTrue(source.contains("WizardMottoCard"))
        assertFalse(source.contains("/wizard"))
    }

    private fun hubScreenSource(): String {
        val start = File(requireNotNull(System.getProperty("user.dir")))
        val root = generateSequence(start) { it.parentFile }.take(5).first { dir ->
            File(dir, "app/src/main").isDirectory
        }
        return File(root, "app/src/main/java/com/kelin/app/feature/wizard/WizardHubScreen.kt").readText()
    }
}
