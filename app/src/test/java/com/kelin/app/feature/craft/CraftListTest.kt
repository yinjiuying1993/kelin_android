package com.kelin.app.feature.craft

import com.kelin.app.core.error.AppError
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asReader
import com.kelin.app.data.craft.CraftMapper
import com.kelin.app.data.craft.CraftPaths
import com.kelin.app.data.craft.FakeCraftService
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.dto.CraftRankNameDto
import com.kelin.app.data.network.dto.CraftSkillPageDto
import com.kelin.app.data.network.dto.CraftSkillSummaryDto
import com.kelin.app.data.network.dto.CraftVisibilityDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.domain.model.BootstrapSnapshot
import com.kelin.app.domain.model.CraftSkillPage
import com.kelin.app.domain.model.CraftSkillSummary
import com.kelin.app.domain.rules.CraftPresentationRules
import com.kelin.app.domain.rules.V3GatedListState
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class CraftListTest {
    private val json = KelinJson.api
    private val envelopeSerializer =
        ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())
    private val pageSerializer =
        ApiEnvelopeDto.serializer(CraftSkillPageDto.serializer())
    private val lamp = UUID.fromString("40000000-0000-4000-8000-0000000000c1")
    private val night = UUID.fromString("40000000-0000-4000-8000-0000000000c2")

    @Test
    fun redeemGapUsesTheAccountTotal() {
        assertEquals(1000, CraftPresentationRules.redeemGap(0))
        assertEquals(680, CraftPresentationRules.redeemGap(320))
        assertEquals(0, CraftPresentationRules.redeemGap(1000))
        assertEquals(0, CraftPresentationRules.redeemGap(1200))
        assertEquals(0, CraftPresentationRules.treasury(1512).redeemGap)
    }

    @Test
    fun mappedPageKeepsRankAndDoesNotUsePointsToNextAsTheGap() {
        val fixture = json.decodeFromString(
            pageSerializer,
            readResource("fixtures/craft/skill_page.json"),
        )
        val page = CraftMapper.toDomain(requireNotNull(fixture.data))
        assertEquals(1512, page.totalPoints)
        assertEquals(0, CraftPresentationRules.treasury(page.totalPoints).redeemGap)
        assertEquals(88, page.skills[0].pointsToNext)
        assertEquals("门边学徒", page.skills[0].rankName)
        assertFalse(page.skills[0].isPublic)
        assertNull(page.skills[1].pointsToNext)
        assertEquals("镇场宗师", page.skills[1].rankName)
        assertTrue(page.skills[1].atMaxRank)
        assertTrue(
            CraftPresentationRules.treasury(page.totalPoints).redeemGap != page.skills[0].pointsToNext,
        )

        val small = CraftMapper.toDomain(
            CraftSkillPageDto(
                totalPoints = 50,
                items = listOf(
                    CraftSkillSummaryDto(
                        id = lamp.toString(),
                        title = "泡茶",
                        visibility = CraftVisibilityDto.PUBLIC,
                        points = 120,
                        rankName = CraftRankNameDto.HELPER,
                        pointsToNext = 180,
                        atMaxRank = false,
                        updatedAt = "2026-11-03T02:00:00Z",
                    ),
                ),
                nextCursor = "abc",
                hasMore = true,
            ),
        )
        assertEquals(950, CraftPresentationRules.treasury(small.totalPoints).redeemGap)
        assertEquals(180, small.skills.single().pointsToNext)
        assertEquals("abc", small.nextCursor)
        assertEquals(CraftPaths.skills("abc"), "/craft/skills?cursor=abc")
        assertEquals(CraftPaths.skills(null), "/craft/skills")
    }

    @Test
    fun noSpiritDoesNotRequestTheList() = runTest {
        val service = FakeCraftService()
        val model = CraftFeatureModel(
            session = store("fixtures/bootstrap/no_spirit.json").asReader(),
            craftService = service,
        )
        model.refresh()
        assertTrue(service.cursors.isEmpty())
        assertEquals(V3GatedListState.SPIRIT_REQUIRED, model.listState)
        assertEquals(0, model.treasury.points)
        assertEquals(1000, model.treasury.redeemGap)
        assertTrue(model.skills.isEmpty())
    }

    @Test
    fun emptyPageIsEmptyAndALaterPageKeepsTheServerTotal() = runTest {
        val service = FakeCraftService()
        service.enqueue(
            CraftSkillPage(
                totalPoints = 0,
                skills = emptyList(),
                nextCursor = null,
                hasMore = false,
            ),
        )
        val session = store("fixtures/bootstrap/just_created.json")
        val model = CraftFeatureModel(
            session = session.asReader(),
            craftService = service,
        )
        model.refresh()
        assertEquals(listOf<String?>(null), service.cursors)
        assertEquals(V3GatedListState.EMPTY, model.listState)
        assertEquals(1000, model.treasury.redeemGap)

        service.enqueue(page(total = 50, cursor = "page-2", skill = skill(lamp, "看灯", 12, 88)))
        service.enqueue(page(total = 50, cursor = null, skill = skill(night, "守夜", 20, 80)))
        model.refresh()
        model.loadMore()
        assertEquals(listOf(null, "page-2"), service.cursors.drop(1))
        assertEquals(2, model.skills.size)
        assertEquals(50, model.totalPoints)
        assertEquals(950, model.treasury.redeemGap)
        assertEquals(1, session.snapshotVersion)
    }

    @Test
    fun invalidCursorRetriesOnceFromTheStart() = runTest {
        val service = FakeCraftService()
        service.failWith = AppError.InvalidCursor
        val model = CraftFeatureModel(
            session = store("fixtures/bootstrap/just_created.json").asReader(),
            craftService = service,
        )
        model.refresh()
        assertEquals(listOf<String?>(null, null), service.cursors)
        assertEquals(AppError.InvalidCursor, model.loadError)
        assertEquals("从最新一页重新看。", ErrorCopy.app(requireNotNull(model.loadError)).message)
        assertTrue(model.skills.isEmpty())
        assertEquals(0, model.treasury.points)
        assertEquals(V3GatedListState.FAILED, model.listState)
        assertFalse(model.isLoading)
    }

    @Test
    fun badPageCursorIsDroppedBeforeTheRetry() = runTest {
        val service = FakeCraftService()
        service.enqueue(page(total = 50, cursor = "stale-cursor", skill = skill(lamp, "看灯", 12, 88)))
        val model = CraftFeatureModel(
            session = store("fixtures/bootstrap/just_created.json").asReader(),
            craftService = service,
        )
        model.refresh()
        service.failWith = AppError.InvalidCursor
        model.loadMore()
        assertEquals(listOf(null, "stale-cursor", null), service.cursors)
        assertEquals(AppError.InvalidCursor, model.loadError)
        assertNull(model.nextCursor)
        assertEquals(lamp, model.skills.single().id)
    }

    @Test
    fun notFoundWithASpiritIsAFailureNotAnEmptyList() = runTest {
        val service = FakeCraftService()
        service.failWith = AppError.NotFound
        val model = CraftFeatureModel(
            session = store("fixtures/bootstrap/just_created.json").asReader(),
            craftService = service,
        )
        model.refresh()
        assertEquals(V3GatedListState.FAILED, model.listState)
        assertEquals(AppError.NotFound, model.loadError)
        assertTrue(model.skills.isEmpty())
        assertEquals(0, model.totalPoints)
    }

    private fun page(total: Int, cursor: String?, skill: CraftSkillSummary) = CraftSkillPage(
        totalPoints = total,
        skills = listOf(skill),
        nextCursor = cursor,
        hasMore = cursor != null,
    )

    private fun skill(id: UUID, title: String, points: Int, pointsToNext: Int) = CraftSkillSummary(
        id = id,
        title = title,
        isPublic = false,
        points = points,
        rankName = "门边学徒",
        pointsToNext = pointsToNext,
        atMaxRank = false,
        updatedAt = "2026-11-04T00:00:00Z",
    )

    private fun store(path: String): SessionStore = SessionStore().also { it.replace(load(path)) }

    private fun load(path: String): BootstrapSnapshot {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        val raw = stream.bufferedReader().use { it.readText() }
        return BootstrapMapper.toDomain(json.decodeFromString(envelopeSerializer, raw))
    }

    private fun readResource(path: String): String {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return stream.bufferedReader().use { it.readText() }
    }
}
