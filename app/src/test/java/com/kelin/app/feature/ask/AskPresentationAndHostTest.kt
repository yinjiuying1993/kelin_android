package com.kelin.app.feature.ask

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asReader
import com.kelin.app.data.ask.AskService
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.AskRateRequestDto
import com.kelin.app.data.network.dto.AskSubmitRequestDto
import com.kelin.app.data.network.dto.AskTurnRequestDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.data.v3.V3ClientIdStore
import com.kelin.app.domain.model.AskFollowReply
import com.kelin.app.domain.model.AskHistoryFilter
import com.kelin.app.domain.model.AskPublicProfile
import com.kelin.app.domain.model.AskQuestion
import com.kelin.app.domain.model.AskQuestionPage
import com.kelin.app.domain.model.AskQuestionSummary
import com.kelin.app.domain.model.AskRatingResult
import com.kelin.app.domain.model.AskSubmitResult
import com.kelin.app.domain.model.AskTurn
import com.kelin.app.domain.model.AskTurnRole
import com.kelin.app.domain.model.BootstrapSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class AskPresentationAndHostTest {
    private val json = KelinJson.api
    private val accountId = UUID.fromString("00000000-0000-4000-8000-0000000000a1")
    private val questionId = UUID.fromString("40000000-0000-4000-8000-0000000000b1")
    private val spiritId = UUID.fromString("20000000-0000-4000-8000-000000000001")

    @Test
    fun inputClampRespectsCodePointsAndSurrogatePairs() {
        assertFalse(AskPresentation.canSubmitText(""))
        assertFalse(AskPresentation.canSubmitText("   \n\t  "))
        assertTrue(AskPresentation.canSubmitText("  泡茶水温  "))

        val emoji = "\uD83D\uDE00" // 1 code point, 2 UTF-16 chars
        val over = emoji.repeat(505)
        val clamped = AskPresentation.clampInput(over)
        assertEquals(500, AskPresentation.codePointLength(clamped))
        assertEquals(1000, clamped.length)
        assertTrue(AskPresentation.canSubmitText(clamped))
        assertFalse(AskPresentation.canSubmitText(over))
    }

    @Test
    fun cardPresentationMapsSpiritMetaSkillAndRatingStatus() {
        val unrated = AskQuestionSummary(
            id = questionId,
            question = "绿茶用多少度的水",
            spiritName = "雾生",
            spiritId = spiritId,
            official = false,
            rankName = "门边学徒",
            skillTitle = "泡茶",
            rated = false,
            rating = null,
        )
        val unratedCard = AskPresentation.card(unrated)
        assertEquals("雾生 · 门边学徒", unratedCard.spiritMetaLine)
        assertEquals("待评价", unratedCard.statusLabel)
        assertEquals("泡茶", unratedCard.skillTitle)
        assertFalse(unratedCard.isRated)
        assertTrue(unratedCard.canOpenSpiritProfile)

        val officialRated = unrated.copy(
            spiritId = null,
            official = true,
            rankName = null,
            skillTitle = "  ",
            rated = true,
            rating = "非常满意",
        )
        val ratedCard = AskPresentation.card(officialRated)
        assertEquals("雾生 · 官方", ratedCard.spiritMetaLine)
        assertEquals("非常满意", ratedCard.statusLabel)
        assertNull(ratedCard.skillTitle)
        assertTrue(ratedCard.isRated)
        assertFalse(ratedCard.canOpenSpiritProfile)

        assertEquals(
            listOf(AskHistoryFilter.ALL, AskHistoryFilter.RATED, AskHistoryFilter.UNRATED),
            AskPresentation.filterOptions.map { it.filter },
        )
    }

    @Test
    fun hostNavigationRefreshesHomeOnReturnAndClearsStackWhenSpiritIsMissing() {
        var nav = AskHostNavigation()
        assertTrue(nav.isAtRoot)
        assertEquals(0, nav.homeRefreshTick)

        nav = nav.push(AskRoute.AllQuestions)
            .push(AskRoute.QuestionDetail(questionId))
        assertEquals(AskRoute.QuestionDetail(questionId), nav.current)
        assertEquals(0, nav.homeRefreshTick)

        nav = nav.pop()
        assertEquals(AskRoute.AllQuestions, nav.current)
        assertEquals(0, nav.homeRefreshTick)

        nav = nav.pop()
        assertTrue(nav.isAtRoot)
        assertEquals(1, nav.homeRefreshTick)

        val matchedQuestion = sampleQuestion(rated = false)
        nav = nav.push(AskRoute.ComposeQuestion)
            .push(AskRoute.Matching("泡茶水温", attempt = 1))
            .completeMatching(AskRoute.Answer(matchedQuestion))
        assertEquals(listOf(AskRoute.Answer(matchedQuestion)), nav.backStack)

        nav = nav.pop()
        assertTrue(nav.isAtRoot)
        assertEquals(2, nav.homeRefreshTick)

        val blocked = nav.push(AskRoute.AllQuestions).enforceSpiritGate(hasSpirit = false)
        assertTrue(blocked.isAtRoot)
        assertTrue(blocked.push(AskRoute.ComposeQuestion, hasSpirit = false).isAtRoot)
    }

    @Test
    fun modelsSurfaceApiRequestExceptionsFromHttpTransportAndRethrowCancellation() = runTest {
        assertThrows(CancellationException::class.java) {
            CancellationException("cancelled").toAskAppErrorOrRethrow()
        }

        val session = store("fixtures/bootstrap/just_created.json").asReader()
        val ids = V3ClientIdStore()

        val failingService = ApiErrorAskService(
            listError = AppError.InvalidCursor,
            submitError = AppError.ModerationRejected,
            followError = AppError.AskClosed,
            ratingError = AppError.NetworkUnavailable,
            profileError = AppError.NotFound,
            detailQuestion = sampleQuestion(rated = false),
        )

        val history = AskHistoryModel(session, failingService)
        history.refresh()
        assertEquals(2, failingService.listCalls)
        assertEquals(AppError.InvalidCursor, history.loadError)

        val match = AskMatchModel(session, failingService, clientIds = ids, accountUserId = accountId)
        match.submit("测试问题")
        assertNull(match.outcome)
        assertEquals(AppError.ModerationRejected, match.loadError)
        assertNotNull(ids.peek(V3ClientIdStore.ASK_MATCH, accountId))

        val detail = AskQuestionDetailModel(
            questionId = questionId,
            session = session,
            askService = failingService,
            clientIds = ids,
            accountUserId = accountId,
            initialQuestion = sampleQuestion(rated = false),
        )
        assertEquals(2, detail.question?.turns?.size)
        detail.sendFollowUp("追问一句")
        assertEquals(AppError.AskClosed, detail.followError)
        assertTrue(detail.followClosed)
        assertFalse(detail.canSendFollowUp)
        assertEquals(2, detail.question?.turns?.size)

        val review = AskReviewModel(questionId, session, failingService, clientIds = ids, accountUserId = accountId)
        review.load()
        assertTrue(review.canSubmit)
        assertFalse(review.submit())
        assertEquals(AppError.NetworkUnavailable, review.submitError)

        val profile = AskSpiritProfileModel(spiritId, session, failingService)
        profile.load()
        assertNull(profile.profile)
        assertEquals(AppError.NotFound, profile.loadError)
    }

    private fun sampleQuestion(rated: Boolean) = AskQuestion(
        id = questionId,
        question = "绿茶用多少度的水",
        spiritName = "雾生",
        spiritId = spiritId,
        official = false,
        rankName = "门边学徒",
        skillTitle = "泡茶",
        rated = rated,
        rating = if (rated) "满意" else null,
        turns = listOf(
            AskTurn(AskTurnRole.USER, "绿茶用多少度的水"),
            AskTurn(AskTurnRole.SPIRIT, "大约八十度左右。"),
        ),
    )

    private fun store(path: String): SessionStore = SessionStore().also { it.replace(load(path)) }

    private fun load(path: String): BootstrapSnapshot {
        val envelope = ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return BootstrapMapper.toDomain(json.decodeFromString(envelope, stream.bufferedReader().use { it.readText() }))
    }

    private class ApiErrorAskService(
        private val listError: AppError,
        private val submitError: AppError,
        private val followError: AppError,
        private val ratingError: AppError,
        private val profileError: AppError,
        private val detailQuestion: AskQuestion,
    ) : AskService {
        var listCalls: Int = 0
            private set

        override suspend fun submitQuestion(body: AskSubmitRequestDto): AskSubmitResult {
            throw ApiRequestException(submitError)
        }

        override suspend fun recentQuestions(): List<AskQuestionSummary> {
            throw ApiRequestException(listError)
        }

        override suspend fun listQuestions(filter: AskHistoryFilter, cursor: String?): AskQuestionPage {
            listCalls += 1
            throw ApiRequestException(listError)
        }

        override suspend fun fetchQuestion(questionId: UUID): AskQuestion = detailQuestion

        override suspend fun sendFollowUp(questionId: UUID, body: AskTurnRequestDto): AskFollowReply {
            throw ApiRequestException(followError)
        }

        override suspend fun submitRating(questionId: UUID, body: AskRateRequestDto): AskRatingResult {
            throw ApiRequestException(ratingError)
        }

        override suspend fun fetchPublicProfile(spiritId: UUID): AskPublicProfile {
            throw ApiRequestException(profileError)
        }
    }
}
