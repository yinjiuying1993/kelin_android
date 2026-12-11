package com.kelin.app.feature.launch

import com.kelin.app.core.error.AppError
import com.kelin.app.core.session.BootstrapSession
import com.kelin.app.core.session.SessionStore
import com.kelin.app.data.bootstrap.BootstrapCoordinator
import com.kelin.app.data.local.InMemoryBootstrapLocalStore
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.dto.WizardReadingKindDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.data.wizard.WizardService
import com.kelin.app.debug.WizardFixtureApi
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.model.WizardPhase
import com.kelin.app.domain.model.WizardReadingListItem
import com.kelin.app.domain.model.WizardRequestException
import com.kelin.app.domain.rules.WizardCalendar
import com.kelin.app.domain.rules.WizardGender
import com.kelin.app.feature.wizard.WizardBirthForm
import com.kelin.app.feature.wizard.WizardDivinationForm
import com.kelin.app.feature.wizard.WizardEntryFlow
import com.kelin.app.feature.wizard.WizardHub
import com.kelin.app.feature.wizard.WizardTarotForm
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class WizardRoomIntegrationTest {
    private val account = UUID(1, 1)
    private val roomSnapshot = snapshot("just_created")
    private var fresh = roomSnapshot
    private val startup = BootstrapStartup(
        BootstrapSession(SessionStore(), InMemoryBootstrapLocalStore(), BootstrapCoordinator()) { fresh },
    )

    @Test
    fun allFourEntriesUseTheScopedHttpServiceForWritesAndReads() = runTest {
        data class Request(val method: String, val path: String, val body: String, val readTimeoutMs: Int)
        val requests = mutableListOf<Request>()
        val client = WizardFixtureApi().client(OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            check(request.header("Authorization") == "Bearer wizard-fixture-token")
            check(!request.header("X-Request-ID").isNullOrBlank())
            val body = Buffer().also { request.body?.writeTo(it) }.readUtf8()
            requests += Request(request.method, request.url.encodedPath, body, chain.readTimeoutMillis())
            chain.proceed(request)
        }.build())
        val service = startup.wizard(owner(), client)
        val ids = WizardKind.entries.map { kind ->
            val flow = entry(service, kind)
            assertTrue(flow.open(hasSpirit = true))
            flow.loadHistory()
            assertTrue(flow.history.items.isEmpty())
            flow.send()
            assertEquals(WizardPhase.RESULT, flow.submit.phase)
            assertTrue(flow.presented.blocks.isNotEmpty())
            val id = requireNotNull(flow.submit.readingId)
            flow.loadHistory()
            assertEquals(id, flow.history.items.single().id)
            val priorWrites = requests.count { it.method == "POST" }
            flow.openRecord(flow.history.items.single())
            assertEquals(priorWrites, requests.count { it.method == "POST" })
            assertNull(flow.detail.loadError)
            id
        }
        assertEquals(4, ids.distinct().size)
        val writes = requests.filter { it.method == "POST" }
        assertEquals(setOf("peach-blossom", "ziwei", "divination", "tarot"), writes.map { it.path.substringAfterLast('/') }.toSet())
        assertTrue(writes.all { it.path.startsWith("/api/v1/wizard/") && it.readTimeoutMs == 120_000 })
        assertTrue(writes.all { request ->
            "\"client_id\"" in request.body &&
                listOf("\"user_id\"", "\"pillars\"", "\"minute\"", "\"cards\"", "\"cast\"").none { it in request.body }
        })
        assertTrue(requests.filter { it.method == "GET" }.all { it.readTimeoutMs == 15_000 })
    }

    @Test
    fun write404ClosesTheEntryAndRequestsBootstrapButMissingDetailDoesNot() = runTest {
        val requestCount = AtomicInteger()
        val client = WizardFixtureApi().client(OkHttpClient.Builder().addInterceptor { chain ->
            requestCount.incrementAndGet()
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(404).message("Fixture")
                .body("""{"ok":false,"data":null,"error":{"code":"NOT_FOUND","message":"hidden"},"request_id":"r1","server_time":"2026-11-19T00:00:00Z"}""".toResponseBody())
                .build()
        }.build())
        val service = startup.wizard(owner(), client)
        var refreshCount = 0
        val flow = entry(service, WizardKind.TAROT) { refreshCount++ }
        assertTrue(flow.open(hasSpirit = true))
        flow.openRecord(WizardReadingListItem(UUID(3, 1), WizardKind.TAROT, "2026-11-19T00:00:00Z", "样例"))
        assertEquals(AppError.NotFound, flow.detail.loadError)
        assertEquals(0, refreshCount)

        flow.send()
        assertEquals(1, refreshCount)
        assertNull(flow.hub.route)
        assertFalse(flow.hub.canOpen(hasSpirit = true))
        assertNull(flow.submit.clientId)
        fresh = snapshot("no_spirit")
        assertEquals(BootstrapDestination.NeedsHatch, startup.open(account))
        val error = runCatching { service.list(WizardReadingKindDto.TAROT, cursor = null) }.exceptionOrNull()
        assertEquals(AppError.NotFound, (error as WizardRequestException).error)
        assertFalse(flow.open(hasSpirit = false))
        assertEquals(2, requestCount.get())
    }

    @Test
    fun aResponseFromAPreviousAccountIsNotDelivered() = runTest {
        val sent = CompletableDeferred<Unit>()
        val release = CountDownLatch(1)
        val client = WizardFixtureApi().client(OkHttpClient.Builder().addInterceptor { chain ->
            sent.complete(Unit)
            check(release.await(5, TimeUnit.SECONDS))
            chain.proceed(chain.request())
        }.build())
        val service = startup.wizard(owner(), client)
        val request = async { runCatching { service.list(WizardReadingKindDto.TAROT, cursor = null) } }
        sent.await()
        try {
            startup.open(UUID(1, 2))
        } finally {
            release.countDown()
        }
        assertTrue(request.await().exceptionOrNull() is CancellationException)
    }

    private suspend fun owner() = (startup.open(account) as BootstrapDestination.Room).owner

    private fun entry(
        service: WizardService,
        kind: WizardKind,
        onSpiritMissing: () -> Unit = {},
    ) = WizardEntryFlow(
        service = service,
        hub = WizardHub(),
        birth = WizardBirthForm().apply {
            calendar = WizardCalendar.SOLAR
            gender = WizardGender.FEMALE
            yearText = "1998"
            monthText = "3"
            dayText = "21"
            hour = 12
        },
        divination = WizardDivinationForm().apply {
            setFirst("8")
            setSecond("16")
            question = "今天如何安排？"
        },
        tarot = WizardTarotForm().apply { question = "今天有什么启发？" },
        kind = kind,
        onSpiritMissing = onSpiritMissing,
    )

    private fun snapshot(name: String) = BootstrapMapper.toDomain(KelinJson.api.decodeFromString(
        ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer()),
        checkNotNull(javaClass.getResourceAsStream("/fixtures/bootstrap/$name.json")).bufferedReader().use { it.readText() },
    ))
}
