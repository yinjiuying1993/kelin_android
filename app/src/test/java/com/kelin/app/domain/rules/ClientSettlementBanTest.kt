package com.kelin.app.domain.rules

import com.kelin.app.core.session.SessionStore
import com.kelin.app.data.network.dto.SpiritPublicDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.domain.model.Spirit
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClientSettlementBanTest {
    @Test
    fun localBondPlusOneIsRejected() {
        assertFailsWithMessage("bond") {
            ClientSettlementBan.increaseBond(current = 12, delta = 1)
        }
    }

    @Test
    fun localHungerMoodStatusStageAreRejected() {
        assertFailsWithMessage("hunger") {
            ClientSettlementBan.adjustHunger(current = 80, delta = -1)
        }
        assertFailsWithMessage("mood") {
            ClientSettlementBan.adjustMood(current = 60, delta = 1)
        }
        assertFailsWithMessage("status") {
            ClientSettlementBan.setStatusLocally("away")
        }
        assertFailsWithMessage("stage") {
            ClientSettlementBan.setStageLocally("awake")
        }
        assertFailsWithMessage("energy") {
            ClientSettlementBan.adjustEnergy(current = 70, delta = 5)
        }
    }

    @Test
    fun spiritDomainHasNoVitalityCounters() {
        val names = Spirit::class.java.declaredFields.map { it.name }.toSet()
        for (forbidden in ClientSettlementBan.forbiddenVitalityCounters) {
            assertFalse(
                "Spirit must not expose local vitality counter $forbidden",
                names.any { it == forbidden || it.endsWith(".$forbidden") },
            )
        }
        assertTrue(names.any { it == "stage" })
        assertTrue(names.any { it == "status" })
    }

    @Test
    fun spiritDtoRejectsBondAndHungerKeys() {
        val withBond = """
            {
              "id": "00000000-0000-4000-8000-000000000010",
              "name": "未名",
              "egg": "warm",
              "invite_code": "ABCD2345",
              "stage": "formed",
              "status": "home",
              "version": 1,
              "hatched_at": "2026-09-08T00:00:00Z",
              "created_at": "2026-09-08T00:00:00Z",
              "bond": 1
            }
        """.trimIndent()
        val withHunger = withBond.replace("\"bond\": 1", "\"hunger\": 80")
        assertFailsDecoding(withBond)
        assertFailsDecoding(withHunger)
    }

    @Test
    fun sessionStoreHasNoLocalVitalityMutators() {
        val methods = SessionStore::class.java.methods.map { it.name }.toSet()
        for (name in listOf(
            "increaseBond",
            "adjustHunger",
            "adjustMood",
            "setStatusLocally",
            "setStageLocally",
            "settle",
        )) {
            assertFalse(name in methods)
        }
        assertTrue("apply" in methods)
        assertTrue("replace" in methods)
    }

    @Test
    fun forbiddenFieldListsAreLocked() {
        assertEquals(
            setOf("bond", "hunger", "energy", "mood"),
            ClientSettlementBan.forbiddenVitalityCounters,
        )
        assertEquals(
            setOf("bond", "hunger", "energy", "mood", "status", "stage"),
            ClientSettlementBan.forbiddenLocalMutations,
        )
    }

    private fun assertFailsWithMessage(field: String, block: () -> Unit) {
        try {
            block()
            throw AssertionError("expected local settlement of $field to fail")
        } catch (error: IllegalStateException) {
            assertTrue(error.message?.contains(field) == true)
            assertTrue(error.message?.contains("must not settle") == true)
        }
    }

    private fun assertFailsDecoding(raw: String) {
        try {
            KelinJson.api.decodeFromString(SpiritPublicDto.serializer(), raw)
            throw AssertionError("expected decoding failure")
        } catch (_: SerializationException) {
            // expected
        }
    }
}
