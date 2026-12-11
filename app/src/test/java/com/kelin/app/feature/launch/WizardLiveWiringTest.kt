package com.kelin.app.feature.launch

import com.kelin.app.AppServices
import com.kelin.app.config.AppConfig
import com.kelin.app.core.error.AppError
import com.kelin.app.data.auth.AuthSession
import com.kelin.app.data.auth.AuthSessionStore
import com.kelin.app.data.auth.SupabaseAuthApi
import com.kelin.app.data.local.AccountDiskStorage
import com.kelin.app.data.network.dto.WizardReadingKindDto
import com.kelin.app.data.wizard.LiveWizardService
import com.kelin.app.domain.model.RoomHostUiState
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.model.WizardPhase
import com.kelin.app.domain.model.WizardRequestException
import com.kelin.app.feature.wizard.WizardBirthForm
import com.kelin.app.feature.wizard.WizardDivinationForm
import com.kelin.app.feature.wizard.WizardEntryFlow
import com.kelin.app.feature.wizard.WizardHub
import com.kelin.app.feature.wizard.WizardTarotForm
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

class WizardLiveWiringTest {
    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var server: MockWebServer

    @Before
    fun startServer() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun stopServer() {
        server.shutdown()
    }

    @Test
    fun liveGraphAuthenticatesBootstrapsAndWiresWizardToLiveWizardService() = runBlocking {
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val authStore = MemoryAuthStore()
        try {
            val services = createServices(authStore, scope)
            server.enqueue(sessionResponse("first-access", "first-refresh"))
            server.enqueue(bootstrapFixture("just_created"))
            server.enqueue(tarotWriteResponse(READING_ID))
            server.enqueue(tarotListResponse(READING_ID))
            server.enqueue(tarotDetailResponse(READING_ID))

            val accountId = services.auth.open()
            assertEquals(UUID.fromString(USER_ID), accountId)

            val destination = services.startup.open(accountId) as BootstrapDestination.Room
            assertTrue(destination.state is RoomHostUiState.Ready)

            val service = services.startup.wizard(destination.owner, services.api)
            assertTrue(service is LiveWizardService)
            val journal = services.startup.wizardJournal(destination.owner, services.local.wizardPending)

            val flow = tarotFlow(service, "今天有什么启发？").apply { useJournal(journal) }
            assertTrue(flow.open(hasSpirit = true))
            flow.send()
            assertEquals(WizardPhase.RESULT, flow.submit.phase)
            assertEquals(UUID.fromString(READING_ID), flow.submit.readingId)
            assertTrue(flow.presented.blocks.isNotEmpty())
            assertNull(services.local.wizardPending.load(accountId, destination.owner.spiritId, WizardKind.TAROT))

            flow.loadHistory()
            assertEquals(listOf(UUID.fromString(READING_ID)), flow.history.items.map { it.id })
            flow.openRecord(flow.history.items.single())
            assertNull(flow.detail.loadError)
            assertTrue(flow.presented.cardLines.isNotEmpty())

            val signup = nextRequest()
            assertEquals("POST", signup.method)
            assertEquals("/auth/v1/signup", signup.path)

            val bootstrap = nextRequest()
            assertEquals("GET", bootstrap.method)
            assertEquals("/api/v1/bootstrap", bootstrap.path)
            assertEquals("Bearer first-access", bootstrap.getHeader("Authorization"))

            val write = nextRequest()
            assertEquals("POST", write.method)
            assertEquals("/api/v1/wizard/tarot", write.path)
            assertEquals("Bearer first-access", write.getHeader("Authorization"))
            assertFalse(write.getHeader("X-Request-ID").isNullOrBlank())
            val writeBody = write.body.readUtf8()
            assertTrue(writeBody.contains("\"client_id\""))
            assertFalse(writeBody.contains("\"cards\""))

            val list = nextRequest()
            assertEquals("GET", list.method)
            assertEquals("/api/v1/wizard/readings?kind=tarot&limit=30", list.path)
            assertEquals("Bearer first-access", list.getHeader("Authorization"))

            val detail = nextRequest()
            assertEquals("GET", detail.method)
            assertEquals("/api/v1/wizard/readings/$READING_ID", detail.path)
            assertEquals("Bearer first-access", detail.getHeader("Authorization"))
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun wizardWriteRefreshesExpiredTokenOn401AndReplaysSameClientId() = runBlocking {
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val authStore = MemoryAuthStore()
        try {
            val services = createServices(authStore, scope)
            server.enqueue(sessionResponse("first-access", "first-refresh"))
            server.enqueue(bootstrapFixture("just_created"))
            server.enqueue(MockResponse().setResponseCode(401))
            server.enqueue(sessionResponse("second-access", "second-refresh"))
            server.enqueue(tarotWriteResponse(READING_ID))

            val accountId = services.auth.open()
            val room = services.startup.open(accountId) as BootstrapDestination.Room
            val service = services.startup.wizard(room.owner, services.api)
            val journal = services.startup.wizardJournal(room.owner, services.local.wizardPending)

            val flow = tarotFlow(service, "刷新令牌后重试").apply { useJournal(journal) }
            assertTrue(flow.open(hasSpirit = true))
            flow.send()
            assertEquals(WizardPhase.RESULT, flow.submit.phase)
            assertEquals("second-refresh", authStore.saved?.refreshToken)
            assertNull(services.local.wizardPending.load(accountId, room.owner.spiritId, WizardKind.TAROT))

            nextRequest() // signup
            nextRequest() // bootstrap
            val initialWrite = nextRequest()
            assertEquals("Bearer first-access", initialWrite.getHeader("Authorization"))
            val initialBody = initialWrite.body.readUtf8()

            val refresh = nextRequest()
            assertEquals("/auth/v1/token?grant_type=refresh_token", refresh.path)

            val replayedWrite = nextRequest()
            assertEquals("/api/v1/wizard/tarot", replayedWrite.path)
            assertEquals("Bearer second-access", replayedWrite.getHeader("Authorization"))
            assertEquals(initialBody, replayedWrite.body.readUtf8())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun terminalAuthFailureClearsAccountSessionAndInvalidatesWizardService() = runBlocking {
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val authStore = MemoryAuthStore()
        try {
            val services = createServices(authStore, scope)
            server.enqueue(sessionResponse("first-access", "first-refresh"))
            server.enqueue(bootstrapFixture("just_created"))
            server.enqueue(MockResponse().setResponseCode(401))
            server.enqueue(
                MockResponse().setResponseCode(400)
                    .setBody("""{"code":400,"error_code":"refresh_token_not_found","msg":"expired"}"""),
            )

            val accountId = services.auth.open()
            val room = services.startup.open(accountId) as BootstrapDestination.Room
            val service = services.startup.wizard(room.owner, services.api)

            val firstFailure = runCatching {
                service.list(WizardReadingKindDto.TAROT, cursor = null)
            }.exceptionOrNull()
            assertTrue(firstFailure is CancellationException || (firstFailure as? WizardRequestException)?.error == AppError.Unauthenticated)
            assertNull(services.auth.activeAccountId.value)
            assertNull(authStore.saved)
            assertNull(services.startup.snapshots.value)

            val countBeforeRetry = server.requestCount
            val secondFailure = runCatching {
                service.list(WizardReadingKindDto.TAROT, cursor = null)
            }.exceptionOrNull() as WizardRequestException
            assertEquals(AppError.NotFound, secondFailure.error)
            assertEquals(countBeforeRetry, server.requestCount)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun missingTokenDoesNotSendWizardRequest() = runBlocking {
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        try {
            val services = createServices(MemoryAuthStore(), scope)
            val service = LiveWizardService(services.api)
            val error = runCatching {
                service.list(WizardReadingKindDto.TAROT, cursor = null)
            }.exceptionOrNull() as WizardRequestException
            assertEquals(AppError.Unauthenticated, error.error)
            assertEquals(0, server.requestCount)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun offlineBootstrapKeepsOfflineStateAndMainActivityPreservesSampleAuthGate() = runBlocking {
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        try {
            val services = createServices(MemoryAuthStore(), scope)
            server.enqueue(sessionResponse("first-access", "first-refresh"))
            server.enqueue(bootstrapFixture("just_created"))
            server.enqueue(
                MockResponse().setResponseCode(503).setBody(
                    """{"ok":false,"error":{"code":"DEPENDENCY_UNAVAILABLE","message":"hidden"},"request_id":"req-1","server_time":"2026-11-19T00:00:00Z"}""",
                ),
            )

            val accountId = services.auth.open()
            assertTrue((services.startup.open(accountId) as BootstrapDestination.Room).state is RoomHostUiState.Ready)
            val offlineRoom = services.startup.open(accountId) as BootstrapDestination.Room
            assertTrue(offlineRoom.state is RoomHostUiState.Offline)

            val debugSample = AppConfig.fromFields(
                supabaseUrl = "https://example.supabase.co",
                supabaseAnonKey = "debug-anon-key-not-for-production",
                apiBaseUrl = "http://10.0.2.2:8000",
                appEnv = "dev",
                isDebugBuild = true,
            )
            assertTrue(debugSample.usesSampleAuth)

            val mainActivity = File(moduleRoot(), "app/src/main/java/com/kelin/app/MainActivity.kt").readText()
            assertTrue(mainActivity.contains("BuildConfig.DEBUG && config.usesSampleAuth"))
            assertTrue(mainActivity.contains("BootstrapStartupScreen("))
            assertTrue(mainActivity.contains("wizardClient = services.api"))
            assertTrue(mainActivity.contains("wizardPending = services.local.wizardPending"))
            assertFalse(mainActivity.contains("UnwiredWizardService"))
        } finally {
            scope.cancel()
        }
    }

    private fun createServices(authStore: AuthSessionStore, scope: CoroutineScope): AppServices {
        val base = server.url("/").toUri()
        return AppServices.create(
            authApi = SupabaseAuthApi(base, "publishable-test"),
            authStore = authStore,
            apiBaseUrl = base,
            local = AccountDiskStorage(folder.newFolder()),
            applicationScope = scope,
        )
    }

    private fun tarotFlow(service: com.kelin.app.data.wizard.WizardService, question: String) = WizardEntryFlow(
        service = service,
        hub = WizardHub(),
        birth = WizardBirthForm(),
        divination = WizardDivinationForm(),
        tarot = WizardTarotForm().apply { this.question = question },
        kind = WizardKind.TAROT,
    )

    private fun nextRequest() = checkNotNull(server.takeRequest(2, TimeUnit.SECONDS))

    private fun sessionResponse(accessToken: String, refreshToken: String) = MockResponse().setBody(
        """{"access_token":"$accessToken","refresh_token":"$refreshToken","expires_in":3600,"token_type":"bearer","user":{"id":"$USER_ID","is_anonymous":true}}""",
    )

    private fun bootstrapFixture(name: String) = MockResponse().setBody(
        checkNotNull(javaClass.getResourceAsStream("/fixtures/bootstrap/$name.json"))
            .bufferedReader().use { it.readText() },
    )

    private fun tarotWriteResponse(id: String) = MockResponse().setBody(
        """{"ok":true,"data":{"id":"$id","question":"今天有什么启发？","cards":[{"position":"past","name":"愚者","reversed":false},{"position":"present","name":"力量","reversed":true},{"position":"future","name":"星星","reversed":false}],"past":"过去正文","present":"现在正文","future":"未来正文"},"error":null,"request_id":"req-write","server_time":"2026-11-19T00:00:00Z"}""",
    )

    private fun tarotListResponse(id: String) = MockResponse().setBody(
        """{"ok":true,"data":{"items":[{"id":"$id","kind":"tarot","created_at":"2026-11-19T00:00:00Z","summary":"今天有什么启发？"}],"next_cursor":null,"has_more":false},"error":null,"request_id":"req-list","server_time":"2026-11-19T00:00:00Z"}""",
    )

    private fun tarotDetailResponse(id: String) = MockResponse().setBody(
        """{"ok":true,"data":{"id":"$id","question":"今天有什么启发？","cards":[{"position":"past","name":"愚者","reversed":false},{"position":"present","name":"力量","reversed":true},{"position":"future","name":"星星","reversed":false}],"past":"过去正文","present":"现在正文","future":"未来正文","created_at":"2026-11-19T00:00:00Z"},"error":null,"request_id":"req-detail","server_time":"2026-11-19T00:00:00Z"}""",
    )

    private fun moduleRoot(): File {
        val start = File(requireNotNull(System.getProperty("user.dir")))
        return generateSequence(start) { it.parentFile }.take(5).first { dir ->
            File(dir, "app/src/main").isDirectory
        }
    }

    private class MemoryAuthStore(var saved: AuthSession? = null) : AuthSessionStore {
        override suspend fun load(): AuthSession? = saved
        override suspend fun save(session: AuthSession) { saved = session }
        override suspend fun clear() { saved = null }
    }

    private companion object {
        const val USER_ID = "2f2ffe19-4b24-448f-9014-afd733c47506"
        const val READING_ID = "00000000-0000-4000-8000-0000000000d9"
    }
}
