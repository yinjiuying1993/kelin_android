package com.kelin.app.feature.memory

import com.kelin.app.core.log.KelinLogRedaction
import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asReader
import com.kelin.app.data.memory.FakeMemoryService
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.domain.model.MemoryFilter
import com.kelin.app.domain.model.MemoryPage
import com.kelin.app.domain.model.MemoryPublic
import com.kelin.app.domain.model.MemoryStatus
import com.kelin.app.domain.model.MemoryType
import com.kelin.app.domain.model.MemoryTypeTint
import com.kelin.app.domain.rules.MemoryPresentationRules
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset
import java.util.UUID

class MemoryDetailSheetTest {
    private val json = KelinJson.api
    private val bootstrapSerializer =
        ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())

    @Test
    fun presentationMapsTypeImpactStatusAndTime() {
        val memory = sample(
            type = MemoryType.PREFERENCE,
            summary = "不要叫宝宝，要叫阿年",
            status = MemoryStatus.ACTIVE,
            createdAt = "2026-09-08T12:30:00Z",
        )
        val detail = MemoryPresentationRules.detail(memory, ZoneOffset.UTC)

        assertEquals("偏好", detail.typeTitle)
        assertEquals("称呼", detail.impactTitle)
        assertEquals("还在用", detail.statusTitle)
        assertEquals(MemoryTypeTint.COLD, detail.tint)
        assertEquals("“不要叫宝宝，要叫阿年”", detail.quotedSummary)
        assertEquals("2026年9月8日 12:30", detail.timeText)

        assertEquals("情绪", MemoryPresentationRules.typeTitle(MemoryType.EMOTION))
        assertEquals("已封存", MemoryPresentationRules.statusTitle(MemoryStatus.SEALED))
        assertEquals("已删除", MemoryPresentationRules.statusTitle(MemoryStatus.DELETED))
        assertEquals("知识", MemoryPresentationRules.impactTitle(MemoryType.KNOWLEDGE))
        assertEquals("关系", MemoryPresentationRules.typeTitle(MemoryType.RELATIONSHIP))
    }

    @Test
    fun featureSelectsDetailFromPagedItemsAndDismisses() = runTest {
        val memory = sample(
            type = MemoryType.EMOTION,
            summary = "雨夜里的一盏路灯",
        )
        val page = MemoryPage(
            items = listOf(memory),
            tombstones = emptyList(),
            nextCursor = null,
            hasMore = false,
            snapshotAt = "2026-09-08T00:00:00Z",
        )
        val service = FakeMemoryService(
            pages = mapOf(FakeMemoryService.Key(MemoryFilter.ALL, null) to page),
        )
        val feature = MemoryFeatureModel(SessionStore().asReader(), service)
        feature.reload()

        feature.select(memory.id)
        assertEquals(memory.id, feature.selectedMemoryId)
        val detail = requireNotNull(feature.selectedDetail)
        assertEquals("雨夜里的一盏路灯", detail.memory.summary)
        assertEquals("情绪", detail.typeTitle)
        assertEquals("情绪", detail.impactTitle)
        assertEquals("还在用", detail.statusTitle)

        feature.dismissDetail()
        assertNull(feature.selectedMemoryId)
        assertNull(feature.selectedDetail)
    }

    @Test
    fun featureSelectsDetailFromBootstrapLatestMemories() {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/full_user.json"))
        val memory = requireNotNull(store.snapshot?.latestMemories?.firstOrNull())
        val feature = MemoryFeatureModel(store.asReader())

        feature.select(memory.id)
        assertEquals(memory.id, feature.selectedMemoryId)
        assertNotNull(feature.selectedDetail)
        assertEquals(memory.summary, feature.selectedDetail!!.memory.summary)
    }

    @Test
    fun diagnosticLogsNeverContainMemoryBody() = runTest {
        val summary = "不要叫宝宝，要叫阿年"
        val memory = sample(summary = summary)
        val opened = KelinLogRedaction.memoryDetailOpened(memory)
        val closed = KelinLogRedaction.memoryDetailClosed(memory.id)

        assertTrue(opened.contains(memory.id.toString()))
        assertTrue(opened.contains("preference"))
        assertTrue(opened.contains("active"))
        assertFalse(KelinLogRedaction.containsMemoryBody(opened, summary))
        assertFalse(opened.contains(summary))
        assertFalse(closed.contains(summary))

        val page = MemoryPage(
            items = listOf(memory),
            tombstones = emptyList(),
            nextCursor = null,
            hasMore = false,
            snapshotAt = "2026-09-08T00:00:00Z",
        )
        val service = FakeMemoryService(
            pages = mapOf(FakeMemoryService.Key(MemoryFilter.ALL, null) to page),
        )
        val feature = MemoryFeatureModel(SessionStore().asReader(), service)
        feature.reload()
        feature.select(memory.id)
        assertFalse(
            KelinLogRedaction.containsMemoryBody(
                requireNotNull(feature.lastDiagnosticLog),
                summary,
            ),
        )
        feature.dismissDetail()
        assertFalse(
            KelinLogRedaction.containsMemoryBody(
                requireNotNull(feature.lastDiagnosticLog),
                summary,
            ),
        )
    }

    private fun sample(
        type: MemoryType = MemoryType.PREFERENCE,
        summary: String = "希望被叫阿年",
        status: MemoryStatus = MemoryStatus.ACTIVE,
        createdAt: String = "2026-09-08T00:00:00Z",
    ): MemoryPublic =
        MemoryPublic(
            id = UUID.fromString("50000000-0000-4000-8000-000000000101"),
            type = type,
            summary = summary,
            tags = emptyList(),
            salience = 10,
            confidence = 0.9,
            status = status,
            version = 1,
            createdAt = createdAt,
        )

    private fun loadBootstrap(path: String) =
        BootstrapMapper.toDomain(json.decodeFromString(bootstrapSerializer, readResource(path)))

    private fun readResource(path: String): String {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return stream.bufferedReader().use { it.readText() }
    }
}
