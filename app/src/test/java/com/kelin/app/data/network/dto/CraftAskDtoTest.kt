package com.kelin.app.data.network.dto

import com.kelin.app.data.ask.AskPaths
import com.kelin.app.data.craft.CraftPaths
import com.kelin.app.data.network.json.KelinJson
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class CraftAskDtoTest {
    private val json = KelinJson.api
    private val craftId = UUID.fromString("40000000-0000-4000-8000-0000000000c1")
    private val questionId = UUID.fromString("40000000-0000-4000-8000-0000000000a1")
    private val spiritId = UUID.fromString("20000000-0000-4000-8000-000000000001")

    @Test
    fun craftPageAndDetailDecodeAndUnknownKeyFails() {
        val page = json.decodeFromString(
            ApiEnvelopeDto.serializer(CraftSkillPageDto.serializer()),
            readResource("fixtures/craft/skill_page.json"),
        )
        val data = requireNotNull(page.data)
        assertEquals(1512, data.totalPoints)
        assertEquals(CraftRankNameDto.APPRENTICE, data.items[0].rankName)
        assertEquals(88, data.items[0].pointsToNext)
        assertNull(data.items[1].pointsToNext)
        assertTrue(data.items[1].atMaxRank)
        assertFalse(data.hasMore)

        val detail = json.decodeFromString(
            ApiEnvelopeDto.serializer(CraftSkillDetailDto.serializer()),
            readResource("fixtures/craft/skill_detail.json"),
        )
        assertEquals(listOf("灯"), requireNotNull(detail.data).keywords)

        val unknown = readResource("fixtures/craft/skill_page.json")
            .replace("\"title\": \"看灯\"", "\"title\": \"看灯\", \"slug\": \"lamp\"")
        assertTrue(
            runCatching {
                json.decodeFromString(
                    ApiEnvelopeDto.serializer(CraftSkillPageDto.serializer()),
                    unknown,
                )
            }.exceptionOrNull() is SerializationException,
        )
    }

    @Test
    fun askPageAndPublicProfileDecode() {
        val page = json.decodeFromString(
            ApiEnvelopeDto.serializer(AskQuestionPageDto.serializer()),
            readResource("fixtures/ask/question_page.json"),
        )
        val item = requireNotNull(page.data).items.single()
        assertEquals("灯还亮吗", item.question)
        assertNull(item.spiritId)
        assertFalse(item.rated)
        assertNull(item.rating)

        val profile = json.decodeFromString(
            ApiEnvelopeDto.serializer(AskSpiritPublicProfileDto.serializer()),
            readResource("fixtures/ask/public_profile.json"),
        )
        val publicProfile = requireNotNull(profile.data)
        assertEquals("雾生", publicProfile.displayName)
        assertEquals(CraftRankNameDto.APPRENTICE, publicProfile.skills.single().rankName)
    }

    @Test
    fun unknownVisibilityAndRatingFail() {
        val visibility = """{"client_id":"$craftId","visibility":"secret"}"""
        val rating = """{"client_id":"$questionId","rating":"一般"}"""
        assertTrue(
            runCatching { json.decodeFromString(CraftVisibilityRequestDto.serializer(), visibility) }
                .exceptionOrNull() is SerializationException,
        )
        assertTrue(
            runCatching { json.decodeFromString(AskRateRequestDto.serializer(), rating) }
                .exceptionOrNull() is SerializationException,
        )
    }

    @Test
    fun deleteBodyIsClientIdOnlyAndPathsMatchMountedRoutes() {
        val body = json.encodeToString(
            CraftDeleteRequestDto.serializer(),
            CraftDeleteRequestDto(craftId.toString()),
        )
        assertEquals(setOf("client_id"), json.parseToJsonElement(body).jsonObject.keys)
        assertEquals("/craft/skills", CraftPaths.skills())
        assertEquals("/craft/skills?cursor=abc", CraftPaths.skills("abc"))
        assertEquals("/craft/skills/$craftId", CraftPaths.skill(craftId))
        assertEquals("/craft/skills/$craftId/visibility", CraftPaths.visibility(craftId))
        assertEquals("/craft/skills/$craftId/self-test", CraftPaths.selfTest(craftId))
        assertEquals("/craft/self-test/turns", CraftPaths.SELF_TEST_TURNS)
        assertEquals("/craft/redeem", CraftPaths.REDEEM)
        assertEquals("/ask/questions/recent", AskPaths.RECENT)
        assertEquals("/ask/questions?view=rated", AskPaths.questions(AskViewDto.RATED))
        assertEquals(
            "/ask/questions?view=all&cursor=abc",
            AskPaths.questions(AskViewDto.ALL, "abc"),
        )
        assertEquals("/ask/questions/$questionId/turns", AskPaths.turns(questionId))
        assertEquals("/ask/questions/$questionId/rating", AskPaths.rating(questionId))
        assertEquals("/ask/helped", AskPaths.HELPED)
        assertEquals("/spirits/$spiritId/public", AskPaths.spiritPublic(spiritId))
    }

    private fun readResource(path: String): String {
        val stream = requireNotNull(javaClass.classLoader).getResourceAsStream(path)
        return requireNotNull(stream) { "missing $path" }.bufferedReader().use { it.readText() }
    }
}
