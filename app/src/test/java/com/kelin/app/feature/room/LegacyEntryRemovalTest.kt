package com.kelin.app.feature.room

import com.kelin.app.domain.model.FeedKind
import com.kelin.app.domain.model.MemoryFilter
import com.kelin.app.domain.model.MemoryType
import com.kelin.app.domain.model.RecallMethod
import com.kelin.app.domain.model.RoomCanvasLayer
import com.kelin.app.domain.model.RoomMoreMenuDestination
import com.kelin.app.domain.rules.FeedPresentationRules
import com.kelin.app.domain.rules.LostPresentationRules
import com.kelin.app.domain.rules.MemoryPresentationRules
import com.kelin.app.domain.rules.RoomMoreMenuRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * A10-T01. V0-only entries stay off the room, feed, memory, and recall surfaces.
 */
class LegacyEntryRemovalTest {
    private val removedPhrases = listOf(
        "见闻",
        "看看旧见闻",
        "选照片",
        "选地点",
        "通知",
        "勿扰",
        "口癖",
        "学者纹",
    )

    @Test
    fun moreMenuSettingsRowDoesNotOfferNotifications() {
        val subtitle = RoomMoreMenuRules.make(
            spirit = sampleSpirit(),
            latestMemories = emptyList(),
        ).rows.last().subtitle
        assertEquals("播报 · 数据管理", subtitle)
        assertFalse(subtitle.contains("通知"))
        assertFalse(subtitle.contains("勿扰"))
    }

    @Test
    fun v1SurfacesDoNotExposeRemovedEntries() {
        assertEquals(
            listOf(
                RoomMoreMenuDestination.MEMORY,
                RoomMoreMenuDestination.MESSAGES,
                RoomMoreMenuDestination.SOCIAL,
                RoomMoreMenuDestination.SETTINGS,
            ),
            RoomMoreMenuDestination.entries,
        )
        assertEquals(
            listOf("口粮", "知识", "情绪", "约定"),
            FeedKind.entries.map(FeedPresentationRules::title),
        )
        assertEquals(
            listOf("偏好", "知识", "情绪", "关系"),
            MemoryType.entries.map(MemoryPresentationRules::typeTitle),
        )
        assertFalse(MemoryFilter.entries.any { it.name == "SPEECH" || it.name == "SIGHT" })
        assertEquals(listOf(RecallMethod.FOOD), RecallMethod.entries)
        assertEquals("叫它回来", LostPresentationRules.foodButton)
        assertFalse(LostPresentationRules.foodButton.contains("见闻"))
        assertTrue(RoomCanvasLayer.forbiddenLegacyLayers.containsAll(listOf("weather", "motion", "light", "pending_sight")))
        val intents = File(sourceRoot(), "com/kelin/app/domain/model/RoomUserIntent.kt").readText()
        listOf("Sight", "Notification", "Weather", "Scholar", "Device").forEach { name ->
            assertFalse(intents.contains(name))
        }
    }

    @Test
    fun mainSourcesDoNotQuoteRemovedEntryTitles() {
        val root = sourceRoot()
        val offenders = root.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .flatMap { file ->
                val literals = stringLiterals(file.readText())
                removedPhrases.filter { phrase -> literals.any { it.contains(phrase) } }
                    .map { phrase -> "${file.relativeTo(root).path}:$phrase" }
            }
            .toList()
        assertTrue(offenders.toString(), offenders.isEmpty())
    }

    private fun stringLiterals(source: String): List<String> {
        val triples = Regex("\"\"\"[\\s\\S]*?\"\"\"").findAll(source).map { it.value }.toList()
        val withoutTriples = Regex("\"\"\"[\\s\\S]*?\"\"\"").replace(source, "")
        val doubles = Regex(""""(?:\\.|[^"\\])*"""").findAll(withoutTriples).map { it.value }.toList()
        return triples + doubles
    }

    private fun sourceRoot(): File {
        val start = File(requireNotNull(System.getProperty("user.dir")))
        val names = listOf("src/main/java", "app/src/main/java")
        generateSequence(start) { it.parentFile }.take(5).forEach { dir ->
            names.forEach { name ->
                val candidate = File(dir, name)
                if (File(candidate, "com/kelin/app").isDirectory) return candidate
            }
        }
        error("main sources not found from ${start.absolutePath}")
    }

    private fun sampleSpirit() = com.kelin.app.domain.model.Spirit(
        id = java.util.UUID.fromString("20000000-0000-4000-8000-000000000001"),
        name = "雾生",
        egg = com.kelin.app.domain.model.EggType.WARM,
        inviteCode = "ABCD2345",
        stage = com.kelin.app.domain.model.SpiritStage.FORMED,
        status = com.kelin.app.domain.model.PresenceStatus.HOME,
        version = 1,
        hatchedAt = "2026-09-01T00:00:00Z",
        createdAt = "2026-09-01T00:00:00Z",
    )
}
