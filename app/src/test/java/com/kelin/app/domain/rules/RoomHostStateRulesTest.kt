package com.kelin.app.domain.rules

import com.kelin.app.core.error.RoomErrorCopy
import com.kelin.app.core.session.BootstrapOpenResult
import com.kelin.app.core.session.BootstrapSession
import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asReader
import com.kelin.app.data.bootstrap.BootstrapCoordinator
import com.kelin.app.data.bootstrap.BootstrapService
import com.kelin.app.data.local.InMemoryBootstrapLocalStore
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.domain.model.BootstrapSnapshot
import com.kelin.app.domain.model.RoomHostUiState
import com.kelin.app.feature.room.RoomFeatureModel
import com.kelin.app.feature.room.RoomHostStateTags
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class RoomHostStateRulesTest {
    private val json = KelinJson.api
    private val envelopeSerializer =
        ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())
    private val accountA: UUID = UUID.fromString("00000000-0000-4000-8000-0000000000aa")

    @Test
    fun loadingEmptyErrorOfflineReadyCopyAndTagsAreLocked() {
        assertEquals("连不上，房间还在", RoomErrorCopy.offline.message)
        assertEquals("再试一次", RoomErrorCopy.offline.recoveryActionTitle)
        assertEquals("还没有精灵", RoomErrorCopy.emptyNoSpirit.title)
        assertEquals("开始孵化", RoomErrorCopy.emptyNoSpirit.recoveryActionTitle)
        assertEquals("room_state_loading", RoomHostStateTags.LOADING)
        assertEquals("room_state_empty", RoomHostStateTags.EMPTY)
        assertEquals("room_state_ready", RoomHostStateTags.READY)
        assertEquals("room_state_offline", RoomHostStateTags.OFFLINE)
        assertEquals("room_state_error", RoomHostStateTags.ERROR)
    }

    @Test
    fun firstLoadWithoutSpiritIsLoadingThenEmpty() {
        val store = SessionStore()
        val room = RoomFeatureModel(store.asReader())
        room.applyLoadState(isLoading = true)
        assertTrue(room.uiState is RoomHostUiState.Loading)

        room.applyLoadState(isLoading = false)
        val empty = room.uiState as RoomHostUiState.Empty
        assertEquals(RoomErrorCopy.emptyNoSpirit, empty.copy)
    }

    @Test
    fun readyKeepsCachedSceneWhileRefreshing() {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val room = RoomFeatureModel(store.asReader())
        room.applyLoadState(isLoading = true)
        val ready = room.uiState as RoomHostUiState.Ready
        assertTrue(ready.isRefreshing)
        assertEquals(store.snapshotVersion, ready.fourPiece?.snapshotVersion)
        assertFalse(ready.scene.isOffline)
    }

    @Test
    fun offlineShowsBannerAndKeepsFourPiece() = runTest {
        val store = SessionStore()
        val local = InMemoryBootstrapLocalStore()
        val cached = loadBootstrap("fixtures/bootstrap/full_user.json")
        local.upsert(accountA, cached)
        val bootstrap = BootstrapSession(
            sessionStore = store,
            localStore = local,
            coordinator = BootstrapCoordinator(),
            service = BootstrapService { error("network down") },
        )
        val result = bootstrap.open(accountA)
        assertTrue(result is BootstrapOpenResult.CachedFallback)

        val room = RoomFeatureModel(store.asReader())
        room.applyConnectivity(
            isOffline = bootstrap.isOffline,
            isShowingCachedSnapshot = true,
        )
        val offline = room.uiState as RoomHostUiState.Offline
        assertEquals(RoomErrorCopy.offline, offline.copy)
        assertEquals("连不上，房间还在", offline.copy.message)
        assertEquals(cached.snapshotVersion, offline.fourPiece?.snapshotVersion)
        assertTrue(offline.scene.isOffline)
    }

    @Test
    fun recoverableErrorRetainsSceneWhenSpiritExists() {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val room = RoomFeatureModel(store.asReader())
        room.applyLoadState(isLoading = false, hasError = true)
        val error = room.uiState as RoomHostUiState.Error
        assertEquals(RoomErrorCopy.bootstrapFailed, error.copy)
        assertEquals("再试一次", error.copy.recoveryActionTitle)
        assertTrue(error.retainedScene != null)
        assertTrue(error.retainedFourPiece != null)
    }

    @Test
    fun bootstrapErrorWithoutCacheIsFullError() {
        val store = SessionStore()
        val room = RoomFeatureModel(store.asReader())
        room.applyLoadState(isLoading = false, hasError = true)
        val error = room.uiState as RoomHostUiState.Error
        assertEquals(RoomErrorCopy.bootstrapFailed, error.copy)
        assertEquals(null, error.retainedScene)
    }

    @Test
    fun noSpiritFixtureResolvesToEmptyNotReady() {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/no_spirit.json"))
        val room = RoomFeatureModel(store.asReader())
        assertTrue(room.uiState is RoomHostUiState.Empty)
    }

    private fun loadBootstrap(path: String): BootstrapSnapshot {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        val raw = stream.bufferedReader().use { it.readText() }
        return BootstrapMapper.toDomain(json.decodeFromString(envelopeSerializer, raw))
    }
}
