package com.kelin.app.feature.ask

import com.kelin.app.core.error.AppError
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asReader
import com.kelin.app.data.ask.AskMapper
import com.kelin.app.data.ask.AskPaths
import com.kelin.app.data.ask.FakeAskService
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.AskQuestionPageDto
import com.kelin.app.data.network.dto.AskRecentDto
import com.kelin.app.data.network.dto.AskViewDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.domain.model.AskHistoryFilter
import com.kelin.app.domain.model.AskQuestionPage
import com.kelin.app.domain.model.AskQuestionSummary
import com.kelin.app.domain.model.BootstrapSnapshot
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class AskHistoryTest {
    private val json = KelinJson.api

    @Test
    fun recentPathHasNoCursorAndListItemsHaveNoTurns() {
        assertEquals("/ask/questions/recent", AskPaths.RECENT)
        assertFalse(AskPaths.RECENT.contains("cursor"))
        assertFalse(AskPaths.RECENT.endsWith("/recent/recent"))
        assertEquals("/ask/questions?view=unrated", AskPaths.questions(AskViewDto.UNRATED))
        assertEquals(
            "/ask/questions?view=rated&cursor=abc",
            AskPaths.questions(AskViewDto.RATED, "abc"),
        )

        val page = json.decodeFromString(
            ApiEnvelopeDto.serializer(AskQuestionPageDto.serializer()),
            read("fixtures/ask/question_page.json"),
        )
        val item = AskMapper.toDomain(requireNotNull(page.data)).items.single()
        assertEquals("灯还亮吗", item.question)
        assertNull(item.rankName)
        assertNull(item.rating)
        assertFalse(item.rated)

        val withTurns = read("fixtures/ask/question_page.json")
            .replace("\"rated\": false", "\"turns\": [], \"rated\": false")
        assertTrue(
            runCatching {
                json.decodeFromString(
                    ApiEnvelopeDto.serializer(AskQuestionPageDto.serializer()),
                    withTurns,
                )
            }.exceptionOrNull() is SerializationException,
        )
    }

    @Test
    fun recentKeepsServerOrderAndStopsAtThree() {
        val recent = AskMapper.toDomain(
            AskRecentDto(
                items = listOf(summaryDto("乙"), summaryDto("甲"), summaryDto("丙"), summaryDto("丁")),
            ),
        )
        assertEquals(listOf("乙", "甲", "丙"), recent.map { it.question })
    }

    @Test
    fun changingTheFilterDropsTheCursorAndKeepsServerOrder() = runTest {
        val service = FakeAskService()
        val second = UUID.fromString("40000000-0000-4000-8000-0000000000b2")
        val first = UUID.fromString("40000000-0000-4000-8000-0000000000b1")
        service.enqueueList(
            AskQuestionPage(
                items = listOf(row(second, "乙"), row(first, "甲")),
                nextCursor = "page-2",
                hasMore = true,
            ),
        )
        service.enqueueList(
            AskQuestionPage(
                items = listOf(row(first, "甲")),
                nextCursor = null,
                hasMore = false,
            ),
        )
        val session = store("fixtures/bootstrap/just_created.json")
        val model = AskHistoryModel(session.asReader(), service)
        model.refresh()
        model.loadMore()
        assertEquals(listOf(second, first, first), model.items.map { it.id })
        assertEquals(
            listOf(AskViewDto.ALL to null, AskViewDto.ALL to "page-2"),
            service.listCalls,
        )

        model.setFilter(AskHistoryFilter.UNRATED)
        assertEquals(AskViewDto.UNRATED to null, service.listCalls.last())
        assertNull(model.nextCursor)
        assertEquals("/ask/questions?view=unrated", service.lastPath)
        model.setFilter(AskHistoryFilter.UNRATED)
        assertEquals(3, service.listCalls.size)
        assertEquals(1, session.snapshotVersion)
    }

    @Test
    fun invalidCursorReloadsTheFirstPageOnce() = runTest {
        val service = FakeAskService()
        service.listFailure = AppError.InvalidCursor
        val model = AskHistoryModel(
            store("fixtures/bootstrap/just_created.json").asReader(),
            service,
        )
        model.refresh()
        assertEquals(
            listOf(AskViewDto.ALL to null, AskViewDto.ALL to null),
            service.listCalls,
        )
        assertEquals(AppError.InvalidCursor, model.loadError)
        assertEquals("从最新一页重新看。", ErrorCopy.app(requireNotNull(model.loadError)).message)
    }

    @Test
    fun missingSpiritDoesNotRequestRecentOrHistory() = runTest {
        val service = FakeAskService()
        service.recentItems = listOf(row(UUID.randomUUID(), "灯还亮吗"))
        val model = AskHistoryModel(
            store("fixtures/bootstrap/no_spirit.json").asReader(),
            service,
        )
        model.refreshRecent()
        model.refresh()
        assertEquals("还问不了艺", model.statusMessage)
        assertTrue(model.recent.isEmpty())
        assertTrue(service.listCalls.isEmpty())
        assertNull(service.lastPath)
    }

    private fun summaryDto(question: String) =
        com.kelin.app.data.network.dto.AskQuestionSummaryDto(
            id = UUID.randomUUID().toString(),
            question = question,
            spiritName = "雾生",
            official = false,
            rated = false,
            rating = null,
        )

    private fun row(id: UUID, question: String) = AskQuestionSummary(
        id = id,
        question = question,
        spiritName = "雾生",
        spiritId = null,
        official = false,
        rankName = null,
        skillTitle = null,
        rated = false,
        rating = null,
    )

    private fun store(path: String): SessionStore = SessionStore().also { it.replace(load(path)) }

    private fun load(path: String): BootstrapSnapshot {
        val envelope = ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())
        return BootstrapMapper.toDomain(json.decodeFromString(envelope, read(path)))
    }

    private fun read(path: String): String {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return stream.bufferedReader().use { it.readText() }
    }
}
