package com.kelin.app.feature.v3

import com.kelin.app.core.error.AppError
import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asReader
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.domain.model.BootstrapSnapshot
import com.kelin.app.domain.rules.V3GateSurface
import com.kelin.app.domain.rules.V3GatedListState
import com.kelin.app.domain.rules.V3SpiritGateCopy
import com.kelin.app.domain.rules.V3SpiritGateRules
import com.kelin.app.domain.rules.V3SpiritRequired
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class V3SpiritGateTest {
    private val json = KelinJson.api
    private val envelopeSerializer =
        ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())

    @Test
    fun hasSpiritFollowsTheSnapshot() {
        assertFalse(V3SpiritGateRules.hasSpirit(null))
        assertFalse(V3SpiritGateRules.hasSpirit(load("fixtures/bootstrap/no_spirit.json")))
        assertTrue(V3SpiritGateRules.hasSpirit(load("fixtures/bootstrap/just_created.json")))
    }

    @Test
    fun missingSpiritBlocksTheRequestAndReportsNotFound() {
        val gate = V3SpiritGate(store("fixtures/bootstrap/no_spirit.json").asReader())
        var sent = false
        val blocked = assertThrows(V3SpiritRequired::class.java) {
            gate.run {
                sent = true
                it
            }
        }
        assertFalse(sent)
        assertEquals(AppError.NotFound, blocked.appError)
        assertFalse(gate.hasSpirit)
    }

    @Test
    fun formedSpiritIsAllowedToSend() {
        val gate = V3SpiritGate(store("fixtures/bootstrap/just_created.json").asReader())
        val spirit = gate.run { it }
        assertEquals("ABCD2345", spirit.inviteCode)
        assertTrue(gate.hasSpirit)
    }

    @Test
    fun noSpiritIsNotAnEmptyListEvenWithSampleRowsOrNotFound() {
        assertEquals(
            V3GatedListState.SPIRIT_REQUIRED,
            V3SpiritGateRules.listLoadState(hasSpirit = false, itemCount = 0, fetchError = null),
        )
        assertEquals(
            V3GatedListState.SPIRIT_REQUIRED,
            V3SpiritGateRules.listLoadState(hasSpirit = false, itemCount = 2, fetchError = null),
        )
        assertEquals(
            V3GatedListState.SPIRIT_REQUIRED,
            V3SpiritGateRules.listLoadState(
                hasSpirit = false,
                itemCount = null,
                fetchError = AppError.NotFound,
            ),
        )
        assertEquals(
            V3GatedListState.EMPTY,
            V3SpiritGateRules.listLoadState(hasSpirit = true, itemCount = 0, fetchError = null),
        )
        assertEquals(
            V3GatedListState.CONTENT,
            V3SpiritGateRules.listLoadState(hasSpirit = true, itemCount = 2, fetchError = null),
        )
        assertEquals(
            V3GatedListState.FAILED,
            V3SpiritGateRules.listLoadState(
                hasSpirit = true,
                itemCount = null,
                fetchError = AppError.NotFound,
            ),
        )
    }

    @Test
    fun blockedCopyPointsBackToHatching() {
        assertEquals("还传不了艺", V3SpiritGateCopy.blocked(V3GateSurface.CRAFT).title)
        assertEquals("还问不了艺", V3SpiritGateCopy.blocked(V3GateSurface.ASK).title)
        assertEquals("先孵化一枚蛋，房间才会亮起来。", V3SpiritGateCopy.craftBlocked.message)
        assertEquals("开始孵化", V3SpiritGateCopy.askBlocked.recoveryActionTitle)
    }

    private fun store(path: String): SessionStore = SessionStore().also { it.replace(load(path)) }

    private fun load(path: String): BootstrapSnapshot {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        val raw = stream.bufferedReader().use { it.readText() }
        return BootstrapMapper.toDomain(json.decodeFromString(envelopeSerializer, raw))
    }
}
