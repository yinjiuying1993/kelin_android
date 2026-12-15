package com.kelin.app.feature.craft

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.core.error.CraftWriteInvalidField
import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asReader
import com.kelin.app.data.craft.CraftService
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.dto.CraftDeleteRequestDto
import com.kelin.app.data.network.dto.CraftSelfTestTurnRequestDto
import com.kelin.app.data.network.dto.CraftSkillWriteRequestDto
import com.kelin.app.data.network.dto.CraftVisibilityRequestDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.data.v3.V3ClientIdStore
import com.kelin.app.domain.model.BootstrapSnapshot
import com.kelin.app.domain.model.CraftCreateDraft
import com.kelin.app.domain.model.CraftDeleted
import com.kelin.app.domain.model.CraftRedeemStatus
import com.kelin.app.domain.model.CraftSelfTestSession
import com.kelin.app.domain.model.CraftSkillDetail
import com.kelin.app.domain.model.CraftSkillPage
import com.kelin.app.domain.model.CraftSkillSummary
import com.kelin.app.domain.rules.CraftPresentationRules
import com.kelin.app.domain.rules.CraftSelfTestRules
import com.kelin.app.domain.rules.V3GatedListState
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

class CraftParityTest {
    private val json = KelinJson.api
    private val envelopeSerializer =
        ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())
    private val account = UUID.fromString("00000000-0000-4000-8000-0000000000a1")
    private val craftId = UUID.fromString("40000000-0000-4000-8000-0000000000c1")

    @Test
    fun lastTaughtLabelMatchesIosRelativeAndAbsoluteFormatting() {
        val zone = ZoneOffset.UTC
        val now = Instant.parse("2026-11-10T12:00:00Z")
        assertEquals("刚刚", CraftPresentationRules.lastTaughtLabel("2026-11-10T11:59:30Z", now, zone))
        assertEquals("15 分钟前", CraftPresentationRules.lastTaughtLabel("2026-11-10T11:45:00Z", now, zone))
        assertEquals("09:30", CraftPresentationRules.lastTaughtLabel("2026-11-10T09:30:00Z", now, zone))
        assertEquals("昨天 21:40", CraftPresentationRules.lastTaughtLabel("2026-11-09T21:40:00Z", now, zone))
        assertEquals("3 天前", CraftPresentationRules.lastTaughtLabel("2026-11-07T08:00:00Z", now, zone))
        assertEquals("2026/10/20", CraftPresentationRules.lastTaughtLabel("2026-10-20T08:00:00Z", now, zone))
        assertEquals("昨天", CraftPresentationRules.lastTaughtLabel("昨天", now, zone))
    }

    @Test
    fun detailPresentationAndSelfTestContextMatchIosParity() {
        val summary = CraftSkillSummary(
            id = craftId,
            title = "辨认雨夜的光",
            isPublic = true,
            points = 420,
            rankName = "上手匠人",
            pointsToNext = 80,
            atMaxRank = false,
            updatedAt = "2026-11-09T21:40:00Z",
        )
        assertEquals("40000000", CraftDetailPresentation.skillCode(craftId))
        assertEquals(500, CraftDetailPresentation.nextRankPoints(summary))
        assertEquals(0.84f, CraftDetailPresentation.rankProgress(summary), 0.001f)
        assertEquals("下阶段：下一阶 (差 80)", CraftDetailPresentation.nextRankBadge(summary))
        assertEquals(
            "notes.kelin.internal",
            CraftDetailPresentation.referenceHost("https://notes.kelin.internal/rain_light_guide"),
        )

        val maxRank = summary.copy(atMaxRank = true, pointsToNext = null, rankName = "镇场宗师")
        assertEquals(1f, CraftDetailPresentation.rankProgress(maxRank), 0.001f)
        assertEquals("已满阶", CraftDetailPresentation.nextRankBadge(maxRank))

        val context = CraftSelfTestContext.fromDraft(
            draft = CraftCreateDraft(
                title = "泡茶",
                keywords = "水温\n出汤\n茶气\n回甘",
                description = "  第一道注水后三十秒内出汤  ",
                referenceLinks = "",
            ),
            spiritName = "雾生",
        )
        assertNull(context.craftId)
        assertEquals(4, context.keywordCount)
        assertEquals(12, context.descriptionCharCount)
        assertEquals("默认公开", context.visibilityLabel)
        assertEquals(listOf("水温", "出汤", "茶气"), context.quickPrompts)
    }

    @Test
    fun liveApiRequestExceptionsAreHandledByAllCraftModels() = runTest {
        val session = store("fixtures/bootstrap/just_created.json").asReader()
        val ids = V3ClientIdStore()
        var listAttempts = 0
        var createAttempts = 0
        var patchAttempts = 0
        val service = object : CraftService {
            override suspend fun listSkills(cursor: String?): CraftSkillPage {
                listAttempts += 1
                throw ApiRequestException(AppError.InvalidCursor)
            }

            override suspend fun createSkill(
                clientId: UUID,
                title: String,
                keywords: List<String>,
                description: String,
                referenceLinks: List<String>,
            ): CraftSkillDetail {
                createAttempts += 1
                if (createAttempts == 1) throw ApiRequestException(AppError.IdempotencyInProgress)
                throw ApiRequestException(AppError.InvalidInput(field = "keywords"))
            }

            override suspend fun fetchSkill(craftId: UUID): CraftSkillDetail {
                throw ApiRequestException(AppError.NotFound)
            }

            override suspend fun updateSkill(craftId: UUID, body: CraftSkillWriteRequestDto): CraftSkillDetail {
                patchAttempts += 1
                throw ApiRequestException(AppError.Conflict)
            }

            override suspend fun setVisibility(craftId: UUID, body: CraftVisibilityRequestDto): CraftSkillDetail {
                throw ApiRequestException(AppError.RateLimited)
            }

            override suspend fun deleteSkill(craftId: UUID, body: CraftDeleteRequestDto): CraftDeleted {
                throw ApiRequestException(AppError.NotFound)
            }

            override suspend fun startSelfTest(craftId: UUID): CraftSelfTestSession {
                throw ApiRequestException(AppError.NotFound)
            }

            override suspend fun sendSelfTestTurn(body: CraftSelfTestTurnRequestDto): String {
                throw ApiRequestException(AppError.NotFound)
            }

            override suspend fun fetchRedeemStatus(): CraftRedeemStatus {
                throw ApiRequestException(AppError.NetworkUnavailable)
            }
        }

        val feature = CraftFeatureModel(session, service, clientIds = ids, accountUserId = account)
        feature.refresh()
        assertEquals(2, listAttempts)
        assertEquals(AppError.InvalidCursor, feature.loadError)
        assertEquals(V3GatedListState.FAILED, feature.listState)

        val created = feature.create(CraftCreateDraft("泡茶", "水温", "先烧水。", ""))
        assertNull(created)
        assertEquals(2, createAttempts)
        assertEquals(CraftWriteInvalidField.KEYWORDS, feature.highlightedField)

        val detail = CraftSkillDetailModel(craftId, session, service, clientIds = ids, accountUserId = account)
        detail.load()
        assertEquals(AppError.NotFound, detail.loadError)
        assertNull(detail.save(CraftCreateDraft("泡茶", "水温", "先烧水。", "")))
        assertEquals(1, patchAttempts)
        assertEquals(AppError.Conflict, detail.mutationError)
        assertNull(detail.setPublic(false))
        assertEquals(AppError.RateLimited, detail.mutationError)
        assertFalse(detail.delete { })
        assertEquals(AppError.NotFound, detail.mutationError)

        val selfTest = CraftSelfTestModel(craftId, session, service)
        selfTest.begin()
        assertTrue(selfTest.inputDisabled)
        assertEquals(CraftSelfTestRules.TICKET_EXPIRED, selfTest.statusMessage)

        val redeem = CraftRedeemModel(session, service)
        redeem.load()
        assertEquals(AppError.NetworkUnavailable, redeem.loadError)
    }

    private fun store(path: String): SessionStore = SessionStore().also { it.replace(load(path)) }

    private fun load(path: String): BootstrapSnapshot {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        val raw = stream.bufferedReader().use { it.readText() }
        return BootstrapMapper.toDomain(json.decodeFromString(envelopeSerializer, raw))
    }
}
