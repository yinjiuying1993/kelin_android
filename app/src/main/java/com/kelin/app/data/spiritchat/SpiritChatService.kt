package com.kelin.app.data.spiritchat

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.KelinApiClient
import com.kelin.app.data.network.dto.SpiritChatListPageDto
import com.kelin.app.data.network.dto.SpiritChatMessagePageDto
import com.kelin.app.data.network.dto.SpiritChatOpenDto
import com.kelin.app.domain.model.SpiritChatMessagePage
import com.kelin.app.domain.model.SpiritChatOpenResult
import com.kelin.app.domain.model.SpiritChatThreadPage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.util.UUID

/**
 * HTTP-only read transport for Spirit Chat:
 * list threads, open/get thread by peer spirit, and paged message history.
 * Send / read / clear go over WebSocket `/api/v1/spirit-chats/stream`.
 */
interface SpiritChatService {
    suspend fun listThreads(cursor: String? = null): SpiritChatThreadPage

    suspend fun openBySpirit(spiritId: UUID): SpiritChatOpenResult

    suspend fun listMessages(threadId: UUID, cursor: String? = null): SpiritChatMessagePage
}

internal class HttpSpiritChatService(
    private val api: KelinApiClient,
    private val isCurrentSession: () -> Boolean = { true },
) : SpiritChatService {
    override suspend fun listThreads(cursor: String?): SpiritChatThreadPage = call {
        SpiritChatMapper.toDomain(
            api.get(SpiritChatPaths.listPath(cursor = cursor), SpiritChatListPageDto.serializer(), READ_TIMEOUT_SECONDS),
        )
    }

    override suspend fun openBySpirit(spiritId: UUID): SpiritChatOpenResult = call {
        SpiritChatMapper.toDomain(
            api.get(SpiritChatPaths.openBySpiritPath(spiritId), SpiritChatOpenDto.serializer(), READ_TIMEOUT_SECONDS),
        )
    }

    override suspend fun listMessages(threadId: UUID, cursor: String?): SpiritChatMessagePage = call {
        SpiritChatMapper.toDomain(
            api.get(SpiritChatPaths.messagesPath(threadId, cursor = cursor), SpiritChatMessagePageDto.serializer(), READ_TIMEOUT_SECONDS),
        )
    }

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
            if (!isCurrentSession()) throw CancellationException("Spirit chat room changed")
        }
    }

    private companion object {
        const val READ_TIMEOUT_SECONDS: Long = 15L
    }
}
