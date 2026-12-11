package com.kelin.app.data.network.dto

import com.kelin.app.data.network.ContractVersions
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.RoomSpiritMapper
import com.kelin.app.domain.model.EggType
import com.kelin.app.domain.model.PresenceStatus
import com.kelin.app.domain.model.SpiritStage
import com.kelin.app.domain.model.StageImageKey
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class RoomSpiritDtoTest {
    private val json = KelinJson.api

    @Test
    fun contractFingerprintsAreRecorded() {
        assertEquals(64, ContractVersions.S1_REVIEWED_OPENAPI_SHA256.length)
        assertEquals(64, ContractVersions.FIXTURE_MANIFEST_OPENAPI_SHA256.length)
    }

    @Test
    fun postSpiritsFixtureDecodesRoomAndSpirit() {
        val envelope = readResource("fixtures/room_spirit/post_spirits_success.json")
        val patch = json.parseToJsonElement(envelope).jsonObject
            .getValue("data").jsonObject
            .getValue("patch").jsonObject
        val spiritDto = json.decodeFromJsonElement(
            SpiritPublicDto.serializer(),
            patch.getValue("spirit"),
        )
        val roomDto = json.decodeFromJsonElement(
            RoomPublicDto.serializer(),
            patch.getValue("room"),
        )

        val spirit = RoomSpiritMapper.toDomain(spiritDto)
        val room = RoomSpiritMapper.toDomain(roomDto)

        assertEquals(UUID.fromString("00000000-0000-4000-8000-000000000010"), spirit.id)
        assertEquals("未名", spirit.name)
        assertEquals(EggType.WARM, spirit.egg)
        assertEquals(SpiritStage.FORMED, spirit.stage)
        assertEquals(PresenceStatus.HOME, spirit.status)
        assertEquals(StageImageKey.FORMED_IMAGE, room.stageImageKey)
        assertEquals("home", room.textStatus)
        assertEquals(PresenceStatus.HOME, room.status)
    }

    @Test
    fun missingRequiredRoomFieldFails() {
        val raw = """
            {
              "letter_key": null,
              "text_status": "home",
              "status": "home"
            }
        """.trimIndent()
        assertFailsDecoding { json.decodeFromString(RoomPublicDto.serializer(), raw) }
    }

    @Test
    fun unknownStageImageKeyFails() {
        val raw = """
            {
              "stage_image_key": "legendary_image",
              "letter_key": null,
              "text_status": "home",
              "status": "home"
            }
        """.trimIndent()
        assertFailsDecoding { json.decodeFromString(RoomPublicDto.serializer(), raw) }
    }

    @Test
    fun unknownPresenceStatusFails() {
        val raw = """
            {
              "stage_image_key": "formed_image",
              "letter_key": null,
              "text_status": "home",
              "status": "lost"
            }
        """.trimIndent()
        assertFailsDecoding { json.decodeFromString(RoomPublicDto.serializer(), raw) }
    }

    @Test
    fun weatherKeyOnRoomFails() {
        val raw = """
            {
              "stage_image_key": "formed_image",
              "letter_key": null,
              "text_status": "home",
              "status": "home",
              "weather": "cloudy"
            }
        """.trimIndent()
        assertFailsDecoding { json.decodeFromString(RoomPublicDto.serializer(), raw) }
    }

    @Test
    fun layersAndPendingSightOnRoomFail() {
        val withLayers = """
            {
              "stage_image_key": "formed_image",
              "text_status": "home",
              "status": "home",
              "layers": []
            }
        """.trimIndent()
        val withSight = """
            {
              "stage_image_key": "formed_image",
              "text_status": "home",
              "status": "home",
              "pending_sight": null
            }
        """.trimIndent()
        assertFailsDecoding { json.decodeFromString(RoomPublicDto.serializer(), withLayers) }
        assertFailsDecoding { json.decodeFromString(RoomPublicDto.serializer(), withSight) }
    }

    @Test
    fun scholarMarksOnSpiritFails() {
        val raw = """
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
              "scholar_marks": []
            }
        """.trimIndent()
        assertFailsDecoding { json.decodeFromString(SpiritPublicDto.serializer(), raw) }
    }

    @Test
    fun unknownEggFails() {
        val raw = """
            {
              "id": "00000000-0000-4000-8000-000000000010",
              "name": "未名",
              "egg": "hot",
              "invite_code": "ABCD2345",
              "stage": "formed",
              "status": "home",
              "version": 1,
              "hatched_at": "2026-09-08T00:00:00Z",
              "created_at": "2026-09-08T00:00:00Z"
            }
        """.trimIndent()
        assertFailsDecoding { json.decodeFromString(SpiritPublicDto.serializer(), raw) }
    }

    private fun assertFailsDecoding(block: () -> Unit) {
        try {
            block()
            throw AssertionError("expected decoding failure")
        } catch (error: SerializationException) {
            assertTrue(error.message != null)
        } catch (error: IllegalArgumentException) {
            assertTrue(error.message != null)
        }
    }

    private fun readResource(path: String): String {
        val loader = requireNotNull(javaClass.classLoader) { "missing classLoader" }
        val stream = requireNotNull(loader.getResourceAsStream(path)) {
            "missing resource $path"
        }
        return stream.bufferedReader().use { it.readText() }
    }
}
