package com.kelin.app.data.network.dto

import com.kelin.app.data.memory.MemoryListQuery
import com.kelin.app.data.memory.MemoryMutationPaths
import com.kelin.app.data.network.ContractVersions
import com.kelin.app.data.network.MemoryContractManifest
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.MemoryFeedSettingsMapper
import com.kelin.app.data.network.mapper.SessionPatchMapper
import com.kelin.app.domain.model.MemoryStatus
import com.kelin.app.domain.model.MemoryType
import com.kelin.app.domain.rules.MemoryMutationRules
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class MemoryContractTest {
    private val json = KelinJson.api
    private val pageSerializer = ApiEnvelopeDto.serializer(MemoryPageDto.serializer())
    private val mutationSerializer = ApiEnvelopeDto.serializer(MutationResultDto.serializer())
    private val errorSerializer = ApiEnvelopeDto.serializer(MemoryPageDto.serializer())

    @Test
    fun contractFingerprintsAndEndpointsLocked() {
        assertEquals(64, MemoryContractManifest.DOCUMENT_REVIEWED_OPENAPI_SHA256.length)
        assertEquals(64, MemoryContractManifest.FIXTURE_MANIFEST_OPENAPI_SHA256.length)
        assertEquals(
            ContractVersions.S1_REVIEWED_OPENAPI_SHA256,
            MemoryContractManifest.DOCUMENT_REVIEWED_OPENAPI_SHA256,
        )
        assertEquals(
            ContractVersions.FIXTURE_MANIFEST_OPENAPI_SHA256,
            MemoryContractManifest.FIXTURE_MANIFEST_OPENAPI_SHA256,
        )
        assertEquals(
            MemoryContractManifest.MEMORY_FIXTURE_SET,
            "list.success|list.pages|list.errors|mutations.success|mutations.conflicts",
        )
        assertEquals(4, MemoryContractManifest.requiredEndpoints.size)
        assertTrue(
            MemoryContractManifest.requiredEndpoints.containsAll(
                listOf(
                    "GET /api/v1/memories",
                    "PATCH /api/v1/memories/{memory_id}",
                    "DELETE /api/v1/memories/{memory_id}",
                    "DELETE /api/v1/memories",
                ),
            ),
        )
        assertEquals(
            setOf("preference", "knowledge", "emotion", "relationship"),
            MemoryContractManifest.memoryPublicTypeValues,
        )
        assertEquals(
            setOf("speech", "sight"),
            MemoryContractManifest.forbiddenLegacyTypes,
        )
        for (path in MemoryContractManifest.requiredListFixturePaths +
            MemoryContractManifest.requiredMutationFixturePaths) {
            assertNotNull("missing $path", javaClass.classLoader!!.getResource(path))
        }
    }

    @Test
    fun listSuccessAndPageFixturesDecodeWithCursorInvariants() {
        val success = decodePage("fixtures/memories/list/success.json")
        assertFalse(success.hasMore)
        assertNull(success.nextCursor)
        assertTrue(success.items.isEmpty())

        val first = decodePage("fixtures/memories/list/page_first.json")
        assertTrue(first.hasMore)
        assertEquals("kelin.mem.v1.a", first.nextCursor)
        assertEquals(2, first.items.size)
        assertEquals(MemoryType.PREFERENCE, first.items[0].type)
        assertEquals(MemoryType.EMOTION, first.items[1].type)
        assertTrue(first.items.none { it.status == MemoryStatus.DELETED })
        assertTrue(first.tombstones.isEmpty())

        val middle = decodePage("fixtures/memories/list/page_middle.json")
        assertTrue(middle.hasMore)
        assertNotNull(middle.nextCursor)
        assertTrue(middle.nextCursor != first.nextCursor)

        val last = decodePage("fixtures/memories/list/page_last.json")
        assertFalse(last.hasMore)
        assertNull(last.nextCursor)
        assertTrue(last.items.isNotEmpty())

        val empty = decodePage("fixtures/memories/list/page_empty.json")
        assertFalse(empty.hasMore)
        assertNull(empty.nextCursor)
        assertTrue(empty.items.isEmpty())
    }

    @Test
    fun listErrorFixturesDecodeInvalidCursorCodes() {
        for (path in listOf(
            "fixtures/memories/list/business_error.json",
            "fixtures/memories/list/invalid_or_expired_cursor.json",
            "fixtures/memories/list/filter_mismatch_cursor.json",
        )) {
            val envelope = json.decodeFromString(errorSerializer, readResource(path))
            assertFalse(path, envelope.ok)
            assertNull(envelope.data)
            assertEquals("INVALID_CURSOR", envelope.error?.code)
            assertFalse(envelope.error!!.retryable)
        }
    }

    @Test
    fun missingRequiredFieldFixtureIsNotAnEnvelope() {
        assertFailsDecoding {
            json.decodeFromString(
                errorSerializer,
                readResource("fixtures/memories/list/missing_required_field.json"),
            )
        }
    }

    @Test
    fun mutationSuccessFixturesMapToAuthoritativePatches() {
        val correct = decodeMutation("fixtures/memories/mutations/patch_correct_success.json")
        assertFalse(correct.clearsAllMemories)
        assertEquals(1, correct.memoriesUpsert.size)
        assertEquals("请叫我阿年", correct.memoriesUpsert.single().summary)
        assertEquals(MemoryStatus.ACTIVE, correct.memoriesUpsert.single().status)
        assertNull(correct.spirit)
        assertTrue(correct.memoryTombstones.isEmpty())
        // Correct body must not invent salience locally — fixture already carries server values.
        assertEquals(90, correct.memoriesUpsert.single().salience)

        val deleted = decodeMutation("fixtures/memories/mutations/delete_success.json")
        assertEquals(1, deleted.memoryTombstones.size)
        assertTrue(deleted.memoriesUpsert.isEmpty())
        assertFalse(readResource("fixtures/memories/mutations/delete_success.json").contains("summary"))

        val clear = decodeMutation("fixtures/memories/mutations/clear_success.json")
        assertTrue(clear.clearsAllMemories)
        assertEquals("memory_clear", clear.resource?.type)
        assertTrue(clear.memoriesUpsert.isEmpty())
        assertTrue(clear.memoryTombstones.isEmpty())
    }

    @Test
    fun mutationConflictFixturesDecodeBusinessErrors() {
        for (path in listOf(
            "fixtures/memories/mutations/patch_idempotency_conflict.json",
            "fixtures/memories/mutations/patch_version_conflict.json",
            "fixtures/memories/mutations/patch_not_found.json",
            "fixtures/memories/mutations/patch_illegal_state.json",
        )) {
            val envelope = json.decodeFromString(mutationSerializer, readResource(path))
            assertFalse(path, envelope.ok)
            assertNull(envelope.data)
            assertNotNull(envelope.error?.code)
            assertFalse(
                "error must not include memory body",
                envelope.error!!.message.contains("阿年") ||
                    envelope.error!!.message.contains("summary"),
            )
        }
    }

    @Test
    fun memoryPublicShapeRejectsLegacyTypesAndTombstoneBody() {
        assertEquals(
            MemoryContractManifest.memoryPublicRequiredKeys,
            listOf(
                "id",
                "type",
                "summary",
                "salience",
                "confidence",
                "status",
                "version",
                "created_at",
            ),
        )
        for (bad in MemoryContractManifest.forbiddenLegacyTypes) {
            assertFailsDecoding {
                json.decodeFromString(
                    MemoryPublicDto.serializer(),
                    memoryJson(type = bad),
                )
            }
        }
        assertFailsDecoding {
            json.decodeFromString(
                MemoryTombstoneDto.serializer(),
                """
                {
                  "id": "00000000-0000-4000-8000-000000000099",
                  "deleted_at": "2026-09-08T00:00:00Z",
                  "summary": "should not appear"
                }
                """.trimIndent(),
            )
        }
        // Deleted must not appear in page items via mapper.
        val deletedItem = memoryJson(type = "preference", status = "deleted")
        val dto = json.decodeFromString(MemoryPublicDto.serializer(), deletedItem)
        assertFails { MemoryFeedSettingsMapper.toDomain(dto) }
    }

    @Test
    fun queryAndMutationRequestBodiesMatchWireContract() {
        assertEquals(
            "/memories?filter=all&limit=30",
            MemoryListQuery.buildPath(com.kelin.app.domain.model.MemoryFilter.ALL),
        )
        assertFalse(MemoryListQuery.buildPath(com.kelin.app.domain.model.MemoryFilter.EMOTION).contains("speech"))

        val clientId = UUID.fromString("70000000-0000-4000-8000-000000000001")
        val correct = MemoryMutationPaths.correctBody(clientId, 1, "请叫我阿年")
        val encoded = json.encodeToJsonElement(MemoryPatchRequestDto.serializer(), correct) as JsonObject
        assertEquals("correct", encoded.getValue("action").jsonPrimitive.content)
        assertEquals("请叫我阿年", encoded.getValue("summary").jsonPrimitive.content)
        assertFalse(encoded.containsKey("salience"))
        assertFalse(encoded.containsKey("confidence"))
        assertFalse(encoded.containsKey("traits"))

        val clear = MemoryMutationPaths.clearBody(clientId)
        assertEquals(MemoryMutationRules.CLEAR_CONFIRM, clear.confirm)
        assertEquals("/memories", MemoryMutationPaths.CLEAR_PATH)
    }

    @Test
    fun pageItemKeysMatchManifestRequiredSet() {
        val raw = readResource("fixtures/memories/list/page_first.json")
        val firstItem = json.parseToJsonElement(raw)
            .jsonObject
            .getValue("data")
            .jsonObject
            .getValue("items")
            .let { it as kotlinx.serialization.json.JsonArray }
            .first()
            .jsonObject
        for (key in MemoryContractManifest.memoryPublicRequiredKeys) {
            assertTrue("missing $key", firstItem.containsKey(key))
        }
        assertFalse(firstItem.containsKey("personality_delta"))
        assertFalse(firstItem.containsKey("traits"))
        assertTrue(firstItem.getValue("type").jsonPrimitive.content in MemoryContractManifest.memoryPublicTypeValues)
        assertTrue(firstItem.getValue("status").jsonPrimitive.content in MemoryContractManifest.memoryPublicStatusValues)
    }

    private fun decodePage(path: String) =
        MemoryFeedSettingsMapper.toDomain(
            requireNotNull(json.decodeFromString(pageSerializer, readResource(path)).data),
        )

    private fun decodeMutation(path: String) =
        SessionPatchMapper.toDomain(
            requireNotNull(json.decodeFromString(mutationSerializer, readResource(path)).data),
        )

    private fun memoryJson(
        type: String,
        status: String = "active",
    ): String = """
        {
          "id": "00000000-0000-4000-8000-000000000080",
          "type": "$type",
          "summary": "x",
          "tags": [],
          "salience": 1,
          "confidence": 0.5,
          "status": "$status",
          "version": 1,
          "created_at": "2026-09-08T00:00:00Z"
        }
    """.trimIndent()

    private fun readResource(path: String): String {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return stream.bufferedReader().use { it.readText() }
    }

    private fun assertFailsDecoding(block: () -> Unit) {
        try {
            block()
            throw AssertionError("expected decoding failure")
        } catch (_: SerializationException) {
            // expected
        } catch (_: IllegalArgumentException) {
            // enum / unknown key paths
        }
    }

    private fun assertFails(block: () -> Unit) {
        try {
            block()
            throw AssertionError("expected failure")
        } catch (_: IllegalArgumentException) {
            // expected
        } catch (_: IllegalStateException) {
            // expected
        }
    }
}
