package com.kelin.app.core.session

import com.kelin.app.core.session.asPatchApplier
import com.kelin.app.core.session.asReader
import com.kelin.app.data.bootstrap.BootstrapDecode
import com.kelin.app.data.bootstrap.BootstrapDecodeException
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.dto.MutationResultDto
import com.kelin.app.data.network.dto.RoomPublicDto
import com.kelin.app.data.network.dto.SpiritStageDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.data.network.mapper.SessionPatchMapper
import com.kelin.app.domain.model.SessionStoreError
import com.kelin.app.feature.chat.ChatFeatureModel
import com.kelin.app.feature.room.RoomFeatureModel
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UnknownEnumAndStalePatchTest {
    private val json = KelinJson.api
    private val bootstrapSerializer =
        ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())
    private val mutationSerializer =
        ApiEnvelopeDto.serializer(MutationResultDto.serializer())

    @Test
    fun unknownRoomStatusFailsObservably() {
        val raw = readResource("fixtures/bootstrap/just_created.json")
            .replace("\"status\": \"home\"", "\"status\": \"sleeping\"")
        assertFailsDecoding {
            json.decodeFromString(bootstrapSerializer, raw)
        }
        assertFailsDecoding {
            json.decodeFromString(RoomPublicDto.serializer(), """
                {
                  "stage_image_key": "formed_image",
                  "letter_key": null,
                  "text_status": "home",
                  "status": "lost"
                }
            """.trimIndent())
        }
    }

    @Test
    fun unknownSpiritStageFailsObservably() {
        assertFailsDecoding {
            json.decodeFromString(SpiritStageDto.serializer(), "\"elder\"")
        }
        val raw = readResource("fixtures/bootstrap/just_created.json")
            .replace("\"stage\": \"formed\"", "\"stage\": \"elder\"")
        try {
            BootstrapDecode.decodeEnvelopeOrThrow(raw)
            throw AssertionError("expected BootstrapDecodeException")
        } catch (_: BootstrapDecodeException) {
            // expected — must not be swallowed into empty room
        }
    }

    @Test
    fun decodeFailureMustNotPresentEmptyRoomAsSuccess() {
        val store = SessionStore()
        store.replace(
            BootstrapMapper.toDomain(
                json.decodeFromString(
                    bootstrapSerializer,
                    readResource("fixtures/bootstrap/full_user.json"),
                ),
            ),
        )
        val before = requireNotNull(store.snapshot)
        val bad = readResource("fixtures/bootstrap/just_created.json")
            .replace("\"status\": \"home\"", "\"status\": \"sleeping\"")

        try {
            val decoded = BootstrapDecode.decodeEnvelopeOrThrow(bad)
            store.replace(decoded)
            throw AssertionError("decode should have failed")
        } catch (_: BootstrapDecodeException) {
            // keep previous snapshot; never invent empty room
            assertEquals(before.snapshotVersion, store.snapshotVersion)
            assertEquals("雾生", store.snapshot?.spirit?.name)
            assertNotEquals(null, store.snapshot?.room)
        }
    }

    @Test
    fun stalePatchIsRejectedWithoutSilentMerge() {
        val store = SessionStore()
        store.replace(
            BootstrapMapper.toDomain(
                json.decodeFromString(
                    bootstrapSerializer,
                    readResource("fixtures/bootstrap/full_user.json"),
                ),
            ),
        )
        val roomBefore = requireNotNull(store.snapshot?.room)
        val textBefore = roomBefore.textStatus

        val staleJson = """
            {
              "resource": {
                "type": "spirit",
                "id": "00000000-0000-4000-8000-000000000201",
                "version": 1
              },
              "patch": {
                "snapshot_version": 10,
                "spirit": null,
                "preferences": null,
                "room": {
                  "stage_image_key": "awake_image",
                  "letter_key": null,
                  "text_status": "被改掉",
                  "status": "away"
                },
                "report": null,
                "social": null,
                "memories_upsert": [],
                "memory_tombstones": [],
                "postcards_upsert": [],
                "pact": null
              },
              "quotas": [],
              "events": []
            }
        """.trimIndent()
        val patch = SessionPatchMapper.toDomain(
            json.decodeFromString(MutationResultDto.serializer(), staleJson),
        )

        val roomFeature = RoomFeatureModel(store.asReader())
        val chat = ChatFeatureModel(store.asReader(), store.asPatchApplier())
        try {
            chat.onServerChatSuccess(patch)
            throw AssertionError("expected stale patch failure")
        } catch (error: SessionStoreError.StalePatch) {
            assertEquals(184, error.currentVersion)
            assertEquals(10, error.patchVersion)
        }

        assertTrue(store.needsBootstrapRefresh)
        assertEquals(184, store.snapshotVersion)
        assertEquals(textBefore, store.snapshot?.room?.textStatus)
        assertEquals(roomBefore.stageImageKey, store.snapshot?.room?.stageImageKey)
        assertEquals(184, roomFeature.snapshotVersion)
        assertNotEquals("被改掉", roomFeature.textStatus)
    }

    @Test
    fun unknownEnumInMutationPatchFailsBeforeApply() {
        val store = SessionStore()
        store.replace(
            BootstrapMapper.toDomain(
                json.decodeFromString(
                    bootstrapSerializer,
                    readResource("fixtures/bootstrap/just_created.json"),
                ),
            ),
        )
        val bad = readResource("fixtures/a1t02/feed_success.json")
            .replace("\"stage\": \"whelp\"", "\"stage\": \"elder\"")
        assertFailsDecoding {
            json.decodeFromString(mutationSerializer, bad)
        }
        assertEquals(1, store.snapshotVersion)
        assertNull(store.snapshot?.spirit?.takeIf { it.stage.name == "ELDER" })
    }

    private fun assertFailsDecoding(block: () -> Unit) {
        try {
            block()
            throw AssertionError("expected decoding failure")
        } catch (_: SerializationException) {
            // expected
        } catch (_: BootstrapDecodeException) {
            // expected
        }
    }

    private fun readResource(path: String): String {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return stream.bufferedReader().use { it.readText() }
    }
}
