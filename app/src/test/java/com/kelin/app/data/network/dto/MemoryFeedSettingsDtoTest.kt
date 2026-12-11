package com.kelin.app.data.network.dto

import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.MemoryFeedSettingsMapper
import com.kelin.app.domain.model.FeedKind
import com.kelin.app.domain.model.MemoryFilter
import com.kelin.app.domain.model.MemoryType
import com.kelin.app.domain.model.RecallMethod
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryFeedSettingsDtoTest {
    private val json = KelinJson.api

    @Test
    fun memoriesPageFixtureDecodesFourTypesOnly() {
        val data = envelopeData("fixtures/a1t02/memories_page_first.json")
        val pageDto = json.decodeFromJsonElement(MemoryPageDto.serializer(), data)
        val page = MemoryFeedSettingsMapper.toDomain(pageDto)
        assertEquals(2, page.items.size)
        assertEquals(MemoryType.PREFERENCE, page.items[0].type)
        assertEquals(MemoryType.EMOTION, page.items[1].type)
        assertTrue(page.hasMore)
        assertEquals("kelin.mem.v1.a", page.nextCursor)
    }

    @Test
    fun memoryTypeRejectsSpeechSightRelation() {
        for (bad in listOf("speech", "sight", "relation")) {
            val raw = memoryJson(type = bad)
            assertFailsDecoding { json.decodeFromString(MemoryPublicDto.serializer(), raw) }
        }
    }

    @Test
    fun memoryFilterRejectsSpeechSight() {
        for (bad in listOf("speech", "sight")) {
            assertFailsDecoding {
                json.decodeFromString(MemoryFilterDto.serializer(), "\"$bad\"")
            }
        }
        assertEquals(
            MemoryFilter.EMOTION,
            MemoryFeedSettingsMapper.toDomain(MemoryFilterDto.EMOTION),
        )
        assertEquals("relationship", MemoryFeedSettingsMapper.queryValue(MemoryFilter.RELATIONSHIP))
    }

    @Test
    fun tombstoneRejectsBodyFields() {
        val raw = """
            {
              "id": "00000000-0000-4000-8000-000000000099",
              "deleted_at": "2026-09-08T00:00:00Z",
              "summary": "should not appear"
            }
        """.trimIndent()
        assertFailsDecoding { json.decodeFromString(MemoryTombstoneDto.serializer(), raw) }
    }

    @Test
    fun recallFixtureMethodIsFoodOnly() {
        val data = envelopeData("fixtures/a1t02/recall_success.json").jsonObject
        val resource = json.decodeFromJsonElement(
            RecallResourceDto.serializer(),
            data.getValue("resource"),
        )
        assertEquals(RecallMethod.FOOD, MemoryFeedSettingsMapper.toDomain(resource).method)

        val upsert = data.getValue("patch").jsonObject.getValue("memories_upsert").jsonArray
        val memories = json.decodeFromJsonElement(
            ListSerializer(MemoryPublicDto.serializer()),
            upsert,
        )
        assertEquals(MemoryTypeDto.RELATIONSHIP, memories.single().type)

        assertFailsDecoding {
            json.decodeFromString(RecallMethodDto.serializer(), "\"sight_memory\"")
        }
        assertFailsDecoding {
            json.decodeFromString(RecallMethodDto.serializer(), "\"sight\"")
        }
    }

    @Test
    fun feedFixtureRejectsSightKind() {
        val data = envelopeData("fixtures/a1t02/feed_success.json").jsonObject
        val resource = json.decodeFromJsonElement(
            FeedResourceDto.serializer(),
            data.getValue("resource"),
        )
        assertEquals(FeedKind.FOOD, MemoryFeedSettingsMapper.toDomain(resource).kind)
        assertFailsDecoding { json.decodeFromString(FeedKindDto.serializer(), "\"sight\"") }
    }

    @Test
    fun preferencesRejectNotificationFieldsAndImageFeed() {
        val data = envelopeData("fixtures/a1t02/spirit_patch_success.json").jsonObject
        val prefsJson = data.getValue("patch").jsonObject.getValue("preferences")
        val prefs = json.decodeFromJsonElement(UserPreferencesPublicDto.serializer(), prefsJson)
        assertEquals("Asia/Shanghai", prefs.timezone)
        assertTrue(prefs.remoteSearchOn)

        val withPush = """
            {
              "tts_on": true,
              "visit_on": false,
              "timezone": "Asia/Shanghai",
              "default_city": null,
              "location_weather_on": false,
              "remote_search_on": true,
              "push_on": true
            }
        """.trimIndent()
        assertFailsDecoding {
            json.decodeFromString(UserPreferencesPublicDto.serializer(), withPush)
        }

        val withImageFeed = """
            { "remote_search": true, "image_feed": true }
        """.trimIndent()
        assertFailsDecoding {
            json.decodeFromString(FeatureFlagsDto.serializer(), withImageFeed)
        }
    }

    private fun memoryJson(type: String): String = """
        {
          "id": "00000000-0000-4000-8000-000000000080",
          "type": "$type",
          "summary": "x",
          "tags": [],
          "salience": 1,
          "confidence": 0.5,
          "status": "active",
          "version": 1,
          "created_at": "2026-09-08T00:00:00Z"
        }
    """.trimIndent()

    private fun envelopeData(path: String) =
        json.parseToJsonElement(readResource(path)).jsonObject.getValue("data")

    private fun assertFailsDecoding(block: () -> Unit) {
        try {
            block()
            throw AssertionError("expected decoding failure")
        } catch (_: SerializationException) {
            // expected
        } catch (_: IllegalArgumentException) {
            // expected for mapper guards
        }
    }

    private fun readResource(path: String): String {
        val loader = requireNotNull(javaClass.classLoader) { "missing classLoader" }
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return stream.bufferedReader().use { it.readText() }
    }
}
