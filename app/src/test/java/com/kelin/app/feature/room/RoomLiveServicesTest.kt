package com.kelin.app.feature.room

import com.kelin.app.data.network.AccessTokenProvider
import com.kelin.app.data.network.KelinApiClient
import com.kelin.app.data.recall.HttpRecallService
import com.kelin.app.data.room.HttpRoomSpiritProfileService
import com.kelin.app.domain.model.PresenceStatus
import com.kelin.app.domain.model.RecallMethod
import com.kelin.app.domain.model.RecallMutationError
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

class RoomLiveServicesTest {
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
    fun httpRecallServicePostsLiveRecallAndMapsSpiritNotAway() = runBlocking {
        val api = KelinApiClient(
            baseUrl = server.url("/").toUri(),
            accessToken = AccessTokenProvider { "live-token" },
        )
        val service = HttpRecallService(api)
        val clientId = UUID.fromString("30000000-0000-4000-8000-000000000011")

        server.enqueue(MockResponse().setBody(readResource("fixtures/recall/success.json")))
        val mutation = service.recallFood(clientId)
        assertEquals(RecallMethod.FOOD, mutation.resource.method)
        assertEquals(PresenceStatus.HOME, mutation.patch.spirit?.status)

        val request = checkNotNull(server.takeRequest(2, TimeUnit.SECONDS))
        assertEquals("POST", request.method)
        assertEquals("/api/v1/recall", request.path)
        assertEquals("Bearer live-token", request.getHeader("Authorization"))
        val body = request.body.readUtf8()
        assertTrue(body.contains("\"client_id\":\"$clientId\""))
        assertTrue(body.contains("\"method\":\"food\""))

        server.enqueue(
            MockResponse().setResponseCode(409).setBody(
                """{"ok":false,"error":{"code":"SPIRIT_NOT_AWAY","message":"already home"},"request_id":"req-2","server_time":"2026-11-19T00:00:00Z"}""",
            ),
        )
        val error = runCatching { service.recallFood(clientId) }.exceptionOrNull()
        assertEquals(RecallMutationError.SpiritNotAway, error)
    }

    @Test
    fun httpRoomSpiritProfileServiceReadsSpiritsMeWithExtraFields() = runBlocking {
        val api = KelinApiClient(
            baseUrl = server.url("/").toUri(),
            accessToken = AccessTokenProvider { "live-token" },
        )
        val service = HttpRoomSpiritProfileService(api)
        server.enqueue(
            MockResponse().setBody(
                """{"ok":true,"data":{"id":"20000000-0000-4000-8000-000000000001","name":"雾生","display_name":"雾生小灵","avatar_url":"https://example.com/avatar.png","extra_server_field":true},"error":null,"request_id":"req-3","server_time":"2026-11-19T00:00:00Z"}""",
            ),
        )

        val profile = service.fetchOwnSpiritProfile()
        assertEquals("雾生小灵", profile.displayName)
        assertEquals("https://example.com/avatar.png", profile.avatarUrl)

        val request = checkNotNull(server.takeRequest(2, TimeUnit.SECONDS))
        assertEquals("GET", request.method)
        assertEquals("/api/v1/spirits/me", request.path)
        assertEquals("Bearer live-token", request.getHeader("Authorization"))
    }

    @Test
    fun mainActivityWiresAllLiveServicesAndRemovesDebugRoomMocks() {
        val root = moduleRoot()
        val mainActivity = File(root, "app/src/main/java/com/kelin/app/MainActivity.kt").readText()
        assertTrue(mainActivity.contains("HttpChatServices(services.api)"))
        assertTrue(mainActivity.contains("HttpMemoryService(services.api)"))
        assertTrue(mainActivity.contains("craftClient = services.api"))
        assertTrue(mainActivity.contains("askClient = services.api"))
        assertTrue(mainActivity.contains("spiritChatClient = services.api"))
        assertTrue(mainActivity.contains("roomClient = services.api"))
        assertTrue(mainActivity.contains("wizardClient = services.api"))
        assertTrue(mainActivity.contains("wizardPending = services.local.wizardPending"))

        val debugPanel = File(root, "app/src/debug/java/com/kelin/app/debug/DebugPanelHost.kt").readText()
        assertFalse(debugPanel.contains("RoomPresentationMock"))
        assertFalse(debugPanel.contains("NavigationMockDemo"))
        assertFalse(File(root, "app/src/debug/java/com/kelin/app/debug/RoomPresentationMock.kt").exists())
        assertFalse(File(root, "app/src/debug/java/com/kelin/app/debug/NavigationMockDemo.kt").exists())
        assertFalse(File(root, "app/src/main/java/com/kelin/app/data/recall/RecallService.kt").readText().contains("class FakeRecallService"))
    }

    private fun readResource(path: String): String {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return stream.bufferedReader().use { it.readText() }
    }

    private fun moduleRoot(): File {
        val start = File(requireNotNull(System.getProperty("user.dir")))
        return generateSequence(start) { it.parentFile }.take(5).first { dir ->
            File(dir, "app/src/main").isDirectory
        }
    }
}
