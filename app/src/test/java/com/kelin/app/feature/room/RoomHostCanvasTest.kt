package com.kelin.app.feature.room

import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asReader
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.domain.model.RoomCanvasLayer
import com.kelin.app.domain.model.RoomDockAction
import com.kelin.app.domain.model.SpiritStatus
import com.kelin.app.domain.rules.RoomSceneRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomHostCanvasTest {
    private val json = KelinJson.api
    private val bootstrapSerializer =
        ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())

    @Test
    fun canvasLayersAreBackgroundSpiritDockOverlay() {
        assertEquals(
            listOf(
                RoomCanvasLayer.BACKGROUND,
                RoomCanvasLayer.SPIRIT,
                RoomCanvasLayer.DOCK,
                RoomCanvasLayer.OVERLAY,
            ),
            RoomCanvasLayer.ordered,
        )
        assertEquals(
            listOf(
                RoomCanvasTags.BACKGROUND,
                RoomCanvasTags.SPIRIT,
                RoomCanvasTags.DOCK,
                RoomCanvasTags.OVERLAY,
            ),
            RoomCanvasTags.layerTagsInOrder,
        )
        assertFalse(RoomCanvasLayer.entries.any { it.name.contains("WEATHER", ignoreCase = true) })
        assertFalse(RoomCanvasLayer.entries.any { it.name.contains("MOTION", ignoreCase = true) })
        assertFalse(RoomCanvasLayer.entries.any { it.name.contains("LIGHT", ignoreCase = true) })
        RoomSceneRules.assertNoLegacyEnvironmentLayers(RoomCanvasLayer.entries.map { it.name })
        RoomSceneRules.assertNoLegacyEnvironmentLayers(RoomCanvasTags.layerTagsInOrder)
    }

    @Test
    fun forbiddenLegacyLayerNamesAreLocked() {
        assertTrue("weather" in RoomCanvasLayer.forbiddenLegacyLayers)
        assertTrue("motion" in RoomCanvasLayer.forbiddenLegacyLayers)
        assertTrue("light" in RoomCanvasLayer.forbiddenLegacyLayers)
        assertTrue("layers" in RoomCanvasLayer.forbiddenLegacyLayers)
        assertTrue("pending_sight" in RoomCanvasLayer.forbiddenLegacyLayers)

        try {
            RoomSceneRules.assertNoLegacyEnvironmentLayers(listOf("room_weather_layer"))
            throw AssertionError("expected legacy layer rejection")
        } catch (error: IllegalArgumentException) {
            assertTrue(error.message!!.contains("legacy layer"))
        }
    }

    @Test
    fun roomFeatureBuildsSceneForHostWithoutSettlingPresence() {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val room = RoomFeatureModel(store.asReader())
        val scene = requireNotNull(room.scene)

        assertEquals(SpiritStatus.HOME, scene.primaryState)
        assertEquals(RoomDockAction.CHAT, scene.primaryDockAction)
        assertTrue(scene.spiritVisible)
        assertNotNull(scene.stageImageName)
        assertFalse(scene.isOffline)
        assertEquals(null, scene.offlineBannerText)

        room.applyConnectivity(isOffline = true, isShowingCachedSnapshot = true)
        val offlineScene = requireNotNull(room.scene)
        assertEquals(SpiritStatus.HOME, offlineScene.primaryState)
        assertTrue(offlineScene.isOffline)
        assertEquals("连不上，房间还在", offlineScene.offlineBannerText)
        assertEquals(RoomDockAction.HISTORY, offlineScene.primaryDockAction)
    }

    @Test
    fun hostAndCanvasTagContractsExist() {
        assertEquals("room_host", RoomCanvasTags.HOST)
        assertEquals("room_canvas", RoomCanvasTags.CANVAS)
        assertEquals(4, RoomCanvasTags.layerTagsInOrder.size)
    }

    private fun loadBootstrap(path: String) =
        BootstrapMapper.toDomain(json.decodeFromString(bootstrapSerializer, readResource(path)))

    private fun readResource(path: String): String {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return stream.bufferedReader().use { it.readText() }
    }
}
