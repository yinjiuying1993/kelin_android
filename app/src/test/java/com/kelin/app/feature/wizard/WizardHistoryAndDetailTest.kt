package com.kelin.app.feature.wizard

import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.dto.WizardReadingKindDto
import com.kelin.app.data.network.dto.WizardTarotRequestDto
import com.kelin.app.data.wizard.FakeWizardService
import com.kelin.app.data.wizard.LiveWizardService
import com.kelin.app.data.wizard.WizardService
import com.kelin.app.debug.WizardFixtureApi
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.model.WizardReadingListItem
import com.kelin.app.domain.model.WizardReadingPage
import com.kelin.app.domain.model.WizardRequestException
import com.kelin.app.domain.rules.WizardCalendar
import com.kelin.app.domain.rules.WizardGender
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class WizardHistoryAndDetailTest {
    @Test
    fun paginationSendsTheOpaqueCursorAndOpeningAHistoryItemOnlyReads() = runTest {
        val calls = mutableListOf<Triple<String, String, String?>>()
        val api = WizardFixtureApi(pageSize = 1).client(OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            calls += Triple(request.method, request.url.encodedPath, request.url.queryParameter("cursor"))
            chain.proceed(request)
        }.build())
        val service = LiveWizardService(api)
        val older = service.submitTarot(request("先写入"))
        val newer = service.submitTarot(request("后写入"))
        val model = WizardHistoryModel(service, WizardKind.TAROT)
        model.refresh()
        assertEquals(listOf(newer.id), model.items.map { it.id })
        val cursor = model.state.value.nextCursor
        assertEquals("fixture+tarot/1 &=页", cursor)
        model.loadMore()
        assertEquals(cursor, calls.last().third)
        assertEquals(listOf(newer.id, older.id), model.items.map { it.id })
        assertFalse(model.hasMore)

        calls.clear()
        val detail = WizardDetailModel(service)
        detail.openListed(model.items.last())
        assertEquals(older.id, detail.tarot?.id)
        assertEquals(listOf(Triple("GET", "/api/v1/wizard/readings/${older.id}", null)), calls)
    }

    @Test
    fun failedNextPageKeepsRowsAndRetryUsesTheSameCursorWithoutDuplicatingRows() = runTest {
        val first = row(WizardKind.TAROT, 1)
        val next = row(WizardKind.TAROT, 2)
        val cursor = " opaque +/? "
        val queries = mutableListOf<String?>()
        val service = object : WizardService by FakeWizardService() {
            override suspend fun list(kind: WizardReadingKindDto, cursor: String?, limit: Int): WizardReadingPage {
                queries += cursor
                return when (queries.size) {
                    1 -> page(first, cursor = " opaque +/? ")
                    2 -> throw WizardRequestException(AppError.NetworkUnavailable)
                    else -> page(first, next, row(WizardKind.PEACH, 3), cursor = cursor)
                }
            }
        }
        val history = WizardHistoryModel(service, WizardKind.TAROT)
        history.refresh()
        history.loadMore()
        assertEquals(listOf(first), history.items)
        assertEquals(AppError.NetworkUnavailable, history.loadError)
        history.loadMore() // Scroll callbacks cannot spin on a failed page.
        assertEquals(2, queries.size)
        history.retry()
        assertEquals(listOf(null, cursor, cursor), queries)
        assertEquals(listOf(first, next), history.items)
        assertFalse(history.hasMore) // The response repeated an already used cursor.
        assertNull(history.loadError)
    }

    @Test
    fun aPreviousKindsLatePageCannotChangeTheCurrentRowsOrCursor() = runTest {
        val requested = CompletableDeferred<Unit>()
        val complete = CompletableDeferred<Unit>()
        val tarot = row(WizardKind.TAROT, 1)
        val peach = row(WizardKind.PEACH, 2)
        val service = object : WizardService by FakeWizardService() {
            override suspend fun list(kind: WizardReadingKindDto, cursor: String?, limit: Int): WizardReadingPage =
                if (kind == WizardReadingKindDto.PEACH_BLOSSOM) {
                    assertNull(cursor)
                    page(peach, cursor = "peach")
                } else if (cursor == null) {
                    page(tarot, cursor = "tarot")
                } else {
                    requested.complete(Unit)
                    complete.await()
                    page(row(WizardKind.TAROT, 3), cursor = "next-tarot")
                }
        }
        val history = WizardHistoryModel(service, WizardKind.TAROT)
        history.refresh()
        val oldPage = launch { history.loadMore() }
        requested.await()
        assertTrue(history.state.value.isLoading)
        history.switchKind(WizardKind.PEACH)
        complete.complete(Unit)
        oldPage.join()
        assertEquals(listOf(peach), history.items)
        assertEquals("peach", history.state.value.nextCursor)
        assertFalse(history.state.value.isLoading)
    }

    @Test
    fun aLateDetailDoesNotReplaceTheSelectedRecord() = runTest {
        val fixture = LiveWizardService(WizardFixtureApi().client())
        val previous = fixture.submitTarot(request("旧问题"))
        val selected = fixture.submitTarot(request("新问题"))
        val started = CompletableDeferred<Unit>()
        val complete = CompletableDeferred<Unit>()
        val service = object : WizardService by fixture {
            override suspend fun tarotDetail(id: UUID) = if (id == previous.id) {
                started.complete(Unit)
                complete.await()
                previous
            } else selected
        }
        val model = WizardDetailModel(service)
        val oldDetail = launch { model.open(WizardKind.TAROT, previous.id) }
        started.await()
        model.open(WizardKind.TAROT, selected.id)
        complete.complete(Unit)
        oldDetail.join()
        assertEquals(selected.id, model.tarot?.id)
        assertNull(model.loadError)
    }

    @Test
    fun peachAndZiweiKeepSeparateBirthDraftsAcrossEntryVisits() {
        val drafts = WizardDrafts()
        val peach = drafts.birth(WizardKind.PEACH)
        peach.yearText = "1998"
        peach.calendar = WizardCalendar.SOLAR
        peach.gender = WizardGender.FEMALE
        val ziwei = drafts.birth(WizardKind.ZIWEI)
        assertEquals("", ziwei.yearText)
        assertNull(ziwei.calendar)
        assertNull(ziwei.gender)
        ziwei.yearText = "2001"
        assertEquals("1998", drafts.birth(WizardKind.PEACH).yearText)
        assertEquals("2001", drafts.birth(WizardKind.ZIWEI).yearText)
    }

    private fun request(question: String) = WizardTarotRequestDto(UUID.randomUUID().toString(), question)

    private fun row(kind: WizardKind, id: Long) =
        WizardReadingListItem(UUID(1, id), kind, "2026-11-19T00:00:00Z", "记录 $id")

    private fun page(vararg rows: WizardReadingListItem, cursor: String? = null) =
        WizardReadingPage(rows.toList(), cursor, cursor != null)
}
