package com.kelin.app.feature.ask

import com.kelin.app.core.error.AppError
import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asReader
import com.kelin.app.data.ask.AskMapper
import com.kelin.app.data.ask.AskPaths
import com.kelin.app.data.ask.FakeAskService
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.AskSpiritPublicProfileDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.domain.model.AskPublicProfile
import com.kelin.app.domain.model.AskPublicSkill
import com.kelin.app.domain.model.AskQuestion
import com.kelin.app.domain.model.BootstrapSnapshot
import com.kelin.app.domain.rules.AskPresentationRules
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class AskSpiritProfileTest {
    private val json = KelinJson.api
    private val viewerSpiritId = UUID.fromString("00000000-0000-4000-8000-000000000010")
    private val spiritId = UUID.fromString("20000000-0000-4000-8000-000000000001")
    private val questionId = UUID.fromString("40000000-0000-4000-8000-0000000000b1")

    @Test
    fun publicProfileKeepsNameHelpCountAndSkills() {
        val decoded = json.decodeFromString(
            ApiEnvelopeDto.serializer(AskSpiritPublicProfileDto.serializer()),
            """
            {
              "ok": true,
              "data": {
                "id": "20000000-0000-4000-8000-000000000001",
                "name": "雾生",
                "display_name": "小名",
                "avatar_url": "https://kelin.invalid/spirit-avatar/default-1",
                "help_count": 2,
                "skills": [
                  {"title": "泡茶", "rank_name": "门边学徒"},
                  {"title": "温杯", "rank_name": null}
                ]
              },
              "request_id": "req-ask-public",
              "server_time": "2026-11-04T00:00:00Z"
            }
            """.trimIndent(),
        )
        val profile = AskMapper.toDomain(requireNotNull(decoded.data))
        assertEquals("小名", profile.name)
        assertEquals(2, profile.helpCount)
        assertEquals("https://kelin.invalid/spirit-avatar/default-1", profile.avatarUrl)
        assertEquals(listOf("泡茶", "温杯"), profile.skills.map { it.title })
        assertEquals(listOf("门边学徒", null), profile.skills.map { it.rankName })
        assertThrows(SerializationException::class.java) {
            json.decodeFromString(
                AskSpiritPublicProfileDto.serializer(),
                """
                {
                  "id": "20000000-0000-4000-8000-000000000001",
                  "name": "雾生",
                  "display_name": "小名",
                  "avatar_url": "https://kelin.invalid/spirit-avatar/default-1",
                  "help_count": 2,
                  "invite_code": "SHOULD-NOT-SURFACE",
                  "skills": []
                }
                """.trimIndent(),
            )
        }
    }

    @Test
    fun emptySkillsStillKeepTheHelpCount() = runTest {
        val service = FakeAskService()
        service.publicProfile = AskPublicProfile(
            id = spiritId,
            name = "素纸",
            helpCount = 4,
            avatarUrl = "https://kelin.invalid/spirit-avatar/default-1",
            skills = emptyList(),
        )
        val session = store("fixtures/bootstrap/just_created.json")
        val model = AskSpiritProfileModel(spiritId, session.asReader(), service)
        model.load()
        assertEquals("素纸", model.profile?.name)
        assertEquals(4, model.profile?.helpCount)
        assertTrue(model.profile?.skills?.isEmpty() == true)
        assertEquals(AskPaths.spiritPublic(spiritId), service.lastPath)
        assertTrue(model.showsChatButton)
        assertEquals(1, session.snapshotVersion)
    }

    @Test
    fun chatOpensOnlyForSomeoneElsesSpirit() {
        val theirs = spiritId
        assertTrue(
            AskPresentationRules.showsSpiritChatButton(
                hasSpirit = true,
                viewerSpiritId = viewerSpiritId,
                profileSpiritId = theirs,
                isOfficial = false,
            ),
        )
        assertFalse(
            AskPresentationRules.showsSpiritChatButton(
                hasSpirit = true,
                viewerSpiritId = viewerSpiritId,
                profileSpiritId = viewerSpiritId,
                isOfficial = false,
            ),
        )
        assertFalse(
            AskPresentationRules.showsSpiritChatButton(
                hasSpirit = false,
                viewerSpiritId = null,
                profileSpiritId = theirs,
                isOfficial = false,
            ),
        )
        assertFalse(
            AskPresentationRules.showsSpiritChatButton(
                hasSpirit = true,
                viewerSpiritId = viewerSpiritId,
                profileSpiritId = theirs,
                isOfficial = true,
            ),
        )
        assertNull(AskPresentationRules.parseSpiritId("雾生"))
        assertNull(AskPresentationRules.parseSpiritId("rain-light"))
        assertEquals(spiritId, AskPresentationRules.parseSpiritId(spiritId.toString()))
    }

    @Test
    fun theDetailHandsOverItsSpiritId() = runTest {
        val service = FakeAskService()
        val session = store("fixtures/bootstrap/just_created.json")
        service.seed(
            AskQuestion(
                id = questionId,
                question = "灯还亮吗",
                spiritName = "雾生",
                spiritId = spiritId,
                official = false,
                rankName = null,
                skillTitle = null,
                rated = false,
                rating = null,
                turns = emptyList(),
            ),
        )
        val detail = AskQuestionDetailModel(questionId, session.asReader(), service)
        detail.load()
        val opened = requireNotNull(detail.profileSpiritId())
        assertEquals(spiritId, opened)
        service.publicProfile = AskPublicProfile(
            id = opened,
            name = "雾生",
            helpCount = 0,
            avatarUrl = "https://kelin.invalid/spirit-avatar/default-1",
            skills = listOf(AskPublicSkill(title = "看灯", rankName = "门边学徒")),
        )
        val profile = AskSpiritProfileModel(opened, session.asReader(), service)
        profile.load()
        assertEquals(AskPaths.spiritPublic(spiritId), service.lastPath)
        assertEquals(listOf("看灯"), profile.profile?.skills?.map { it.title })
    }

    @Test
    fun officialAndOfflineDoNotOpenChatOrSend() = runTest {
        val service = FakeAskService()
        service.publicProfile = AskPublicProfile(
            id = spiritId,
            name = "官方精灵",
            helpCount = 1,
            avatarUrl = "https://kelin.invalid/spirit-avatar/default-1",
            skills = emptyList(),
        )
        val session = store("fixtures/bootstrap/just_created.json")
        val official = AskSpiritProfileModel(
            spiritId = spiritId,
            session = session.asReader(),
            askService = service,
            official = true,
        )
        official.load()
        assertEquals("官方精灵", official.profile?.name)
        assertFalse(official.showsChatButton)

        val offline = AskSpiritProfileModel(
            spiritId = spiritId,
            session = session.asReader(),
            askService = service,
            isOffline = true,
        )
        val pathBefore = service.lastPath
        offline.load()
        assertEquals(AppError.NetworkUnavailable, offline.loadError)
        assertNull(offline.profile)
        assertEquals(pathBefore, service.lastPath)
    }

    private fun store(path: String): SessionStore = SessionStore().also { it.replace(load(path)) }

    private fun load(path: String): BootstrapSnapshot {
        val envelope = ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return BootstrapMapper.toDomain(json.decodeFromString(envelope, stream.bufferedReader().use { it.readText() }))
    }
}
