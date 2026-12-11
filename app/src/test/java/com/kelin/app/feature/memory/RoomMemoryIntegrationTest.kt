package com.kelin.app.feature.memory

import com.kelin.app.core.session.BootstrapSession
import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asReader
import com.kelin.app.data.bootstrap.BootstrapCoordinator
import com.kelin.app.data.local.InMemoryBootstrapLocalStore
import com.kelin.app.data.memory.FakeMemoryService
import com.kelin.app.data.memory.HttpMemoryService
import com.kelin.app.data.network.AccessTokenProvider
import com.kelin.app.data.network.KelinApiClient
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.dto.MemoryPageDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.data.network.mapper.MemoryFeedSettingsMapper
import com.kelin.app.domain.model.MemoryConfirm
import com.kelin.app.domain.model.MemoryFilter
import com.kelin.app.domain.model.MemoryMutationError
import com.kelin.app.feature.launch.BootstrapDestination
import com.kelin.app.feature.launch.BootstrapStartup
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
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

class RoomMemoryIntegrationTest {
    private val store = SessionStore()
    private val account = UUID(1, 1)
    private lateinit var startup: BootstrapStartup
    private lateinit var server: MockWebServer
    private lateinit var http: HttpMemoryService

    @Before
    fun setup() {
        server = MockWebServer().apply { start() }
        http = HttpMemoryService(KelinApiClient(server.url("/").toUri(), AccessTokenProvider { "memory-fixture-token" }))
        startup = BootstrapStartup(BootstrapSession(store, InMemoryBootstrapLocalStore(), BootstrapCoordinator()) {
            val dto = KelinJson.api.decodeFromString(
                ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer()), fixture("bootstrap/just_created"),
            )
            BootstrapMapper.toDomain(dto)
        })
    }

    @After
    fun stop() = server.shutdown()

    @Test
    fun correctionAndDeletePreserveRowsOnFailureAndOnlyApplyConfirmedPatches() = runBlocking {
        val model = model()
        enqueue("memories/list/page_first")
        model.reload()
        val row = model.items.first()
        assertEquals("/api/v1/memories?filter=all&limit=30", recorded().path)
        model.select(row.id)
        model.confirm = MemoryConfirm.CORRECT
        model.correctionDraft = "请叫我阿年"
        failed()
        model.submitCorrect()
        val first = recorded()
        assertEquals("PATCH", first.method)
        assertEquals("/api/v1/memories/${row.id}", first.path)
        assertEquals("Bearer memory-fixture-token", first.getHeader("Authorization"))
        assertEquals(row, model.selectedDetail?.memory)
        assertEquals("请叫我阿年", model.correctionDraft)
        assertEquals(MemoryConfirm.CORRECT, model.confirm)
        assertFalse(model.lastDiagnosticLog.orEmpty().contains(row.summary))
        assertFalse(model.lastDiagnosticLog.orEmpty().contains(model.correctionDraft))
        assertEquals(1, store.snapshotVersion)

        enqueue("memories/mutations/patch_correct_success")
        model.submitCorrect()
        assertEquals(first.body.readUtf8(), recorded().body.readUtf8())
        assertEquals("请叫我阿年", store.snapshot?.latestMemories?.single()?.summary)
        assertEquals("请叫我阿年", model.selectedDetail?.memory?.summary)
        assertEquals(9, store.snapshotVersion)

        model.confirm = MemoryConfirm.DELETE
        failed()
        model.submitDelete()
        val failedDelete = recorded().body.readUtf8()
        assertEquals(row.id, model.selectedDetail?.id)
        assertEquals(MemoryConfirm.DELETE, model.confirm)
        assertTrue(model.items.any { it.id == row.id })
        enqueue("memories/mutations/delete_success")
        model.submitDelete()
        val delete = recorded()
        assertEquals("DELETE", delete.method)
        assertEquals(failedDelete, delete.body.readUtf8())
        assertNull(model.selectedDetail)
        assertFalse(model.items.any { it.id == row.id })
        assertTrue(store.snapshot?.latestMemories.orEmpty().isEmpty())
    }

    @Test
    fun sealingAndConfirmedClearUseAuthoritativeEffectsAndConfirmationBody() = runBlocking {
        val model = model()
        enqueue("memories/list/page_first")
        model.reload()
        recorded()
        val row = model.items.first()
        model.select(row.id)
        model.confirm = MemoryConfirm.SEAL
        failed()
        model.submitSeal()
        val initialSeal = recorded().body.readUtf8()
        assertEquals(MemoryConfirm.SEAL, model.confirm)
        assertEquals(row, model.selectedDetail?.memory)
        val sealed = fixture("memories/mutations/patch_correct_success").replace("\"active\"", "\"sealed\"")
        server.enqueue(MockResponse().setBody(sealed))
        model.submitSeal()
        val request = recorded()
        assertEquals("PATCH", request.method)
        val sealBody = request.body.readUtf8()
        assertEquals(initialSeal, sealBody)
        assertEquals("seal", readBody(sealBody).getValue("action").jsonPrimitive.content)
        assertTrue(model.items.none { it.id == row.id })
        assertNull(model.selectedDetail)

        model.confirm = MemoryConfirm.CLEAR_ALL
        failed()
        model.submitClearAll()
        val initial = recorded().body.readUtf8()
        assertEquals(MemoryConfirm.CLEAR_ALL, model.confirm)
        assertTrue(model.items.isNotEmpty())
        enqueue("memories/mutations/clear_success")
        model.submitClearAll()
        val clear = recorded()
        assertEquals("/api/v1/memories", clear.path)
        assertEquals("DELETE", clear.method)
        val confirmed = clear.body.readUtf8()
        assertEquals(initial, confirmed)
        assertEquals("CLEAR_ALL_MEMORIES", readBody(confirmed).getValue("confirm").jsonPrimitive.content)
        assertTrue(model.items.isEmpty())
        assertFalse(model.hasMore)
        assertNull(model.nextCursor)
        assertNull(model.confirm)
    }

    @Test
    fun opaqueCursorAndExpiredPageNeverLeakToAnotherFilter() = runBlocking {
        val model = model()
        val opaque = " cursor+/ &=上海 "
        server.enqueue(MockResponse().setBody(fixture("memories/list/page_first").replace("kelin.mem.v1.a", opaque)))
        model.reload()
        recorded()
        val first = model.items
        enqueue("memories/list/invalid_or_expired_cursor", status = 400)
        model.loadMore()
        assertEquals(opaque, recorded().requestUrl?.queryParameter("cursor"))
        assertEquals(first, model.items)
        assertEquals(MemoryMutationError.InvalidCursor, model.loadError)
        assertNull(model.nextCursor)
        enqueue("memories/list/page_empty")
        model.setFilter(MemoryFilter.RELATIONSHIP)
        val fresh = recorded()
        assertEquals("relationship", fresh.requestUrl?.queryParameter("filter"))
        assertNull(fresh.requestUrl?.queryParameter("cursor"))
        assertTrue(model.items.isEmpty())
        assertNull(model.loadError)
    }

    @Test
    fun latePageDoesNotClobberTheNewFilterOrItsCursor() = runTest {
        val firstPage = page("memories/list/page_first")
        val older = page("memories/list/page_last")
        val started = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        val calls = mutableListOf<Pair<MemoryFilter, String?>>()
        val emotion = firstPage.items.single { it.type.name == "EMOTION" }
        val fake = FakeMemoryService(listHandler = { filter, cursor, _ ->
            calls += filter to cursor
            when {
                filter == MemoryFilter.ALL && cursor == null -> firstPage
                filter == MemoryFilter.ALL -> {
                    started.complete(Unit)
                    finish.await()
                    older
                }
                cursor == null -> firstPage.copy(items = listOf(emotion), nextCursor = "emotion-next")
                else -> older.copy(items = emptyList())
            }
        })
        val model = MemoryFeatureModel(store.asReader(), fake)
        model.reload()
        val slow = launch { model.loadMore() }
        started.await()
        model.setFilter(MemoryFilter.EMOTION)
        finish.complete(Unit)
        slow.join()

        assertEquals(listOf(emotion), model.items)
        assertEquals("emotion-next", model.nextCursor)
        model.loadMore()
        assertEquals(MemoryFilter.EMOTION to "emotion-next", calls.last())
        assertEquals(listOf(emotion), model.items)
    }

    @Test
    fun latePageCannotRestoreRowsAfterClear() = runTest {
        val firstPage = page("memories/list/page_first")
        val started = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        val fake = FakeMemoryService(listHandler = { _, cursor, _ ->
            if (cursor != null) {
                started.complete(Unit)
                finish.await()
            }
            firstPage
        })
        val model = MemoryFeatureModel(store.asReader(), fake)
        model.reload()
        val slow = launch { model.loadMore() }
        started.await()
        model.submitClearAll()
        finish.complete(Unit)
        slow.join()

        assertTrue(model.items.isEmpty())
        assertFalse(model.hasMore)
        assertFalse(model.isLoading)
        assertNull(model.nextCursor)
    }

    private suspend fun model(): MemoryFeatureModel =
        startup.memories((startup.open(account) as BootstrapDestination.Room).owner, http)

    private fun page(path: String) = MemoryFeedSettingsMapper.toDomain(requireNotNull(
        KelinJson.api.decodeFromString(ApiEnvelopeDto.serializer(MemoryPageDto.serializer()), fixture(path)).data,
    ))

    private fun readBody(body: String) = KelinJson.api.parseToJsonElement(body).jsonObject
    private fun failed() {
        server.enqueue(MockResponse().setResponseCode(503).setBody(
            """{"ok":false,"error":{"code":"DEPENDENCY_UNAVAILABLE","message":"hidden"},"request_id":"r1","server_time":"2026-09-10T08:00:02Z"}""",
        ))
    }
    private fun enqueue(path: String, status: Int = 200) {
        server.enqueue(MockResponse().setResponseCode(status).setBody(fixture(path)))
    }
    private fun recorded() = checkNotNull(server.takeRequest(2, TimeUnit.SECONDS))
    private fun fixture(path: String): String =
        checkNotNull(javaClass.getResourceAsStream("/fixtures/$path.json")).bufferedReader().use { it.readText() }
}
