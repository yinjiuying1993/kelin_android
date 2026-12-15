package com.kelin.app.feature.memory

import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asPatchApplier
import com.kelin.app.core.session.asReader
import com.kelin.app.data.memory.FakeMemoryService
import com.kelin.app.data.memory.MemoryClientIdStore
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.domain.model.MemoryConfirm
import com.kelin.app.domain.model.MemoryDaySection
import com.kelin.app.domain.model.MemoryFilter
import com.kelin.app.domain.model.MemoryListUiState
import com.kelin.app.domain.model.MemoryMutationError
import com.kelin.app.domain.model.MemoryPublic
import com.kelin.app.domain.model.MemoryStatus
import com.kelin.app.domain.model.MemorySymbol
import com.kelin.app.domain.model.MemoryType
import com.kelin.app.domain.model.MemoryTypeTint
import com.kelin.app.domain.rules.MemoryPresentationRules
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

class MemoryPresentationAndClearStateTest {
    private val account = UUID.fromString("10000000-0000-4000-8000-000000000009")

    @Test
    fun uiFiltersAndCategoryMatchingFollowIosRules() {
        assertEquals(
            listOf(
                MemoryFilter.ALL,
                MemoryFilter.PREFERENCE,
                MemoryFilter.KNOWLEDGE,
                MemoryFilter.RELATIONSHIP,
            ),
            MemoryPresentationRules.uiFilters,
        )
        assertEquals(
            listOf("全部", "偏好", "知识", "关系"),
            MemoryPresentationRules.uiFilters.map(MemoryPresentationRules::filterTitle),
        )

        val pref = sample(id = uuid(1), type = MemoryType.PREFERENCE)
        val know = sample(id = uuid(2), type = MemoryType.KNOWLEDGE)
        val rel = sample(id = uuid(3), type = MemoryType.RELATIONSHIP)
        val emo = sample(id = uuid(4), type = MemoryType.EMOTION)
        val sealedPref = sample(id = uuid(5), type = MemoryType.PREFERENCE, status = MemoryStatus.SEALED)
        val deletedRel = sample(id = uuid(6), type = MemoryType.RELATIONSHIP, status = MemoryStatus.DELETED)

        assertTrue(MemoryPresentationRules.matches(pref, MemoryFilter.ALL))
        assertTrue(MemoryPresentationRules.matches(pref, MemoryFilter.PREFERENCE))
        assertFalse(MemoryPresentationRules.matches(pref, MemoryFilter.RELATIONSHIP))

        assertTrue(MemoryPresentationRules.matches(know, MemoryFilter.KNOWLEDGE))
        assertTrue(MemoryPresentationRules.matches(rel, MemoryFilter.RELATIONSHIP))

        // iOS listTypes excludes emotion under ALL and non-emotion UI filters.
        assertFalse(MemoryPresentationRules.matches(emo, MemoryFilter.ALL))
        assertFalse(MemoryPresentationRules.matches(emo, MemoryFilter.RELATIONSHIP))
        // Sealed and deleted rows are never listable.
        assertFalse(MemoryPresentationRules.matches(sealedPref, MemoryFilter.ALL))
        assertFalse(MemoryPresentationRules.matches(deletedRel, MemoryFilter.ALL))
    }

    @Test
    fun timelineGroupsTodayYesterdayThisWeekAndEarlierInOrder() {
        // 2026-09-10 is Thursday; Sunday-start week begins 2026-09-06.
        val now = Instant.parse("2026-09-10T15:00:00Z")
        val todayLate = sample(
            id = uuid(10),
            type = MemoryType.PREFERENCE,
            summary = "不要叫宝宝，要叫阿年",
            createdAt = "2026-09-10T14:30:00Z",
        )
        val todayEarly = sample(
            id = uuid(11),
            type = MemoryType.KNOWLEDGE,
            summary = "晨间喝温水",
            createdAt = "2026-09-10T08:00:00Z",
        )
        val yesterday = sample(
            id = uuid(12),
            type = MemoryType.RELATIONSHIP,
            summary = "最好的朋友叫阿青",
            createdAt = "2026-09-09T19:00:00Z",
        )
        val thisWeek = sample(
            id = uuid(13),
            type = MemoryType.KNOWLEDGE,
            summary = "STAR 法则",
            createdAt = "2026-09-08T10:00:00Z",
        )
        val earlier = sample(
            id = uuid(14),
            type = MemoryType.RELATIONSHIP,
            summary = "去年一起去看过海",
            createdAt = "2026-08-01T12:00:00Z",
        )
        val unparseable = sample(
            id = uuid(15),
            type = MemoryType.PREFERENCE,
            summary = "旧格式时间戳",
            createdAt = "not-an-iso-timestamp",
        )

        val groups = MemoryPresentationRules.groups(
            memories = listOf(earlier, thisWeek, todayEarly, yesterday, unparseable, todayLate),
            filter = MemoryFilter.ALL,
            now = now,
            zoneId = ZoneOffset.UTC,
            firstDayOfWeek = DayOfWeek.SUNDAY,
        )

        assertEquals(
            listOf(
                MemoryDaySection.TODAY,
                MemoryDaySection.YESTERDAY,
                MemoryDaySection.THIS_WEEK,
                MemoryDaySection.EARLIER,
            ),
            groups.map { it.section },
        )
        assertEquals(listOf("今天", "昨天", "本周", "更早"), groups.map { it.section.title })

        // Descending order within the same day section.
        assertEquals(listOf(todayLate.id, todayEarly.id), groups[0].items.map { it.id })
        assertEquals(MemorySymbol.DIAMOND, groups[0].items[0].symbol)
        assertEquals(MemoryTypeTint.COLD, groups[0].items[0].tint)
        assertEquals("偏好", groups[0].items[0].typeTitle)
        assertEquals("称呼", groups[0].items[0].impactTitle)

        assertEquals(listOf(yesterday.id), groups[1].items.map { it.id })
        assertEquals(MemorySymbol.PEOPLE, groups[1].items[0].symbol)
        assertEquals(MemoryTypeTint.WARM, groups[1].items[0].tint)

        assertEquals(listOf(thisWeek.id), groups[2].items.map { it.id })
        assertEquals(MemorySymbol.SPARKLES, groups[2].items[0].symbol)
        assertEquals(MemoryTypeTint.SUCCESS, groups[2].items[0].tint)

        assertEquals(listOf(earlier.id, unparseable.id), groups[3].items.map { it.id })

        // Filtering by category keeps only matching sections.
        val knowledgeGroups = MemoryPresentationRules.groups(
            memories = listOf(earlier, thisWeek, todayEarly, yesterday, todayLate),
            filter = MemoryFilter.KNOWLEDGE,
            now = now,
            zoneId = ZoneOffset.UTC,
            firstDayOfWeek = DayOfWeek.SUNDAY,
        )
        assertEquals(
            listOf(MemoryDaySection.TODAY, MemoryDaySection.THIS_WEEK),
            knowledgeGroups.map { it.section },
        )
    }

    @Test
    fun clearAllStateTransitionsAcrossOnlineOfflineAndCleared() = runTest {
        val now = Instant.parse("2026-09-10T15:00:00Z")
        val rowA = sample(id = uuid(21), type = MemoryType.PREFERENCE, createdAt = "2026-09-10T12:00:00Z")
        val rowB = sample(id = uuid(22), type = MemoryType.KNOWLEDGE, createdAt = "2026-09-09T12:00:00Z")
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val service = FakeMemoryService(initialItems = listOf(rowA, rowB))
        service.nextSnapshotVersion = 2
        val model = MemoryFeatureModel(
            session = store.asReader(),
            memoryService = service,
            patchApplier = store.asPatchApplier(),
            clientIds = MemoryClientIdStore(),
            accountUserId = account,
        )

        model.reload()
        assertTrue(model.canClearAll)
        assertEquals(2, model.groups(now = now, zoneId = ZoneOffset.UTC).size)

        // Offline blocks clear-all and surfaces OfflineClearBlocked.
        model.isOffline = true
        assertFalse(model.canClearAll)
        model.confirm = MemoryConfirm.CLEAR_ALL
        model.submitClearAll()
        assertEquals(MemoryMutationError.OfflineClearBlocked, model.mutationError)
        assertEquals(2, model.items.size)

        // Online clear-all empties items, groups, confirm, and flips to Empty state.
        model.isOffline = false
        assertTrue(model.canClearAll)
        model.confirm = MemoryConfirm.CLEAR_ALL
        model.submitClearAll()

        assertNull(model.mutationError)
        assertNull(model.confirm)
        assertTrue(model.items.isEmpty())
        assertTrue(model.groups(now = now, zoneId = ZoneOffset.UTC).isEmpty())
        assertFalse(model.hasMore)
        assertFalse(model.canClearAll)
        assertTrue(model.isEmpty)
        assertTrue(model.uiState is MemoryListUiState.Empty)
    }

    private fun sample(
        id: UUID,
        type: MemoryType = MemoryType.PREFERENCE,
        summary: String = "希望被叫阿年",
        status: MemoryStatus = MemoryStatus.ACTIVE,
        createdAt: String = "2026-09-10T12:00:00Z",
    ): MemoryPublic =
        MemoryPublic(
            id = id,
            type = type,
            summary = summary,
            tags = emptyList(),
            salience = 50,
            confidence = 0.9,
            status = status,
            version = 1,
            createdAt = createdAt,
        )

    private fun uuid(suffix: Int): UUID =
        UUID.fromString("50000000-0000-4000-8000-%012d".format(suffix))

    private fun loadBootstrap(path: String) =
        BootstrapMapper.toDomain(
            KelinJson.api.decodeFromString(
                ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer()),
                requireNotNull(javaClass.classLoader?.getResourceAsStream(path)) { "missing $path" }
                    .bufferedReader()
                    .use { it.readText() },
            ),
        )
}
