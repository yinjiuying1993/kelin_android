package com.kelin.app.data.recall

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.KelinApiClient
import com.kelin.app.data.network.dto.MutationResultDto
import com.kelin.app.data.network.dto.RecallRequestDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.domain.model.RecallMutation
import com.kelin.app.domain.model.RecallMutationError
import kotlinx.coroutines.CancellationException
import java.util.UUID

/** Live `POST /api/v1/recall` transport for away/lost food recall. */
internal class HttpRecallService(
    private val api: KelinApiClient,
    private val isCurrent: () -> Boolean = { true },
) : RecallService {
    override suspend fun recallFood(clientId: UUID): RecallMutation {
        if (!isCurrent()) throw RecallMutationError.Conflict
        val body = RecallPaths.createBody(clientId)
        return try {
            val response = api.postWithMetadata(
                path = RecallPaths.CREATE_PATH,
                jsonBody = KelinJson.api.encodeToString(RecallRequestDto.serializer(), body),
                serializer = MutationResultDto.serializer(),
                timeoutSeconds = RECALL_TIMEOUT_SECONDS,
            )
            RecallMutationMapper.toDomain(response.data, response.serverTime)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: ApiRequestException) {
            throw mapError(failure.error)
        } catch (_: IllegalArgumentException) {
            throw RecallMutationError.Unknown
        } catch (_: IllegalStateException) {
            throw RecallMutationError.Unknown
        }
    }

    private fun mapError(error: AppError): RecallMutationError = when (error) {
        AppError.NetworkUnavailable, AppError.TimedOut -> RecallMutationError.NetworkUnavailable
        AppError.RateLimited, AppError.IdempotencyInProgress -> RecallMutationError.RateLimited
        AppError.SpiritNotAway -> RecallMutationError.SpiritNotAway
        AppError.SpiritNotLost -> RecallMutationError.NotLost
        AppError.Conflict, AppError.IdempotencyConflict -> RecallMutationError.Conflict
        is AppError.InvalidInput, AppError.RecallSourceInvalid -> RecallMutationError.InvalidInput
        AppError.NotFound -> RecallMutationError.NotAllowed
        else -> RecallMutationError.Unknown
    }

    private companion object {
        const val RECALL_TIMEOUT_SECONDS = 30L
    }
}
