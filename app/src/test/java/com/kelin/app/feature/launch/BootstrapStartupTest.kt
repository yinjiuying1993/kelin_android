package com.kelin.app.feature.launch

import com.kelin.app.core.error.AppError
import com.kelin.app.core.session.BootstrapSession
import com.kelin.app.core.session.SessionStore
import com.kelin.app.data.bootstrap.BootstrapCoordinator
import com.kelin.app.data.bootstrap.HttpBootstrapService
import com.kelin.app.data.local.InMemoryBootstrapLocalStore
import com.kelin.app.data.network.AccessTokenProvider
import com.kelin.app.data.network.KelinApiClient
import com.kelin.app.domain.model.RoomHostUiState
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.UUID
import java.util.concurrent.TimeUnit

class BootstrapStartupTest {
    private lateinit var server: MockWebServer
    private lateinit var startup: BootstrapStartup
    private val sessionStore = SessionStore()
    private val accountId = UUID.fromString("00000000-0000-4000-8000-0000000000aa")

    @Before
    fun startServer() {
        server = MockWebServer()
        server.start()
        val api = KelinApiClient(server.url("/").toUri(), AccessTokenProvider { "bootstrap-test-token" })
        startup = BootstrapStartup(
            BootstrapSession(sessionStore, InMemoryBootstrapLocalStore(), BootstrapCoordinator(), HttpBootstrapService(api)),
        )
    }

    @After
    fun stopServer() = server.shutdown()

    @Test
    fun noSpiritUsesHatchAndExistingSpiritEntersRoom() = runBlocking {
        replyWithFixture("no_spirit")
        assertEquals(BootstrapDestination.NeedsHatch, startup.open(accountId))
        assertNull(sessionStore.snapshot?.spirit)
        assertEquals("2026-09-08T00:00:00Z", sessionStore.snapshot?.serverTime)
        assertEquals("00000000-0000-4000-8000-000000000021", sessionStore.snapshot?.requestId)
        val request = checkNotNull(server.takeRequest(1, TimeUnit.SECONDS))
        assertEquals("GET", request.method)
        assertEquals("/api/v1/bootstrap", request.path)
        assertEquals("Bearer bootstrap-test-token", request.getHeader("Authorization"))

        for ((fixture, version) in listOf("just_created" to 1, "full_user" to 184)) {
            replyWithFixture(fixture)
            val room = startup.open(accountId) as BootstrapDestination.Room
            assertTrue(room.state is RoomHostUiState.Ready)
            val spirit = checkNotNull(sessionStore.snapshot?.spirit)
            assertEquals(RoomNavigationOwner(accountId, spirit.id), room.navigationOwner(accountId))
            assertEquals(version, sessionStore.snapshotVersion)
        }
    }

    @Test
    fun networkErrorRetainsSameAccountRoomButNeverShowsItToAnotherAccount() = runBlocking {
        replyWithFixture("full_user")
        startup.open(accountId)
        replyWithNetworkFailure()
        var preview: BootstrapDestination.Room? = null
        val result = startup.open(accountId) { preview = it } as BootstrapDestination.Room
        assertTrue((preview?.state as RoomHostUiState.Ready).isRefreshing)
        assertTrue(result.state is RoomHostUiState.Offline)
        assertEquals(preview?.navigationOwner(accountId), result.navigationOwner(accountId))
        assertEquals(184, sessionStore.snapshotVersion)

        replyWithNetworkFailure()
        val secondAccount = UUID.fromString("00000000-0000-4000-8000-0000000000bb")
        assertEquals(BootstrapDestination.Retry(AppError.NetworkUnavailable), startup.open(secondAccount))
        assertNull(result.navigationOwner(secondAccount))
        assertNull(sessionStore.snapshot)

        replyWithFixture("no_spirit")
        assertEquals(BootstrapDestination.NeedsHatch, startup.open(secondAccount))
    }

    @Test
    fun freshNoSpiritRevokesPreviousRoomEvenWhenItsCacheWasShownDuringRefresh() = runBlocking {
        replyWithFixture("just_created")
        val original = checkNotNull(startup.open(accountId).navigationOwner(accountId))
        val prior = RoomNavigation(original).select(RoomTab.WIZARD).open(RoomRoute.ServiceStatus(RoomTab.WIZARD))

        replyWithFixture("no_spirit")
        var cached: BootstrapDestination.Room? = null
        val refreshed = startup.open(accountId) { cached = it }
        assertEquals(original, cached?.navigationOwner(accountId))
        assertEquals(BootstrapDestination.NeedsHatch, refreshed)
        val revoked = prior.withOwner(refreshed.navigationOwner(accountId))
        assertEquals(RoomTab.ROOM, revoked.selected)
        assertNull(revoked.current)
        assertNull(sessionStore.snapshot?.spirit)

        replyWithFixture("just_created")
        val restored = startup.open(accountId)
        assertEquals(original, restored.navigationOwner(accountId))
        assertNull(revoked.withOwner(restored.navigationOwner(accountId)).select(RoomTab.WIZARD).current)
    }

    @Test
    fun missingSchemaVersionIsNotInterpretedAsNoSpirit() = runBlocking {
        val malformed = readFixture("no_spirit").replace("\"schema_version\": 2,", "")
        server.enqueue(MockResponse().setBody(malformed))
        assertEquals(BootstrapDestination.Retry(AppError.Decoding), startup.open(accountId))
        assertNull(sessionStore.snapshot)
    }

    @Test
    fun projectRoomFallsBackToLiveSessionSnapshotWhenComposeStateLags() = runBlocking {
        replyWithFixture("full_user")
        val room = startup.open(accountId) as BootstrapDestination.Room
        // Simulate first-frame Compose collectAsState lag: destination is Room, UI snapshot still null.
        val projected = startup.projectRoom(room, snapshot = null)
        assertTrue(projected != null)
        assertEquals(room.owner, projected!!.owner)
        assertTrue(projected.state is RoomHostUiState.Ready)
        assertEquals(184, sessionStore.snapshotVersion)
    }

    private fun replyWithFixture(name: String) {
        server.enqueue(MockResponse().setBody(readFixture(name)))
    }

    private fun readFixture(name: String): String =
        checkNotNull(javaClass.getResourceAsStream("/fixtures/bootstrap/$name.json")).bufferedReader().use { it.readText() }

    private fun replyWithNetworkFailure() {
        server.enqueue(
            MockResponse().setResponseCode(503).setBody(
                """{"ok":false,"error":{"code":"DEPENDENCY_UNAVAILABLE","message":"not shown"},"request_id":"test-error","server_time":"2026-09-08T00:00:00Z"}""",
            ),
        )
    }
}
