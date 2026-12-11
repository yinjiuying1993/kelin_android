package com.kelin.app.feature.memory

import com.kelin.app.core.error.MemoryErrorCopy
import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asReader
import com.kelin.app.data.memory.FakeMemoryService
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.domain.model.MemoryFilter
import com.kelin.app.domain.model.MemoryListUiState
import com.kelin.app.domain.model.MemoryMutationError
import com.kelin.app.domain.model.MemoryPage
import com.kelin.app.domain.model.MemoryPublic
import com.kelin.app.domain.model.MemoryStatus
import com.kelin.app.domain.model.MemoryType
import com.kelin.app.domain.rules.MemoryHostStateRules
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class MemoryEmptyErrorCopyTest {
    private val json = KelinJson.api
    private val bootstrapSerializer =
        ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())

    @Test
    fun emptyAndFilterCopyMatchAcceptance() {
        val empty = MemoryErrorCopy.empty("雾生")
        assertEquals("还没有刻痕", empty.title)
        assertTrue(empty.message.contains("雾生"))
        assertEquals("去说一句话", empty.recoveryActionTitle)

        assertEquals("这个筛选里还没有刻痕", MemoryErrorCopy.noFilterMatches.message)
        assertEquals("连不上，房间还在", MemoryErrorCopy.offline.message)
        assertEquals("再试一次", MemoryErrorCopy.offline.recoveryActionTitle)

        assertEquals("内容不太对", MemoryErrorCopy.mutation(MemoryMutationError.InvalidInput).title)
        assertEquals("内容已经变化", MemoryErrorCopy.mutation(MemoryMutationError.Conflict).title)
        assertEquals("记录位置失效", MemoryErrorCopy.load(MemoryMutationError.InvalidCursor).title)
        assertEquals("清空需要联网。", MemoryErrorCopy.mutation(MemoryMutationError.OfflineClearBlocked).message)
    }

    @Test
    fun hostStateRulesCoverEmptyFilterReadyOfflineAndError() {
        assertTrue(
            MemoryHostStateRules.resolve(
                filter = MemoryFilter.ALL,
                items = emptyList(),
                isLoading = true,
                isOffline = false,
                loadError = null,
                mutationError = null,
                spiritName = "雾生",
                hasLoadedOnce = false,
            ) is MemoryListUiState.Loading,
        )

        val empty = MemoryHostStateRules.resolve(
            filter = MemoryFilter.ALL,
            items = emptyList(),
            isLoading = false,
            isOffline = false,
            loadError = null,
            mutationError = null,
            spiritName = "雾生",
            hasLoadedOnce = true,
        ) as MemoryListUiState.Empty
        assertEquals("还没有刻痕", empty.copy.title)

        val filterEmpty = MemoryHostStateRules.resolve(
            filter = MemoryFilter.PREFERENCE,
            items = emptyList(),
            isLoading = false,
            isOffline = false,
            loadError = null,
            mutationError = null,
            spiritName = "雾生",
            hasLoadedOnce = true,
        ) as MemoryListUiState.FilterEmpty
        assertEquals("这个筛选里还没有刻痕", filterEmpty.copy.message)

        val ready = MemoryHostStateRules.resolve(
            filter = MemoryFilter.ALL,
            items = listOf(sample()),
            isLoading = false,
            isOffline = true,
            loadError = null,
            mutationError = MemoryMutationError.InvalidInput,
            spiritName = "雾生",
            hasLoadedOnce = true,
        ) as MemoryListUiState.Ready
        assertEquals("连不上，房间还在", ready.offlineCopy?.message)
        assertEquals("内容不太对", ready.mutationErrorCopy?.title)

        val error = MemoryHostStateRules.resolve(
            filter = MemoryFilter.ALL,
            items = emptyList(),
            isLoading = false,
            isOffline = false,
            loadError = MemoryMutationError.Unknown,
            mutationError = null,
            spiritName = "雾生",
            hasLoadedOnce = true,
        ) as MemoryListUiState.Error
        assertEquals("出了点问题", error.copy.title)
    }

    @Test
    fun featureExposesEmptyFilterAndOfflineUiState() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val emptyPage = MemoryPage(
            items = emptyList(),
            tombstones = emptyList(),
            nextCursor = null,
            hasMore = false,
            snapshotAt = "2026-09-08T00:00:00Z",
        )
        val service = FakeMemoryService(
            pages = mapOf(
                FakeMemoryService.Key(MemoryFilter.ALL, null) to emptyPage,
                FakeMemoryService.Key(MemoryFilter.PREFERENCE, null) to emptyPage,
            ),
        )
        val feature = MemoryFeatureModel(store.asReader(), service)
        feature.reload()

        assertTrue(feature.isEmpty)
        assertTrue(feature.uiState is MemoryListUiState.Empty)
        val emptyCopy = (feature.uiState as MemoryListUiState.Empty).copy
        assertEquals("还没有刻痕", emptyCopy.title)
        assertTrue(emptyCopy.message.contains("未名") || emptyCopy.message.contains("它"))
        assertEquals("去说一句话", emptyCopy.recoveryActionTitle)

        feature.setFilter(MemoryFilter.PREFERENCE)
        assertTrue(feature.hasNoFilterMatches)
        assertTrue(feature.uiState is MemoryListUiState.FilterEmpty)

        feature.isOffline = true
        val withRows = FakeMemoryService(initialItems = listOf(sample()))
        val online = MemoryFeatureModel(store.asReader(), withRows)
        online.reload()
        online.isOffline = true
        val ready = online.uiState as MemoryListUiState.Ready
        assertEquals("连不上，房间还在", ready.offlineCopy?.message)
        assertFalse(online.isEmpty)
    }

    @Test
    fun loadFailureSurfacesErrorCopyWithoutInventingRows() = runTest {
        val service = FakeMemoryService(
            listHandler = { _, _, _ -> throw MemoryMutationError.InvalidCursor },
        )
        val feature = MemoryFeatureModel(SessionStore().asReader(), service)
        feature.reload()
        assertTrue(feature.items.isEmpty())
        val error = feature.uiState as MemoryListUiState.Error
        assertEquals("记录位置失效", error.copy.title)
        assertEquals("重新加载", error.copy.recoveryActionTitle)
        assertEquals(MemoryMutationError.InvalidCursor, feature.loadError)
        assertNull(feature.mutationError)
    }

    private fun sample(): MemoryPublic =
        MemoryPublic(
            id = UUID.fromString("50000000-0000-4000-8000-000000000101"),
            type = MemoryType.PREFERENCE,
            summary = "希望被叫阿年",
            tags = emptyList(),
            salience = 10,
            confidence = 0.9,
            status = MemoryStatus.ACTIVE,
            version = 1,
            createdAt = "2026-09-08T00:00:00Z",
        )

    private fun loadBootstrap(path: String) =
        BootstrapMapper.toDomain(json.decodeFromString(bootstrapSerializer, readResource(path)))

    private fun readResource(path: String): String {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return stream.bufferedReader().use { it.readText() }
    }
}
