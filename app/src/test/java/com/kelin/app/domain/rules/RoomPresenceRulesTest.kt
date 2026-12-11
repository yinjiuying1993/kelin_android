package com.kelin.app.domain.rules

import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asReader
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.domain.model.PresenceStatus
import com.kelin.app.domain.model.SpiritStatus
import com.kelin.app.domain.model.toSpiritStatus
import com.kelin.app.feature.room.RoomFeatureModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomPresenceRulesTest {
    private val json = KelinJson.api
    private val bootstrapSerializer =
        ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())

    @Test
    fun priorityIsLostThenStudyThenAwayThenHome() {
        assertEquals(
            listOf(
                SpiritStatus.LOST,
                SpiritStatus.STUDY,
                SpiritStatus.AWAY,
                SpiritStatus.HOME,
            ),
            RoomPresenceRules.priority,
        )
        assertEquals(
            SpiritStatus.LOST,
            RoomPresenceRules.resolvePrimaryState(
                listOf(SpiritStatus.HOME, SpiritStatus.AWAY, SpiritStatus.STUDY, SpiritStatus.LOST),
            ),
        )
        assertEquals(
            SpiritStatus.STUDY,
            RoomPresenceRules.resolvePrimaryState(
                listOf(SpiritStatus.HOME, SpiritStatus.AWAY, SpiritStatus.STUDY),
            ),
        )
        assertEquals(
            SpiritStatus.AWAY,
            RoomPresenceRules.resolvePrimaryState(
                listOf(SpiritStatus.HOME, SpiritStatus.AWAY),
            ),
        )
        assertEquals(
            SpiritStatus.HOME,
            RoomPresenceRules.resolvePrimaryState(listOf(SpiritStatus.HOME)),
        )
    }

    @Test
    fun displayedStatusKeepsHigherPriorityWhenRoomAndSpiritConflict() {
        assertEquals(
            SpiritStatus.LOST,
            RoomPresenceRules.displayedStatus(room = SpiritStatus.HOME, spirit = SpiritStatus.LOST),
        )
        assertEquals(
            SpiritStatus.STUDY,
            RoomPresenceRules.displayedStatus(room = SpiritStatus.STUDY, spirit = SpiritStatus.AWAY),
        )
        assertEquals(
            SpiritStatus.AWAY,
            RoomPresenceRules.displayedStatus(room = SpiritStatus.HOME, spirit = SpiritStatus.AWAY),
        )
        assertEquals(
            SpiritStatus.HOME,
            RoomPresenceRules.displayedStatus(room = null, spirit = SpiritStatus.HOME),
        )
    }

    @Test
    fun displayCopyIsReadOnlyMapping() {
        assertEquals("雾生", RoomPresenceRules.title(SpiritStatus.HOME, "雾生"))
        assertEquals("它出去学了", RoomPresenceRules.title(SpiritStatus.STUDY, "雾生"))
        assertEquals("它去了朋友家", RoomPresenceRules.title(SpiritStatus.AWAY, "雾生"))
        assertEquals("它不在", RoomPresenceRules.title(SpiritStatus.LOST, "雾生"))

        assertEquals("在家", RoomPresenceRules.fallbackStatusText(SpiritStatus.HOME))
        assertEquals("它出去学了", RoomPresenceRules.fallbackStatusText(SpiritStatus.STUDY))
        assertEquals("它去了朋友家", RoomPresenceRules.fallbackStatusText(SpiritStatus.AWAY))
        assertEquals("房间里还留着一点温度", RoomPresenceRules.fallbackStatusText(SpiritStatus.LOST))

        assertTrue(RoomPresenceRules.spiritVisible(SpiritStatus.HOME))
        assertFalse(RoomPresenceRules.spiritVisible(SpiritStatus.STUDY))
        assertFalse(RoomPresenceRules.spiritVisible(SpiritStatus.AWAY))
        assertFalse(RoomPresenceRules.spiritVisible(SpiritStatus.LOST))
    }

    @Test
    fun wirePresenceMapsIntoDisplayEnumWithoutInventingStudyOrLost() {
        assertEquals(SpiritStatus.HOME, PresenceStatus.HOME.toSpiritStatus())
        assertEquals(SpiritStatus.AWAY, PresenceStatus.AWAY.toSpiritStatus())
    }

    @Test
    fun roomFeatureMapsServerHomeWithoutLocalElapsed() {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val room = RoomFeatureModel(store.asReader())
        assertEquals(PresenceStatus.HOME, room.status)
        assertEquals(SpiritStatus.HOME, room.primaryStatus)
        assertEquals(store.snapshot?.spirit?.name, room.presenceTitle)
        assertTrue(room.spiritVisible)
    }

    private fun loadBootstrap(path: String) =
        BootstrapMapper.toDomain(json.decodeFromString(bootstrapSerializer, readResource(path)))

    private fun readResource(path: String): String {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return stream.bufferedReader().use { it.readText() }
    }
}
