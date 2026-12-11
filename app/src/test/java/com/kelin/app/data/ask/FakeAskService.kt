package com.kelin.app.data.ask

import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.dto.AskRateRequestDto
import com.kelin.app.data.network.dto.AskRatingDto
import com.kelin.app.data.network.dto.AskSubmitRequestDto
import com.kelin.app.data.network.dto.AskTurnRequestDto
import com.kelin.app.data.network.dto.AskViewDto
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
import com.kelin.app.domain.model.CraftRequestException
import java.util.UUID

class FakeAskService : AskService {
    val bodies: MutableList<AskSubmitRequestDto> = mutableListOf()

    var lastPath: String? = null
        private set

    var failWith: AppError? = null

    /** Failures consumed before a claim is stored. */
    val failures: ArrayDeque<AppError> = ArrayDeque()

    var unmatched: Boolean = false

    var recentItems: List<AskQuestionSummary> = emptyList()

    var recentFailure: AppError? = null

    var listFailure: AppError? = null

    val listCalls: MutableList<Pair<AskViewDto, String?>> = mutableListOf()

    val followBodies: MutableList<AskTurnRequestDto> = mutableListOf()

    val ratingBodies: MutableList<AskRateRequestDto> = mutableListOf()

    /** When set, the first stored rating is this label instead of the request. */
    var returnedRating: String? = null

    private val storedRatings = mutableMapOf<UUID, String>()

    var lastFollowPath: String? = null
        private set

    val followFailures: ArrayDeque<AppError> = ArrayDeque()

    var followReply: String = "续答"

    var failNextFetch: Boolean = false

    var publicProfile: AskPublicProfile? = null

    var publicFailure: AppError? = null

    private val questions = mutableMapOf<UUID, AskQuestion>()

    private val followClaims = mutableMapOf<UUID, Pair<String, String>>()

    fun seed(question: AskQuestion) {
        questions[question.id] = question
    }

    private val listPages = ArrayDeque<AskQuestionPage>()

    private val claims = mutableMapOf<UUID, Pair<String, AskSubmitResult>>()

    fun enqueueList(page: AskQuestionPage) {
        listPages += page
    }

    override suspend fun submitQuestion(body: AskSubmitRequestDto): AskSubmitResult {
        bodies += body
        lastPath = AskPaths.QUESTIONS
        val queued = failures.removeFirstOrNull()
        if (queued != null) throw CraftRequestException(queued)
        failWith?.let { throw CraftRequestException(it) }
        val clientId = UUID.fromString(body.clientId)
        val existing = claims[clientId]
        if (existing != null) {
            if (existing.first != body.text) {
                throw CraftRequestException(AppError.IdempotencyConflict)
            }
            return existing.second
        }
        val result = if (unmatched) {
            AskSubmitResult(matched = false, question = null)
        } else {
            val questionId = UUID.randomUUID()
            AskSubmitResult(
                matched = true,
                question = AskQuestion(
                    id = questionId,
                    question = body.text,
                    spiritName = "雾生",
                    spiritId = null,
                    official = false,
                    rankName = "门边学徒",
                    skillTitle = null,
                    rated = false,
                    rating = null,
                    turns = listOf(
                        AskTurn(AskTurnRole.USER, body.text),
                        AskTurn(AskTurnRole.SPIRIT, "先烧开，再放凉到大约八十度。"),
                    ),
                ),
            )
        }
        claims[clientId] = body.text to result
        return result
    }

    override suspend fun recentQuestions(): List<AskQuestionSummary> {
        lastPath = AskPaths.RECENT
        recentFailure?.let { throw CraftRequestException(it) }
        return recentItems
    }

    override suspend fun listQuestions(filter: AskHistoryFilter, cursor: String?): AskQuestionPage {
        val view = filter.wire
        listCalls += view to cursor
        lastPath = AskPaths.questions(view, cursor)
        listFailure?.let { throw CraftRequestException(it) }
        return listPages.removeFirstOrNull()
            ?: AskQuestionPage(items = emptyList(), nextCursor = null, hasMore = false)
    }

    override suspend fun fetchQuestion(questionId: UUID): AskQuestion {
        lastPath = AskPaths.question(questionId)
        if (failNextFetch) {
            failNextFetch = false
            throw CraftRequestException(AppError.NetworkUnavailable)
        }
        return questions[questionId] ?: throw CraftRequestException(AppError.NotFound)
    }

    override suspend fun sendFollowUp(questionId: UUID, body: AskTurnRequestDto): AskFollowReply {
        followBodies += body
        lastFollowPath = AskPaths.turns(questionId)
        lastPath = AskPaths.turns(questionId)
        val queued = followFailures.removeFirstOrNull()
        if (queued != null) throw CraftRequestException(queued)
        val current = questions[questionId] ?: throw CraftRequestException(AppError.NotFound)
        if (current.rated) throw CraftRequestException(AppError.AskClosed)
        val clientId = UUID.fromString(body.clientId)
        val existing = followClaims[clientId]
        if (existing != null) {
            if (existing.first != body.text) throw CraftRequestException(AppError.IdempotencyConflict)
            return AskFollowReply(questionId = questionId, reply = existing.second)
        }
        val updated = current.copy(
            turns = current.turns + listOf(
                AskTurn(AskTurnRole.USER, body.text),
                AskTurn(AskTurnRole.SPIRIT, followReply),
            ),
        )
        questions[questionId] = updated
        followClaims[clientId] = body.text to followReply
        return AskFollowReply(questionId = questionId, reply = followReply)
    }

    override suspend fun submitRating(questionId: UUID, body: AskRateRequestDto): AskRatingResult {
        ratingBodies += body
        lastPath = AskPaths.rating(questionId)
        val current = questions[questionId] ?: throw CraftRequestException(AppError.NotFound)
        val existing = storedRatings[questionId] ?: current.rating?.takeIf { current.rated }
        if (existing != null) {
            storedRatings[questionId] = existing
            return AskRatingResult(questionId = questionId, rating = existing)
        }
        val rating = returnedRating ?: body.rating.wireName()
        storedRatings[questionId] = rating
        questions[questionId] = current.copy(rated = true, rating = rating)
        return AskRatingResult(questionId = questionId, rating = rating)
    }

    override suspend fun fetchPublicProfile(spiritId: UUID): AskPublicProfile {
        lastPath = AskPaths.spiritPublic(spiritId)
        publicFailure?.let { throw CraftRequestException(it) }
        return publicProfile ?: throw CraftRequestException(AppError.NotFound)
    }

    private fun AskRatingDto.wireName(): String = when (this) {
        AskRatingDto.UNSATISFIED -> "不满意"
        AskRatingDto.SATISFIED -> "满意"
        AskRatingDto.VERY_SATISFIED -> "非常满意"
    }

    private val AskHistoryFilter.wire: AskViewDto
        get() = when (this) {
            AskHistoryFilter.ALL -> AskViewDto.ALL
            AskHistoryFilter.RATED -> AskViewDto.RATED
            AskHistoryFilter.UNRATED -> AskViewDto.UNRATED
        }
}
