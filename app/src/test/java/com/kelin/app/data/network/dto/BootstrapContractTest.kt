package com.kelin.app.data.network.dto

import com.kelin.app.data.network.ContractVersions
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.domain.model.EggType
import com.kelin.app.domain.model.MemoryType
import com.kelin.app.domain.model.SpiritStage
import com.kelin.app.domain.model.StageImageKey
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BootstrapContractTest {
    private val json = KelinJson.api
    private val envelopeSerializer =
        ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())

    @Test
    fun contractFingerprintsLocked() {
        assertEquals(64, ContractVersions.S1_REVIEWED_OPENAPI_SHA256.length)
        assertEquals(64, ContractVersions.FIXTURE_MANIFEST_OPENAPI_SHA256.length)
        assertEquals(
            "no_spirit|just_created|full_user",
            ContractVersions.BOOTSTRAP_FIXTURE_SET,
        )
    }

    @Test
    fun noSpiritBootstrapDecodes() {
        val snapshot = decodeFixture("fixtures/bootstrap/no_spirit.json")
        assertNull(snapshot.spirit)
        assertNull(snapshot.room)
        assertEquals(0, snapshot.snapshotVersion)
        assertEquals(2, snapshot.schemaVersion)
        assertTrue(snapshot.latestMemories.isEmpty())
        assertTrue(snapshot.featureFlags.remoteSearch)
        assertFalse(readResource("fixtures/bootstrap/no_spirit.json").contains("\"onboarding\""))
    }

    @Test
    fun justCreatedBootstrapDecodesHatchedSpiritAndRoom() {
        val snapshot = decodeFixture("fixtures/bootstrap/just_created.json")
        val spirit = requireNotNull(snapshot.spirit)
        val room = requireNotNull(snapshot.room)
        assertEquals("未名", spirit.name)
        assertEquals(EggType.WARM, spirit.egg)
        assertEquals(SpiritStage.FORMED, spirit.stage)
        assertEquals(StageImageKey.FORMED_IMAGE, room.stageImageKey)
        assertEquals(1, snapshot.snapshotVersion)
        assertTrue(snapshot.latestMemories.isEmpty())
        assertFalse(readResource("fixtures/bootstrap/just_created.json").contains("\"onboarding\""))
    }

    @Test
    fun fullUserBootstrapDecodesMemoriesAndQuotas() {
        val snapshot = decodeFixture("fixtures/bootstrap/full_user.json")
        assertEquals("雾生", snapshot.spirit?.name)
        assertEquals(EggType.COLD, snapshot.spirit?.egg)
        assertEquals(184, snapshot.snapshotVersion)
        assertEquals(2, snapshot.latestMemories.size)
        assertEquals(MemoryType.PREFERENCE, snapshot.latestMemories[0].type)
        assertEquals(MemoryType.RELATIONSHIP, snapshot.latestMemories[1].type)
        assertEquals(2, snapshot.quotas.size)
        assertFalse(readResource("fixtures/bootstrap/full_user.json").contains("\"onboarding\""))
    }

    @Test
    fun spiritWithoutRoomFailsMapping() {
        val raw = readResource("fixtures/bootstrap/just_created.json")
            .replace(
                Regex(""""room"\s*:\s*\{[^{}]*\}"""),
                "\"room\": null",
            )
        val envelope = json.decodeFromString(envelopeSerializer, raw)
        assertNull(envelope.data?.room)
        assertFails {
            BootstrapMapper.toDomain(envelope)
        }
    }

    @Test
    fun onboardingKeyIsRejected() {
        val raw = readResource("fixtures/bootstrap/no_spirit.json")
            .replace(
                "\"feature_flags\"",
                "\"onboarding\": {\"required\": true, \"step\": 1, \"total_steps\": 5}, \"feature_flags\"",
            )
        assertFailsDecoding {
            json.decodeFromString(envelopeSerializer, raw)
        }
    }

    @Test
    fun unknownMemoryTypeInBootstrapFails() {
        val raw = readResource("fixtures/bootstrap/full_user.json")
            .replace("\"type\": \"preference\"", "\"type\": \"speech\"")
        assertFailsDecoding {
            json.decodeFromString(envelopeSerializer, raw)
        }
    }

    private fun decodeFixture(path: String) =
        BootstrapMapper.toDomain(json.decodeFromString(envelopeSerializer, readResource(path)))

    private fun assertFailsDecoding(block: () -> Unit) {
        try {
            block()
            throw AssertionError("expected decoding failure")
        } catch (_: SerializationException) {
            // expected
        }
    }

    private fun assertFails(block: () -> Unit) {
        try {
            block()
            throw AssertionError("expected failure")
        } catch (_: IllegalArgumentException) {
            // expected
        } catch (_: IllegalStateException) {
            // expected (error())
        }
    }

    private fun readResource(path: String): String {
        val loader = requireNotNull(javaClass.classLoader) { "missing classLoader" }
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return stream.bufferedReader().use { it.readText() }
    }
}
