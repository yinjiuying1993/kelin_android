package com.kelin.app.core.session

import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.dto.MutationResultDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.data.network.mapper.SessionPatchMapper
import com.kelin.app.domain.model.PresenceStatus
import com.kelin.app.domain.model.SessionStoreError
import com.kelin.app.domain.model.SpiritStage
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionPatchEnvelopeTest {
    private val json = KelinJson.api
    private val bootstrapSerializer =
        ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())
    private val mutationSerializer =
        ApiEnvelopeDto.serializer(MutationResultDto.serializer())

    @Test
    fun postSpiritsEnvelopeDecodesResourcePatchEventsQuotas() {
        val envelope = json.decodeFromString(
            mutationSerializer,
            readResource("fixtures/room_spirit/post_spirits_success.json"),
        )
        val data = requireNotNull(envelope.data)
        val patch = SessionPatchMapper.toDomain(data, serverTime = envelope.serverTime)
        assertEquals("spirit", patch.resource?.type)
        assertEquals(1, patch.snapshotVersion)
        assertEquals(SpiritStage.FORMED, patch.spirit?.stage)
        assertEquals(PresenceStatus.HOME, patch.room?.status)
        assertTrue(patch.events.isEmpty())
        assertTrue(patch.quotas?.isEmpty() == true)
    }

    @Test
    fun feedEnvelopeDecodesWithoutNotificationActions() {
        val envelope = json.decodeFromString(
            mutationSerializer,
            readResource("fixtures/a1t02/feed_success.json"),
        )
        val patch = SessionPatchMapper.toDomain(requireNotNull(envelope.data))
        assertEquals("feed", patch.resource?.type)
        assertEquals(2, patch.snapshotVersion)
        assertEquals(1, patch.quotas?.size)
        assertEquals(1, patch.events.size)
        assertEquals("feed.accepted", patch.events.single().type)
    }

    @Test
    fun notificationActionsKeyIsRejected() {
        val raw = readResource("fixtures/a1t02/feed_success.json")
            .replace(
                "\"events\":",
                "\"notification_actions\": [{\"type\":\"push\"}], \"events\":",
            )
        assertFailsDecoding {
            json.decodeFromString(mutationSerializer, raw)
        }
    }

    @Test
    fun nullPatchFieldsDoNotWipeCurrentSnapshot() {
        val store = SessionStore()
        val bootstrap = BootstrapMapper.toDomain(
            json.decodeFromString(
                bootstrapSerializer,
                readResource("fixtures/bootstrap/full_user.json"),
            ),
        )
        store.replace(bootstrap)
        val nameBefore = requireNotNull(store.snapshot?.spirit?.name)
        val roomBefore = requireNotNull(store.snapshot?.room)
        val memoriesBefore = store.snapshot?.latestMemories.orEmpty()

        val patchJson = """
            {
              "resource": {
                "type": "spirit",
                "id": "00000000-0000-4000-8000-000000000201",
                "version": 185
              },
              "patch": {
                "snapshot_version": 185,
                "spirit": null,
                "preferences": null,
                "room": null,
                "report": null,
                "social": null,
                "memories_upsert": [],
                "memory_tombstones": [],
                "postcards_upsert": [],
                "pact": null
              },
              "quotas": [
                {
                  "capability": "food",
                  "used": 2,
                  "limit": 3,
                  "reset_at": "2026-09-08T16:00:00Z"
                }
              ],
              "events": []
            }
        """.trimIndent()
        val result = json.decodeFromString(MutationResultDto.serializer(), patchJson)
        store.apply(SessionPatchMapper.toDomain(result, serverTime = "2026-09-08T04:00:00Z"))

        val after = requireNotNull(store.snapshot)
        assertEquals(185, after.snapshotVersion)
        assertEquals(nameBefore, after.spirit?.name)
        assertEquals(roomBefore, after.room)
        assertEquals(memoriesBefore, after.latestMemories)
        assertEquals(1, after.quotas.size)
        assertEquals(2, after.quotas.single().used)
        assertEquals("2026-09-08T04:00:00Z", after.serverTime)
    }

    @Test
    fun stalePatchIsRejectedAndFlagsRefresh() {
        val store = SessionStore()
        store.replace(
            BootstrapMapper.toDomain(
                json.decodeFromString(
                    bootstrapSerializer,
                    readResource("fixtures/bootstrap/full_user.json"),
                ),
            ),
        )
        val stale = SessionPatchMapper.toDomain(
            json.decodeFromString(
                MutationResultDto.serializer(),
                """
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
                    "room": null,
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
                """.trimIndent(),
            ),
        )
        try {
            store.apply(stale)
            throw AssertionError("expected stale patch failure")
        } catch (error: SessionStoreError.StalePatch) {
            assertEquals(184, error.currentVersion)
            assertEquals(10, error.patchVersion)
            assertTrue(store.needsBootstrapRefresh)
            assertEquals(184, store.snapshotVersion)
        }
    }

    @Test
    fun applyWithoutSnapshotFails() {
        val store = SessionStore()
        assertNull(store.snapshot)
        val envelope = json.decodeFromString(
            mutationSerializer,
            readResource("fixtures/room_spirit/post_spirits_success.json"),
        )
        val patch = SessionPatchMapper.toDomain(requireNotNull(envelope.data))
        try {
            store.apply(patch)
            throw AssertionError("expected missing snapshot")
        } catch (_: SessionStoreError.MissingSnapshot) {
            // expected
        }
    }

    private fun assertFailsDecoding(block: () -> Unit) {
        try {
            block()
            throw AssertionError("expected decoding failure")
        } catch (_: SerializationException) {
            // expected
        }
    }

    private fun readResource(path: String): String {
        val loader = requireNotNull(javaClass.classLoader) { "missing classLoader" }
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return stream.bufferedReader().use { it.readText() }
    }
}
