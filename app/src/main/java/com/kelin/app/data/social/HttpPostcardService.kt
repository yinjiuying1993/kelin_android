package com.kelin.app.data.social

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.KelinApiClient
import com.kelin.app.data.network.dto.PostcardPageDto
import com.kelin.app.data.network.dto.PostcardReadRequestDto
import com.kelin.app.data.network.dto.PostcardReadResultDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.domain.model.PostcardError
import com.kelin.app.domain.model.PostcardPage
import com.kelin.app.domain.model.PostcardReadResult
import java.util.UUID

internal class HttpPostcardService(
    private val api: KelinApiClient,
    private val isCurrentSession: () -> Boolean = { true },
) : PostcardService {

    override suspend fun listPostcards(
        unreadOnly: Boolean,
        cursor: String?,
        limit: Int,
    ): PostcardPage {
        ensureCurrent()
        val dto = call {
            api.get(
                PostcardPaths.listPath(unreadOnly = unreadOnly, cursor = cursor, limit = limit),
                PostcardPageDto.serializer(),
                TIMEOUT_SECONDS,
            )
        }
        ensureCurrent()
        return decode { PostcardMapper.toDomain(dto) }
    }

    override suspend fun markRead(
        postcardId: UUID,
        clientId: UUID,
    ): PostcardReadResult {
        ensureCurrent()
        val payload = PostcardPaths.readBody(clientId)
        val response = call {
            api.patchWithMetadata(
                PostcardPaths.readPath(postcardId),
                KelinJson.api.encodeToString(PostcardReadRequestDto.serializer(), payload),
                PostcardReadResultDto.serializer(),
                TIMEOUT_SECONDS,
            )
        }
        ensureCurrent()
        return decode { PostcardMapper.toDomain(response.data, response.serverTime) }
    }

    private fun ensureCurrent() {
        if (!isCurrentSession()) throw PostcardError.NotAllowed
    }

    private suspend fun <T> call(request: suspend () -> T): T = try {
        request()
    } catch (failure: ApiRequestException) {
        throw when (failure.error) {
            AppError.NetworkUnavailable, AppError.TimedOut -> PostcardError.OfflineBlocked
            AppError.InvalidCursor -> PostcardError.InvalidCursor
            else -> PostcardError.Service(failure.error)
        }
    }

    private fun <T> decode(map: () -> T): T = try {
        map()
    } catch (_: IllegalArgumentException) {
        throw PostcardError.Service(AppError.Decoding)
    } catch (_: IllegalStateException) {
        throw PostcardError.Service(AppError.Decoding)
    }

    private companion object {
        const val TIMEOUT_SECONDS = 15L
    }
}
