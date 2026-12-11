package com.kelin.app.data.memory

import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asReader
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.MemoryPageDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.MemoryFeedSettingsMapper
import com.kelin.app.domain.model.MemoryFilter
import com.kelin.app.domain.model.MemoryPage
import com.kelin.app.feature.memory.MemoryFeatureModel
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryListServiceTest {
    private val json = KelinJson.api
    private val pageSerializer = ApiEnvelopeDto.serializer(MemoryPageDto.serializer())

    @Test
    fun queryBuilderUsesV1FiltersAndCursorPagination() {
        assertEquals(
            "/memories?filter=all&limit=30",
            MemoryListQuery.buildPath(MemoryFilter.ALL),
        )
        assertEquals(
            "/memories?filter=preference&limit=20",
            MemoryListQuery.buildPath(MemoryFilter.PREFERENCE, limit = 20),
        )
        assertEquals(
            "/memories?filter=emotion&limit=30&cursor=kelin.mem.v1.a",
            MemoryListQuery.buildPath(
                filter = MemoryFilter.EMOTION,
                cursor = "kelin.mem.v1.a",
            ),
        )
        assertEquals(50, MemoryListQuery.clampLimit(999))
        assertEquals(1, MemoryListQuery.clampLimit(0))

        for (legacy in MemoryListQuery.forbiddenLegacyFilters) {
            try {
                MemoryListQuery.assertNoLegacyFilterTokens(legacy)
                throw AssertionError("expected reject $legacy")
            } catch (error: IllegalArgumentException) {
                assertTrue(error.message!!.contains("legacy"))
            }
        }
        assertFalse(
            MemoryFilter.entries.any {
                it.name.equals("SPEECH", true) || it.name.equals("SIGHT", true)
            },
        )
        assertEquals(
            setOf(
                MemoryFilter.ALL,
                MemoryFilter.PREFERENCE,
                MemoryFilter.KNOWLEDGE,
                MemoryFilter.EMOTION,
                MemoryFilter.RELATIONSHIP,
            ),
            MemoryListQuery.allowedFilters,
        )
    }

    @Test
    fun fixturesDecodeToPagedMemoryPages() {
        val first = loadPage("fixtures/memories/page_first.json")
        assertTrue(first.hasMore)
        assertEquals("kelin.mem.v1.a", first.nextCursor)
        assertEquals(2, first.items.size)
        assertEquals(0, first.tombstones.size)

        val middle = loadPage("fixtures/memories/page_middle.json")
        assertTrue(middle.hasMore)
        assertTrue(!middle.nextCursor.isNullOrBlank())
        assertTrue(middle.nextCursor != first.nextCursor)

        val last = loadPage("fixtures/memories/page_last.json")
        assertFalse(last.hasMore)
        assertNull(last.nextCursor)
        assertTrue(last.items.isNotEmpty())

        val empty = loadPage("fixtures/memories/page_empty.json")
        assertFalse(empty.hasMore)
        assertNull(empty.nextCursor)
        assertTrue(empty.items.isEmpty())
    }

    @Test
    fun serviceAndFeaturePaginateWithoutLocalFilterSearch() = runTest {
        val first = loadPage("fixtures/memories/page_first.json")
        val middle = loadPage("fixtures/memories/page_middle.json")
        val last = loadPage("fixtures/memories/page_last.json")
        val service = FakeMemoryService(
            pages = mapOf(
                FakeMemoryService.Key(MemoryFilter.ALL, null) to first,
                FakeMemoryService.Key(MemoryFilter.ALL, "kelin.mem.v1.a") to middle,
                FakeMemoryService.Key(MemoryFilter.ALL, middle.nextCursor) to last,
            ),
        )

        val feature = MemoryFeatureModel(SessionStore().asReader(), service)
        feature.reload()
        assertEquals(first.items.map { it.id }, feature.items.map { it.id })
        assertTrue(feature.hasMore)
        assertEquals("/memories?filter=all&limit=30", feature.lastListPath)
        assertEquals(1, service.callCount)

        feature.loadMore()
        assertEquals(first.items.size + middle.items.size, feature.items.size)
        assertTrue(feature.hasMore)
        assertEquals(2, service.callCount)

        feature.loadMore()
        assertFalse(feature.hasMore)
        assertNull(feature.nextCursor)
        assertEquals(3, service.callCount)
        // Stable IDs: no local inventing / re-ranking by speech|sight.
        assertEquals(feature.items.map { it.id }.toSet().size, feature.items.size)
    }

    @Test
    fun changingFilterResetsCursorAndReloadsFirstPage() = runTest {
        val allFirst = loadPage("fixtures/memories/page_first.json")
        val emptyPref = loadPage("fixtures/memories/page_empty.json")
        val service = FakeMemoryService(
            pages = mapOf(
                FakeMemoryService.Key(MemoryFilter.ALL, null) to allFirst,
                FakeMemoryService.Key(MemoryFilter.PREFERENCE, null) to emptyPref,
            ),
        )
        val feature = MemoryFeatureModel(SessionStore().asReader(), service)
        feature.reload()
        assertEquals(2, feature.items.size)

        feature.setFilter(MemoryFilter.PREFERENCE)
        assertEquals(MemoryFilter.PREFERENCE, feature.filter)
        assertTrue(feature.items.isEmpty())
        assertFalse(feature.hasMore)
        assertNull(feature.nextCursor)
        assertEquals("/memories?filter=preference&limit=30", feature.lastListPath)
    }

    private fun loadPage(path: String): MemoryPage {
        val envelope = json.decodeFromString(pageSerializer, readResource(path))
        require(envelope.ok) { "fixture ok" }
        return MemoryFeedSettingsMapper.toDomain(requireNotNull(envelope.data))
    }

    private fun readResource(path: String): String {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return stream.bufferedReader().use { it.readText() }
    }
}
