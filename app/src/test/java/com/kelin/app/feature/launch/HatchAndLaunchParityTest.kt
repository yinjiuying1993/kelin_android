package com.kelin.app.feature.launch

import com.kelin.app.AppServices
import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.data.auth.AuthSession
import com.kelin.app.data.auth.AuthSessionStore
import com.kelin.app.data.auth.SupabaseAuthApi
import com.kelin.app.data.hatch.HttpHatchService
import com.kelin.app.data.local.AccountDiskStorage
import com.kelin.app.data.network.AccessTokenProvider
import com.kelin.app.data.network.KelinApiClient
import com.kelin.app.domain.model.EggType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

class HatchAndLaunchParityTest {
    @get:Rule val folder = TemporaryFolder()

    private lateinit var server: MockWebServer
    private lateinit var api: KelinApiClient
    private val accountId = UUID.fromString("00000000-0000-4000-8000-0000000000aa")

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        api = KelinApiClient(
            baseUrl = server.url("/").toUri(),
            accessToken = AccessTokenProvider { "hatch-test-token" },
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun httpHatchServiceSendsExactIosWireContractAndValidatesResponse() = runBlocking {
        server.enqueue(MockResponse().setBody(readFixture("room_spirit/post_spirits_success.json")))
        val service = HttpHatchService(api)
        val clientId = "00000000-0000-4000-8000-000000000099"
        val request = HatchRequest(
            clientId = clientId,
            egg = EggType.WILD,
            name = "未名",
            consents = HatchConsents(
                aiDisclosureVersion = ConsentDocuments.CURRENT_VERSION,
                userTermsVersion = ConsentDocuments.CURRENT_VERSION,
                dataNoticeVersion = ConsentDocuments.CURRENT_VERSION,
            ),
        )

        service.create(accountId, request)

        val recorded = checkNotNull(server.takeRequest(2, TimeUnit.SECONDS))
        assertEquals("POST", recorded.method)
        assertEquals("/api/v1/spirits", recorded.path)
        assertEquals("Bearer hatch-test-token", recorded.getHeader("Authorization"))
        assertNotNull(recorded.getHeader("X-Request-ID"))

        val json = Json.parseToJsonElement(recorded.body.readUtf8()).jsonObject
        assertEquals(clientId, json["client_id"]?.jsonPrimitive?.content)
        assertEquals("wild", json["egg"]?.jsonPrimitive?.content)
        assertEquals("未名", json["name"]?.jsonPrimitive?.content)

        val consents = json["consents"]?.jsonObject ?: error("missing consents")
        val ai = consents["ai_disclosure"]?.jsonObject ?: error("missing ai_disclosure")
        val notice = consents["data_notice"]?.jsonObject ?: error("missing data_notice")
        val terms = consents["user_terms"]?.jsonObject ?: error("missing user_terms")

        assertEquals(ConsentDocuments.CURRENT_VERSION, ai["document_version"]?.jsonPrimitive?.content)
        assertTrue(ai["explicitly_accepted"]?.jsonPrimitive?.boolean == true)
        assertEquals(ConsentDocuments.CURRENT_VERSION, notice["document_version"]?.jsonPrimitive?.content)
        assertTrue(notice["displayed"]?.jsonPrimitive?.boolean == true)
        assertEquals(ConsentDocuments.CURRENT_VERSION, terms["document_version"]?.jsonPrimitive?.content)
        assertTrue(terms["displayed"]?.jsonPrimitive?.boolean == true)
    }

    @Test
    fun httpHatchServiceRejectsNonSpiritResourceOrMissingSpiritPatch() = runBlocking {
        val service = HttpHatchService(api)
        val request = HatchRequest(
            clientId = UUID.randomUUID().toString(),
            egg = EggType.WARM,
            name = "未名",
            consents = HatchConsents("2026-11-12", "2026-11-12", "2026-11-12"),
        )

        val wrongType = readFixture("room_spirit/post_spirits_success.json")
            .replace("\"type\": \"spirit\"", "\"type\": \"memory\"")
        server.enqueue(MockResponse().setBody(wrongType))
        val wrongTypeError = runCatching { service.create(accountId, request) }.exceptionOrNull()
        assertTrue(wrongTypeError is ApiRequestException && wrongTypeError.error == AppError.Decoding)

        val missingSpirit = """
            {
              "ok": true,
              "data": {
                "resource": {"type": "spirit", "id": "00000000-0000-4000-8000-000000000010", "version": 1},
                "patch": {"snapshot_version": 1, "spirit": null},
                "quotas": [],
                "events": []
              },
              "error": null,
              "request_id": "req-1",
              "server_time": "2026-09-08T00:00:00Z"
            }
        """.trimIndent()
        server.enqueue(MockResponse().setBody(missingSpirit))
        val missingError = runCatching { service.create(accountId, request) }.exceptionOrNull()
        assertTrue(missingError is ApiRequestException && missingError.error == AppError.Decoding)
    }

    @Test
    fun appServicesWiresLiveHatchEndToEndAndClearsPendingOnCompletion() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val local = AccountDiskStorage(folder.newFolder())
            val authStore = InMemoryAuthSessionStore(
                AuthSession(
                    userId = accountId.toString(),
                    accessToken = "live-token",
                    refreshToken = "refresh-token",
                    expiresAt = Long.MAX_VALUE / 2,
                ),
            )
            val base = server.url("/").toUri()
            val services = AppServices.create(
                authApi = SupabaseAuthApi(base, "publishable-test"),
                authStore = authStore,
                apiBaseUrl = base,
                local = local,
                applicationScope = scope,
            )

            services.auth.open()
            server.enqueue(MockResponse().setBody(readFixture("bootstrap/no_spirit.json")))
            assertEquals(BootstrapDestination.NeedsHatch, services.startup.open(accountId))

            server.enqueue(MockResponse().setBody(readFixture("room_spirit/post_spirits_success.json")))
            server.enqueue(MockResponse().setBody(readFixture("bootstrap/just_created.json")))

            val agreement = HatchAgreement(aiAccepted = true, termsDisplayed = true, noticeDisplayed = true)
            val outcome = services.hatch.submit(accountId, EggType.WARM, agreement) {
                services.startup.open(accountId)
            }
            assertTrue(outcome is HatchOutcome.EnterRoom)
            assertNull(local.pendingHatch.read(accountId))

            val firstReq = checkNotNull(server.takeRequest(2, TimeUnit.SECONDS))
            val secondReq = checkNotNull(server.takeRequest(2, TimeUnit.SECONDS))
            val thirdReq = checkNotNull(server.takeRequest(2, TimeUnit.SECONDS))
            assertEquals("/api/v1/bootstrap", firstReq.path)
            assertEquals("POST", secondReq.method)
            assertEquals("/api/v1/spirits", secondReq.path)
            assertEquals("/api/v1/bootstrap", thirdReq.path)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun eggSelectionAndConsentDocumentsMatchIosParity() {
        assertEquals("2026-11-12", ConsentDocuments.CURRENT_VERSION)
        assertEquals(EggSelectionOption.VARIABLE, EggSelectionOption.DEFAULT)
        assertEquals(EggType.WILD, EggSelectionOption.VARIABLE.eggType)
        assertEquals(EggSelectionOption.WARM, EggSelectionOption.fromEggType(EggType.WARM))
        assertEquals(EggSelectionOption.COLD, EggSelectionOption.fromEggType(EggType.COLD))
        assertEquals(EggSelectionOption.VARIABLE, EggSelectionOption.fromEggType(EggType.WILD))

        assertTrue(LegalCopy.userAgreement.any { it is LegalBlock.Heading && it.text == "1. 它是人工智能" })
        assertTrue(LegalCopy.privacyPolicy.any { it is LegalBlock.Heading && it.text == "1. 我们处理的信息" })

        val docs = ConsentDocuments.defaultHatchDocuments()
        assertEquals("2026-11-12", docs.aiDisclosureVersion)
        assertEquals("2026-11-12", docs.userTerms.version)
        assertEquals("2026-11-12", docs.dataNotice.version)
    }

    @Test
    fun mainActivityWiresHatchPreservesSampleGateAndRemovesUnwiredCopy() {
        val mainActivity = findSource("app/src/main/java/com/kelin/app/MainActivity.kt").readText()
        val startupScreen = findSource("app/src/main/java/com/kelin/app/feature/launch/BootstrapStartupScreen.kt").readText()

        assertTrue(mainActivity.contains("hatch = services.hatch"))
        assertTrue(mainActivity.contains("BuildConfig.DEBUG && config.usesSampleAuth"))
        assertTrue(mainActivity.contains("LaunchGateScreen("))
        assertFalse(startupScreen.contains("孵化入口尚未接入"))
    }

    private fun readFixture(path: String): String =
        checkNotNull(javaClass.getResourceAsStream("/fixtures/$path")).bufferedReader().use { it.readText() }

    private fun findSource(relativePath: String): File {
        val direct = File(relativePath)
        if (direct.exists()) return direct
        val fromApp = File("..", relativePath)
        if (fromApp.exists()) return fromApp
        error("Could not locate $relativePath from ${File(".").absolutePath}")
    }

    private class InMemoryAuthSessionStore(
        private var stored: AuthSession?,
    ) : AuthSessionStore {
        override suspend fun load(): AuthSession? = stored
        override suspend fun save(session: AuthSession) { stored = session }
        override suspend fun clear() { stored = null }
    }
}
