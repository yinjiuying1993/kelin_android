package com.kelin.app.domain.rules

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
import com.kelin.app.domain.model.RoomDockAction
import com.kelin.app.domain.model.SpiritStatus
import com.kelin.app.feature.room.RoomFeatureModel
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class OfflinePresentationRulesTest {
    private val json = KelinJson.api
    private val envelopeSerializer =
        ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())
    private val accountA: UUID = UUID.fromString("00000000-0000-4000-8000-0000000000aa")

    @Test
    fun offlineBannerIsOverlayNotFifthPresence() {
        assertEquals("连不上，房间还在", OfflinePresentationRules.roomBanner)
        assertEquals("再试一次", OfflinePresentationRules.retryHint)
        assertEquals("连不上，房间还在", OfflinePresentationRules.bannerText(isOffline = true))
        assertNull(OfflinePresentationRules.bannerText(isOffline = false))

        assertFalse(SpiritStatus.entries.any { it.name.equals("OFFLINE", ignoreCase = true) })
        assertEquals(4, SpiritStatus.entries.size)

        for (status in SpiritStatus.entries) {
            assertTrue(
                OfflinePresentationRules.primaryStatusUnchanged(
                    beforeOffline = status,
                    whileOffline = status,
                ),
            )
            assertEquals(
                RoomDockAction.HISTORY,
                OfflinePresentationRules.dockActionWhileOffline(status),
            )
        }
    }

    @Test
    fun keepsCachedSnapshotOnlyWhenOfflineAndPresent() {
        assertTrue(
            OfflinePresentationRules.keepsCachedSnapshot(
                isOffline = true,
                hasCachedSnapshot = true,
            ),
        )
        assertFalse(
            OfflinePresentationRules.keepsCachedSnapshot(
                isOffline = true,
                hasCachedSnapshot = false,
            ),
        )
        assertFalse(
            OfflinePresentationRules.keepsCachedSnapshot(
                isOffline = false,
                hasCachedSnapshot = true,
            ),
        )
    }

    @Test
    fun roomFeatureShowsBannerAndCachedFieldsWhenOffline() = runTest {
        val store = SessionStore()
        val local = InMemoryBootstrapLocalStore()
        val cached = fixture("fixtures/bootstrap/full_user.json")
        local.upsert(accountA, cached)

        val bootstrap = BootstrapSession(
            sessionStore = store,
            localStore = local,
            coordinator = BootstrapCoordinator(),
            service = BootstrapService { error("network down") },
        )
        val result = bootstrap.open(accountA)
        assertTrue(result is BootstrapOpenResult.CachedFallback)
        assertTrue(bootstrap.isOffline)

        val room = RoomFeatureModel(store.asReader())
        val statusBefore = room.primaryStatus
        val textBefore = room.textStatus
        val stageBefore = room.stageImageKey
        val versionBefore = room.snapshotVersion

        room.applyConnectivity(
            isOffline = bootstrap.isOffline,
            isShowingCachedSnapshot = true,
        )

        assertEquals("连不上，房间还在", room.offlineBannerText)
        assertTrue(room.keepsCachedSnapshotVisible)
        assertTrue(room.isShowingCachedSnapshot)
        assertEquals(RoomDockAction.HISTORY, room.primaryDockAction)
        assertEquals("查看历史", room.primaryDockTitle)

        // Cached room facts stay; offline does not invent a new destination.
        assertEquals(statusBefore, room.primaryStatus)
        assertEquals(textBefore, room.textStatus)
        assertEquals(stageBefore, room.stageImageKey)
        assertEquals(versionBefore, room.snapshotVersion)
        assertNotNull(room.room)
        assertFalse(room.opensRecallGuide)

        room.applyConnectivity(isOffline = false, isShowingCachedSnapshot = false)
        assertNull(room.offlineBannerText)
        assertFalse(room.keepsCachedSnapshotVisible)
        assertEquals(statusBefore, room.primaryStatus)
    }

    private fun fixture(path: String): BootstrapSnapshot {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        val raw = stream.bufferedReader().use { it.readText() }
        return BootstrapMapper.toDomain(json.decodeFromString(envelopeSerializer, raw))
    }
}
