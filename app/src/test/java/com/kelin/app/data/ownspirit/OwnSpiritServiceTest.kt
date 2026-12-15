package com.kelin.app.data.ownspirit

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.AccessTokenProvider
import com.kelin.app.data.network.KelinApiClient
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.UUID
import java.util.concurrent.TimeUnit

class OwnSpiritServiceTest {
    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun fetchMineDecodesNullNicknameSkillsAndUnknownFutureFields() = runBlocking {
        val service = makeService()
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "ok": true,
                  "data": {
                    "id": "00000000-0000-4000-8000-0000000000a8",
                    "name": "娜美",
                    "nickname": null,
                    "avatar_url": "https://kelin.invalid/spirit-avatar/default-1",
                    "avatar_is_default": true,
                    "stage": "formed",
                    "companion_days": 4,
                    "invite_code": "ABCD2345",
                    "help_count": 0,
                    "skills": [{ "title": "泡茶", "rank_name": "门边学徒" }],
                    "future_field": true
                  },
                  "error": null,
                  "request_id": "req-me",
                  "server_time": "2026-11-19T00:00:00Z"
                }
                """.trimIndent(),
            ),
        )

        val profile = service.fetchMine()
        assertEquals(UUID.fromString("00000000-0000-4000-8000-0000000000a8"), profile.id)
        assertEquals("娜美", profile.name)
        assertNull(profile.nickname)
        assertEquals("娜美", profile.displayName)
        assertEquals("https://kelin.invalid/spirit-avatar/default-1", profile.avatarUrl)
        assertTrue(profile.avatarIsDefault)
        assertEquals("formed", profile.stage)
        assertEquals(4, profile.companionDays)
        assertEquals("ABCD2345", profile.inviteCode)
        assertEquals(0, profile.helpCount)
        assertEquals(1, profile.skills.size)
        assertEquals("泡茶", profile.skills[0].title)
        assertEquals("门边学徒", profile.skills[0].rankName)

        val request = checkNotNull(server.takeRequest(2, TimeUnit.SECONDS))
        assertEquals("GET", request.method)
        assertEquals("/api/v1/spirits/me", request.path)
        assertEquals("Bearer live-token", request.getHeader("Authorization"))
    }

    @Test
    fun updateNicknameSendsPutContractAndDecodesServerProfile() = runBlocking {
        val service = makeService()
        server.enqueue(
            MockResponse().setBody(
                envelopeJson(
                    nickname = "\"小名\"",
                    avatarUrl = "\"https://kelin.invalid/spirit-avatar/default-1\"",
                    avatarIsDefault = true,
                ),
            ),
        )

        val profile = service.updateNickname("小名")
        assertEquals("小名", profile.nickname)
        assertEquals("小名", profile.displayName)

        val request = checkNotNull(server.takeRequest(2, TimeUnit.SECONDS))
        assertEquals("PUT", request.method)
        assertEquals("/api/v1/spirits/me/nickname", request.path)
        assertEquals("Bearer live-token", request.getHeader("Authorization"))
        val json = Json.parseToJsonElement(request.body.readUtf8()).jsonObject
        assertEquals("小名", json["nickname"]?.jsonPrimitive?.content)
    }

    @Test
    fun uploadAvatarSendsRawBase64JsonContractWithoutDataPrefix() = runBlocking {
        val service = makeService()
        server.enqueue(
            MockResponse().setBody(
                envelopeJson(
                    nickname = "null",
                    avatarUrl = "\"https://kelin.invalid/spirit-avatar/custom-1.jpg\"",
                    avatarIsDefault = false,
                ),
            ),
        )

        val rawBytes = "hello".toByteArray(Charsets.UTF_8)
        val profile = service.uploadAvatar(rawBytes)
        assertFalse(profile.avatarIsDefault)
        assertEquals("https://kelin.invalid/spirit-avatar/custom-1.jpg", profile.avatarUrl)

        val request = checkNotNull(server.takeRequest(2, TimeUnit.SECONDS))
        assertEquals("POST", request.method)
        assertEquals("/api/v1/spirits/me/avatar", request.path)
        assertEquals("Bearer live-token", request.getHeader("Authorization"))
        val json = Json.parseToJsonElement(request.body.readUtf8()).jsonObject
        val encoded = json["content_base64"]?.jsonPrimitive?.content.orEmpty()
        assertEquals("aGVsbG8=", encoded)
        assertFalse(encoded.startsWith("data:"))
    }

    @Test
    fun restoreDefaultAvatarPostsEmptyBodyAndReturnsDefaultState() = runBlocking {
        val service = makeService()
        server.enqueue(
            MockResponse().setBody(
                envelopeJson(
                    nickname = "null",
                    avatarUrl = "\"https://kelin.invalid/spirit-avatar/default-1\"",
                    avatarIsDefault = true,
                ),
            ),
        )

        val profile = service.restoreDefaultAvatar()
        assertTrue(profile.avatarIsDefault)

        val request = checkNotNull(server.takeRequest(2, TimeUnit.SECONDS))
        assertEquals("POST", request.method)
        assertEquals("/api/v1/spirits/me/avatar/default", request.path)
        assertEquals("Bearer live-token", request.getHeader("Authorization"))
        assertEquals(0L, request.bodySize)
    }

    @Test
    fun staleSessionRejectsBeforeNetworkCall() = runBlocking {
        val service = makeService(isCurrent = { false })
        val error = runCatching { service.updateNickname("小名") }.exceptionOrNull()
        assertTrue(error is ApiRequestException)
        assertEquals(AppError.Unauthenticated, (error as ApiRequestException).error)
        assertEquals(0, server.requestCount)
    }

    private fun makeService(isCurrent: () -> Boolean = { true }): HttpOwnSpiritService {
        val api = KelinApiClient(
            baseUrl = server.url("/").toUri(),
            accessToken = AccessTokenProvider { "live-token" },
        )
        return HttpOwnSpiritService(api = api, isCurrentSession = isCurrent)
    }

    private fun envelopeJson(
        nickname: String,
        avatarUrl: String,
        avatarIsDefault: Boolean,
    ): String = """
        {
          "ok": true,
          "data": {
            "id": "00000000-0000-4000-8000-0000000000a8",
            "name": "娜美",
            "nickname": $nickname,
            "avatar_url": $avatarUrl,
            "avatar_is_default": $avatarIsDefault,
            "stage": "formed",
            "companion_days": 4,
            "invite_code": "ABCD2345",
            "help_count": 2,
            "skills": [{ "title": "泡茶", "rank_name": "门边学徒" }]
          },
          "error": null,
          "request_id": "req-write",
          "server_time": "2026-11-19T00:00:00Z"
        }
    """.trimIndent()
}
