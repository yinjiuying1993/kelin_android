package com.kelin.app.feature.launch

import com.kelin.app.core.error.AppError
import com.kelin.app.core.session.BootstrapSession
import com.kelin.app.core.session.SessionStore
import com.kelin.app.data.bootstrap.BootstrapCoordinator
import com.kelin.app.data.local.InMemoryBootstrapLocalStore
import com.kelin.app.data.network.AccessTokenProvider
import com.kelin.app.data.network.KelinApiClient
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.AskRateRequestDto
import com.kelin.app.data.network.dto.AskRatingDto
import com.kelin.app.data.network.dto.AskSubmitRequestDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.dto.CraftDeleteRequestDto
import com.kelin.app.data.network.dto.CraftSkillWriteRequestDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.domain.model.AskHistoryFilter
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.UUID
import java.util.concurrent.TimeUnit

class CraftAskTransportTest {
    private val skill = UUID.fromString("00000000-0000-4000-8000-0000000000c1")
    private val clientId = UUID.fromString("00000000-0000-4000-8000-000000000001")
    private lateinit var server: MockWebServer
    private lateinit var startup: BootstrapStartup

    @Before
    fun setup() {
        server = MockWebServer().apply { start() }
        startup = BootstrapStartup(BootstrapSession(SessionStore(), InMemoryBootstrapLocalStore(), BootstrapCoordinator()) {
            BootstrapMapper.toDomain(KelinJson.api.decodeFromString(
                ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer()),
                checkNotNull(javaClass.getResourceAsStream("/fixtures/bootstrap/just_created.json"))
                    .bufferedReader().use { it.readText() },
            ))
        })
    }

    @After
    fun stop() = server.shutdown()

    @Test
    fun craftUsesAuthenticatedBusinessPathsAndReplaysTheOriginalBody() = runTest {
        val requests = mutableListOf<Triple<String, String, String>>()
        val craft = startup.craft(owner(), client(requests))
        val cursor = " cursor+/&= "
        enqueue(page(cursor))
        val first = craft.listSkills(null)
        assertEquals(0, first.totalPoints)
        assertTrue(first.skills.isEmpty())
        enqueue(page(null, skill))
        craft.listSkills(cursor)
        assertEquals(cursor, java.net.URLDecoder.decode(requests.last().second.substringAfter("cursor="), Charsets.UTF_8))

        val body = CraftSkillWriteRequestDto(clientId.toString(), "泡茶", listOf("水温"), "先烧水。", emptyList())
        repeat(2) {
            enqueue(skill(skill))
            assertEquals(skill, craft.createSkill(clientId, body.title, body.keywords, body.description, body.referenceLinks).skill.id)
        }
        enqueue(deleted())
        val removed = craft.deleteSkill(skill, CraftDeleteRequestDto(clientId.toString()))
        assertTrue(removed.deleted)
        assertTrue(requests.all { it.second.startsWith("/api/v1/") && !it.second.contains("/v3/") })
        assertEquals("DELETE", requests.last().first)
        assertEquals("""{"client_id":"$clientId"}""", requests.last().third)
        assertEquals(requests[2].third, requests[3].third)
        assertTrue(requests.all { "\"user_id\"" !in it.third && it.second.let { path -> path.isNotEmpty() } })
        assertTrue(requests.filter { it.first == "GET" }.all { it.second.contains("/craft/") })
    }

    @Test
    fun askKeepsBusinessFailuresAndDoesNotRetryAnUnmatchedQuestion() = runTest {
        val requests = mutableListOf<Triple<String, String, String>>()
        val ask = startup.ask(owner(), client(requests))
        val request = AskSubmitRequestDto(clientId.toString(), "茶叶用多少度的水")
        enqueue("""{"matched":false,"question":null}""")
        val unmatched = ask.submitQuestion(request)
        assertFalse(unmatched.matched)
        assertNull(unmatched.question)
        enqueue("""{"matched":false,"question":null}""")
        ask.submitQuestion(request)
        assertEquals(requests[0].third, requests[1].third)
        assertEquals(1, requests.map { it.third }.distinct().size)

        failed(409, "ASK_CLOSED")
        val closed = runCatching {
            ask.submitRating(UUID(3, 1), AskRateRequestDto(UUID.randomUUID().toString(), AskRatingDto.SATISFIED))
        }.exceptionOrNull()
        assertEquals(AppError.AskClosed, (closed as com.kelin.app.core.error.ApiRequestException).error)
        failed(409, "IDEMPOTENCY_CONFLICT")
        val conflict = runCatching { ask.submitQuestion(request.copy(text = "另一句")) }.exceptionOrNull()
        assertEquals(AppError.IdempotencyConflict, (conflict as com.kelin.app.core.error.ApiRequestException).error)
        enqueue("""{"items":[],"next_cursor":null,"has_more":false}""")
        assertTrue(ask.listQuestions(AskHistoryFilter.RATED, null).items.isEmpty())
        assertEquals("/api/v1/ask/questions?view=rated", requests.last().second)
        assertTrue(requests.none { it.second.contains("/v3/") })
    }

    @Test
    fun aResponseAfterSwitchingAccountsIsNotDelivered() = runTest {
        val sent = CompletableDeferred<Unit>()
        val release = java.util.concurrent.CountDownLatch(1)
        val client = KelinApiClient(server.url("/").toUri(), AccessTokenProvider { "craft-token" }, OkHttpClient.Builder()
            .addInterceptor { chain ->
                sent.complete(Unit)
                check(release.await(5, TimeUnit.SECONDS))
                chain.proceed(chain.request())
            }.build())
        val craft = startup.craft(owner(), client)
        enqueue(page(null))
        val request = async { runCatching { craft.listSkills(null) } }
        sent.await()
        try {
            startup.open(UUID(9, 9))
        } finally {
            release.countDown()
        }
        assertTrue(request.await().exceptionOrNull() is kotlinx.coroutines.CancellationException)
    }

    private suspend fun owner() = (startup.open(UUID(1, 1)) as BootstrapDestination.Room).owner

    private fun client(requests: MutableList<Triple<String, String, String>>) = KelinApiClient(
        server.url("/").toUri(), AccessTokenProvider { "craft-token" },
        OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            check(request.header("Authorization") == "Bearer craft-token")
            requests += Triple(request.method, request.url.encodedPath + request.url.encodedQuery.orEmpty().let {
                if (it.isEmpty()) "" else "?$it"
            }, Buffer().also { request.body?.writeTo(it) }.readUtf8())
            chain.proceed(request)
        }.build(),
    )

    private fun enqueue(data: String) {
        server.enqueue(MockResponse().setBody(
            """{"ok":true,"data":$data,"error":null,"request_id":"r","server_time":"2026-11-03T02:00:00Z"}""",
        ))
    }

    private fun failed(status: Int, code: String) {
        server.enqueue(MockResponse().setResponseCode(status).setBody(
            """{"ok":false,"data":null,"error":{"code":"$code","message":"hidden"},"request_id":"r","server_time":"2026-11-03T02:00:00Z"}""",
        ))
    }

    private fun page(cursor: String?, id: UUID? = null): String {
        val item = if (id == null) "" else skillSummary(id)
        val next = if (cursor == null) "null" else KelinJson.api.encodeToString(kotlinx.serialization.serializer<String>(), cursor)
        return """{"total_points":0,"items":[${item}],"next_cursor":$next,"has_more":${cursor != null}}"""
    }

    private fun skill(id: UUID) = skillSummary(id).dropLast(1) +
        ""","keywords":["水温"],"description":"先烧水。","reference_links":[]}"""

    private fun skillSummary(id: UUID) =
        """{"id":"$id","title":"泡茶","visibility":"public","points":0,"rank_name":null,"points_to_next":1,"at_max_rank":false,"updated_at":"2026-11-03T02:00:00Z"}"""

    private fun deleted() = """{"id":"$skill","deleted":true}"""
}
