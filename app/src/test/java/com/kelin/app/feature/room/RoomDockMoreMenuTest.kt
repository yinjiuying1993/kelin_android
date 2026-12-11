package com.kelin.app.feature.room

import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asReader
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.domain.model.MemoryPublic
import com.kelin.app.domain.model.MemoryStatus
import com.kelin.app.domain.model.MemoryType
import com.kelin.app.domain.model.RoomDockAction
import com.kelin.app.domain.model.RoomMoreMenuDestination
import com.kelin.app.domain.model.RoomMoreMenuModel
import com.kelin.app.domain.model.RoomUserIntent
import com.kelin.app.domain.model.SpiritStage
import com.kelin.app.domain.rules.ClientSettlementBan
import com.kelin.app.domain.rules.RoomDockIntentRules
import com.kelin.app.domain.rules.RoomMoreMenuRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class RoomDockMoreMenuTest {
    private val json = KelinJson.api
    private val bootstrapSerializer =
        ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())

    @Test
    fun dockPrimaryMapsToIntentsOnly() {
        assertEquals(RoomUserIntent.OpenChat, RoomDockIntentRules.intentForPrimary(RoomDockAction.CHAT))
        assertEquals(RoomUserIntent.OpenRecallGuide, RoomDockIntentRules.intentForPrimary(RoomDockAction.RECALL))
        assertEquals(RoomUserIntent.OpenSocial, RoomDockIntentRules.intentForPrimary(RoomDockAction.SOCIAL))
        assertEquals(RoomUserIntent.OpenHistory, RoomDockIntentRules.intentForPrimary(RoomDockAction.HISTORY))
        assertEquals(
            listOf(
                RoomUserIntent.OpenCraft,
                RoomUserIntent.OpenAsk,
                RoomUserIntent.OpenWizard,
            ),
            RoomDockIntentRules.tabIntents(),
        )
    }

    @Test
    fun moreMenuHasFourDestinationsAndEmptyCopy() {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val spirit = requireNotNull(store.snapshot?.spirit)
        val model = RoomMoreMenuRules.make(spirit = spirit, latestMemories = emptyList())

        assertEquals(
            listOf(
                RoomMoreMenuDestination.MEMORY,
                RoomMoreMenuDestination.MESSAGES,
                RoomMoreMenuDestination.SOCIAL,
                RoomMoreMenuDestination.SETTINGS,
            ),
            RoomMoreMenuRules.destinations(model),
        )
        assertEquals(listOf("记忆", "消息", "足迹", "设置"), model.rows.map { it.title })
        assertEquals("还没有刻痕", model.rows[0].subtitle)
        assertFalse(model.rows[0].showsIndicator)
        assertEquals(292, RoomMoreMenuModel.DRAWER_WIDTH_DP)
        assertEquals(RoomUserIntent.OpenMemory, RoomMoreMenuRules.intentFor(RoomMoreMenuDestination.MEMORY))
        assertEquals(RoomUserIntent.OpenSettings, RoomMoreMenuRules.intentFor(RoomMoreMenuDestination.SETTINGS))
    }

    @Test
    fun moreMenuUsesSnapshotFactsWithoutInventingProgress() {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/full_user.json"))
        val spirit = requireNotNull(store.snapshot?.spirit)
        val memories = listOf(
            MemoryPublic(
                id = UUID.fromString("50000000-0000-4000-8000-000000000001"),
                type = MemoryType.PREFERENCE,
                summary = "希望被叫阿年",
                tags = emptyList(),
                salience = 1,
                confidence = 1.0,
                status = MemoryStatus.ACTIVE,
                version = 1,
                createdAt = "2026-09-08T00:00:00Z",
            ),
            MemoryPublic(
                id = UUID.fromString("50000000-0000-4000-8000-000000000002"),
                type = MemoryType.EMOTION,
                summary = "雨夜路灯",
                tags = emptyList(),
                salience = 1,
                confidence = 1.0,
                status = MemoryStatus.SEALED,
                version = 1,
                createdAt = "2026-09-08T01:00:00Z",
            ),
        )
        val model = RoomMoreMenuRules.make(
            spirit = spirit,
            latestMemories = memories,
            nowEpochMillis = InstantParse.millis("2026-09-11T00:00:00Z"),
        )
        assertEquals("雾生", model.spiritName)
        assertEquals(
            when (spirit.stage) {
                SpiritStage.WHELP -> "幼灵"
                SpiritStage.FORMED -> "成形期"
                SpiritStage.AWAKE -> "觉醒"
            },
            model.stageTitle,
        )
        assertEquals("希望被叫阿年", model.rows[0].subtitle)
        assertTrue(model.rows[0].showsIndicator)
    }

    @Test
    fun featureDispatchEmitsIntentsAndDoesNotSettleVitals() {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val beforeVersion = store.snapshotVersion
        val beforeRoom = store.snapshot?.room
        val room = RoomFeatureModel(store.asReader())

        room.dispatchPrimaryDock()
        room.dispatch(RoomUserIntent.OpenCraft)
        room.dispatch(RoomUserIntent.OpenMoreMenu)
        assertTrue(room.isMoreMenuOpen)
        room.dispatch(RoomUserIntent.OpenMemory)
        room.dispatch(RoomUserIntent.DismissMoreMenu)
        assertFalse(room.isMoreMenuOpen)

        assertEquals(
            listOf(
                RoomUserIntent.OpenChat,
                RoomUserIntent.OpenCraft,
                RoomUserIntent.OpenMoreMenu,
                RoomUserIntent.OpenMemory,
                RoomUserIntent.DismissMoreMenu,
            ),
            room.intents.emitted,
        )
        assertEquals(beforeVersion, store.snapshotVersion)
        assertEquals(beforeRoom, store.snapshot?.room)

        for (field in ClientSettlementBan.forbiddenLocalMutations) {
            assertFalse(
                room.intents.emitted.any {
                    it::class.simpleName.orEmpty().contains(field, ignoreCase = true)
                },
            )
        }
    }

    private fun loadBootstrap(path: String) =
        BootstrapMapper.toDomain(json.decodeFromString(bootstrapSerializer, readResource(path)))

    private fun readResource(path: String): String {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return stream.bufferedReader().use { it.readText() }
    }
}

private object InstantParse {
    fun millis(iso: String): Long = java.time.Instant.parse(iso).toEpochMilli()
}
