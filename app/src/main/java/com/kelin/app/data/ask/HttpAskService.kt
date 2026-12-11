package com.kelin.app.data.ask

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.KelinApiClient
import com.kelin.app.data.network.dto.AskQuestionDetailDto
import com.kelin.app.data.network.dto.AskQuestionPageDto
import com.kelin.app.data.network.dto.AskRateRequestDto
import com.kelin.app.data.network.dto.AskRateResultDto
import com.kelin.app.data.network.dto.AskRecentDto
import com.kelin.app.data.network.dto.AskSpiritPublicProfileDto
import com.kelin.app.data.network.dto.AskSubmitRequestDto
import com.kelin.app.data.network.dto.AskSubmitResultDto
import com.kelin.app.data.network.dto.AskTurnRequestDto
import com.kelin.app.data.network.dto.AskTurnResultDto
import com.kelin.app.data.network.dto.AskViewDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.domain.model.AskFollowReply
import com.kelin.app.domain.model.AskHistoryFilter
import com.kelin.app.domain.model.AskPublicProfile
import com.kelin.app.domain.model.AskQuestion
import com.kelin.app.domain.model.AskQuestionPage
import com.kelin.app.domain.model.AskQuestionSummary
import com.kelin.app.domain.model.AskRatingResult
import com.kelin.app.domain.model.AskSubmitResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.KSerializer
import java.util.UUID

/** Authenticated ask transport. An unmatched question stays a successful empty result. */
internal class HttpAskService(
    private val api: KelinApiClient,
    private val isCurrentSession: () -> Boolean = { true },
) : AskService {
    override suspend fun submitQuestion(body: AskSubmitRequestDto): AskSubmitResult = call {
        AskMapper.toDomain(api.post(
            AskPaths.QUESTIONS, json(AskSubmitRequestDto.serializer(), body), AskSubmitResultDto.serializer(), WRITE,
        ))
    }

    override suspend fun recentQuestions(): List<AskQuestionSummary> = call {
        AskMapper.toDomain(api.get(AskPaths.RECENT, AskRecentDto.serializer(), READ))
    }

    override suspend fun listQuestions(filter: AskHistoryFilter, cursor: String?): AskQuestionPage = call {
        AskMapper.toDomain(api.get(AskPaths.questions(filter.view, cursor), AskQuestionPageDto.serializer(), READ))
    }

    override suspend fun fetchQuestion(questionId: UUID): AskQuestion = call {
        question(questionId, api.get(AskPaths.question(questionId), AskQuestionDetailDto.serializer(), READ))
    }

    override suspend fun sendFollowUp(questionId: UUID, body: AskTurnRequestDto): AskFollowReply = call {
        AskMapper.toDomain(api.post(
            AskPaths.turns(questionId), json(AskTurnRequestDto.serializer(), body), AskTurnResultDto.serializer(), WRITE,
        )).also { require(it.questionId == questionId) }
    }

    override suspend fun submitRating(questionId: UUID, body: AskRateRequestDto): AskRatingResult = call {
        AskMapper.toDomain(api.post(
            AskPaths.rating(questionId), json(AskRateRequestDto.serializer(), body), AskRateResultDto.serializer(), WRITE,
        )).also { require(it.questionId == questionId) }
    }

    override suspend fun fetchPublicProfile(spiritId: UUID): AskPublicProfile = call {
        AskMapper.toDomain(api.get(AskPaths.spiritPublic(spiritId), AskSpiritPublicProfileDto.serializer(), READ))
            .also { require(it.id == spiritId && it.skills.all { skill -> skill.title.isNotBlank() }) }
    }

    private fun question(expected: UUID, dto: AskQuestionDetailDto): AskQuestion =
        AskMapper.toDomain(dto).also { require(it.id == expected) }

    private val AskHistoryFilter.view: AskViewDto
        get() = when (this) {
            AskHistoryFilter.ALL -> AskViewDto.ALL
            AskHistoryFilter.RATED -> AskViewDto.RATED
            AskHistoryFilter.UNRATED -> AskViewDto.UNRATED
        }

    private fun <T> json(serializer: KSerializer<T>, value: T): String = KelinJson.api.encodeToString(serializer, value)

    private suspend fun <T> call(request: suspend () -> T): T {
        currentCoroutineContext().ensureActive()
        if (!isCurrentSession()) throw ApiRequestException(AppError.NotFound)
        return try {
            request()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: ApiRequestException) {
            throw error
        } catch (_: IllegalArgumentException) {
            throw ApiRequestException(AppError.Decoding)
        } finally {
            currentCoroutineContext().ensureActive()
            if (!isCurrentSession()) throw CancellationException("Ask room changed")
        }
    }

    private companion object {
        const val READ = 15L
        const val WRITE = 30L
    }
}
