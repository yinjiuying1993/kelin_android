package com.kelin.app.data.wizard

import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.AccessTokenProvider
import com.kelin.app.data.network.KelinApiClient
import com.kelin.app.data.network.dto.WizardBirthRequestDto
import com.kelin.app.data.network.dto.WizardCalendarDto
import com.kelin.app.data.network.dto.WizardGenderDto
import com.kelin.app.data.network.dto.WizardReadingKindDto
import com.kelin.app.domain.model.WizardRequestException
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.URI
import java.util.UUID
import java.util.concurrent.TimeUnit

class LiveWizardServiceTest {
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
    fun aWriteUsesTheLongTimeoutAndBearerHeader() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """{"ok":true,"data":{"id":"00000000-0000-4000-8000-0000000000d1","pillars":{"year":"甲子","month":"乙丑","day":"丙寅","hour":"丁卯"},"gender":"female","calendar":"solar","leap_month":false,"pattern":"……","day_master":"……","marriage":"……","wealth":"……","career":"……"},"error":null,"request_id":"00000000-0000-4000-8000-0000000000f1","server_time":"2026-11-19T00:00:00Z"}""",
            ),
        )
        val service = liveService()
        val reading = service.submitPeach(birth())
        assertEquals(UUID.fromString("00000000-0000-4000-8000-0000000000d1"), reading.id)
        assertEquals("……", reading.pattern)
        val recorded = server.takeRequest(1, TimeUnit.SECONDS)!!
        assertEquals("POST", recorded.method)
        assertEquals("/api/v1/wizard/peach-blossom", recorded.path)
        assertEquals("Bearer test-token", recorded.getHeader("Authorization"))
        assertTrue(!recorded.getHeader("X-Request-ID").isNullOrBlank())
        val body = recorded.body.readUtf8()
        assertTrue(body.contains("\"client_id\""))
        assertTrue(!body.contains("\"pillars\""))
    }

    @Test
    fun aBusinessFailureMapsTheCodeAndListUsesTheShortPath() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """{"ok":false,"data":null,"error":{"code":"CHART_FAILED","message":"hidden","retryable":true},"request_id":"req-1","server_time":"2026-11-19T00:00:00Z"}""",
            ),
        )
        val service = liveService()
        val error = runCatching { service.submitPeach(birth()) }.exceptionOrNull()
        assertTrue(error is WizardRequestException)
        assertEquals(AppError.ChartFailed, (error as WizardRequestException).error)
        assertEquals("/api/v1/wizard/peach-blossom", server.takeRequest(1, TimeUnit.SECONDS)!!.path)

        server.enqueue(
            MockResponse().setBody(
                """{"ok":true,"data":{"items":[],"next_cursor":null,"has_more":false},"error":null,"request_id":"req-2","server_time":"2026-11-19T00:00:00Z"}""",
            ),
        )
        val page = service.list(WizardReadingKindDto.PEACH_BLOSSOM, null, 30)
        assertTrue(page.items.isEmpty())
        assertEquals(
            "/api/v1/wizard/readings?kind=peach_blossom&limit=30",
            server.takeRequest(1, TimeUnit.SECONDS)!!.path,
        )
    }

    @Test
    fun anEmptyTokenDoesNotCallTheServer() = runTest {
        val client = KelinApiClient(
            baseUrl = URI(server.url("/").toString().trimEnd('/')),
            accessToken = AccessTokenProvider { "" },
        )
        val service = LiveWizardService(client)
        val error = runCatching { service.submitPeach(birth()) }.exceptionOrNull()
        assertEquals(AppError.Unauthenticated, (error as WizardRequestException).error)
        assertEquals(0, server.requestCount)
    }

    private fun liveService(): LiveWizardService {
        val client = KelinApiClient(
            baseUrl = URI(server.url("/").toString().trimEnd('/')),
            accessToken = AccessTokenProvider { "test-token" },
        )
        return LiveWizardService(client)
    }

    private fun birth() = WizardBirthRequestDto(
        clientId = "00000000-0000-4000-8000-0000000000c1",
        calendar = WizardCalendarDto.SOLAR,
        year = 1998,
        month = 3,
        day = 21,
        hour = 12,
        leapMonth = false,
        gender = WizardGenderDto.FEMALE,
    )
}
