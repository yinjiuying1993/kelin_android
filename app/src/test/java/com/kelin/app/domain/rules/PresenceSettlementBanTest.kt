package com.kelin.app.domain.rules

import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asReader
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.domain.model.Spirit
import com.kelin.app.domain.model.SpiritStatus
import com.kelin.app.feature.room.RoomFeatureModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PresenceSettlementBanTest {
    private val json = KelinJson.api
    private val bootstrapSerializer =
        ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())

    @Test
    fun elapsedBasedPresenceSettleApisAlwaysFail() {
        assertFailsWithPresenceSettle {
            PresenceSettlementBan.advanceByElapsedHours(
                current = SpiritStatus.HOME,
                elapsedHours = 72,
            )
        }
        assertFailsWithPresenceSettle {
            PresenceSettlementBan.settleAwayIfIdle18h(
                current = SpiritStatus.HOME,
                idleHours = 18,
            )
        }
        assertFailsWithPresenceSettle {
            PresenceSettlementBan.settleLostIfIdle72h(
                current = SpiritStatus.HOME,
                idleHours = 72,
            )
        }
        assertFailsWithPresenceSettle {
            PresenceSettlementBan.setStatusFromLastInteractAt(
                current = SpiritStatus.HOME,
                lastInteractEpochMillis = 0L,
                nowEpochMillis = System.currentTimeMillis(),
            )
        }
        assertFailsWithMessage("status") {
            ClientSettlementBan.setStatusLocally("away")
        }
    }

    @Test
    fun oldIdleDoesNotSwitchHomeViaRoomPresenceRules() {
        // Even with a long idle story, rules only accept server status enums.
        val primary = RoomPresenceRules.displayedStatus(
            room = SpiritStatus.HOME,
            spirit = SpiritStatus.HOME,
        )
        assertEquals(SpiritStatus.HOME, primary)
        assertEquals(
            SpiritStatus.HOME,
            RoomPresenceRules.resolvePrimaryState(SpiritStatus.HOME),
        )

        // Simulated "elapsed" values must not be readable as inputs on the rules API.
        val ruleMethods = RoomPresenceRules::class.java.methods.map { it.name }.toSet()
        for (forbidden in listOf(
            "elapsed",
            "lastInteract",
            "idle",
            "settleAway",
            "settleLost",
            "advance",
            "countdown",
        )) {
            assertTrue(
                "RoomPresenceRules must not expose elapsed settle helper $forbidden",
                ruleMethods.none { it.contains(forbidden, ignoreCase = true) },
            )
        }
    }

    @Test
    fun spiritDomainHasNoLocalIdleClockFields() {
        val names = Spirit::class.java.declaredFields.map { it.name.lowercase() }.toSet()
        for (forbidden in listOf(
            "lastinteractat",
            "last_interact_at",
            "awayuntil",
            "away_until",
            "studyuntil",
            "study_until",
            "idlehours",
            "elapsed",
        )) {
            assertFalse(
                "Spirit must not carry local settle clock field $forbidden",
                names.any { it.contains(forbidden) },
            )
        }
    }

    @Test
    fun roomFeatureKeepsServerHomeDespiteLongClientClockGap() {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val room = RoomFeatureModel(store.asReader())

        assertEquals(SpiritStatus.HOME, room.primaryStatus)
        val version = room.snapshotVersion
        val text = room.textStatus

        // Advancing a client clock / waiting must not rewrite destination.
        Thread.sleep(5)
        room.applyConnectivity(isOffline = true, isShowingCachedSnapshot = true)
        assertEquals(SpiritStatus.HOME, room.primaryStatus)
        room.applyConnectivity(isOffline = false, isShowingCachedSnapshot = false)
        assertEquals(SpiritStatus.HOME, room.primaryStatus)
        assertEquals(version, room.snapshotVersion)
        assertEquals(text, room.textStatus)

        val featureMethods = RoomFeatureModel::class.java.methods.map { it.name }.toSet()
        for (forbidden in listOf("settle", "elapsed", "lastInteract", "idle18", "idle72")) {
            assertTrue(
                "RoomFeatureModel must not settle presence via $forbidden",
                featureMethods.none { it.contains(forbidden, ignoreCase = true) },
            )
        }
    }

    private fun assertFailsWithPresenceSettle(block: () -> Unit) {
        try {
            block()
            throw AssertionError("expected presence settle failure")
        } catch (error: IllegalStateException) {
            assertTrue(error.message!!.contains("must not settle presence"))
        }
    }

    private fun assertFailsWithMessage(token: String, block: () -> Unit) {
        try {
            block()
            throw AssertionError("expected failure containing $token")
        } catch (error: IllegalStateException) {
            assertTrue(error.message!!.contains(token))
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
