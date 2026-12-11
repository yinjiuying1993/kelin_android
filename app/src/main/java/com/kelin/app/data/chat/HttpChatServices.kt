package com.kelin.app.data.chat

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.KelinApiClient
import com.kelin.app.data.network.dto.ChatMutationResultDto
import com.kelin.app.data.network.dto.ChatRequestDto
import com.kelin.app.data.network.dto.MessagesPageDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.ChatMapper
import com.kelin.app.domain.model.ChatContext
import com.kelin.app.domain.model.ChatMutationError
import com.kelin.app.domain.model.ChatSessionOverlay
import com.kelin.app.domain.model.ChatSource
import com.kelin.app.domain.model.ChatTurnResult
import com.kelin.app.domain.model.MessagesPage
import com.kelin.app.domain.rules.ChatOutboundRules
import java.util.UUID

/** Transport verified against the Android fixtures; not installed in the live app graph. */
internal class HttpChatServices(private val api: KelinApiClient) : ChatService, MessagesService {
    override suspend fun sendMessage(
        clientMessageId: UUID,
        content: String,
        context: ChatContext,
        source: ChatSource,
        overlay: ChatSessionOverlay,
    ): ChatTurnResult {
        val trimmed = try {
            ChatOutboundRules.validateContent(content)
        } catch (_: IllegalArgumentException) {
            throw ChatMutationError.InvalidInput
        }
        val body = ChatPaths.createBody(clientMessageId, trimmed, context, source)
        val response = call {
            api.postWithMetadata(
                ChatPaths.CREATE_PATH,
                KelinJson.api.encodeToString(ChatRequestDto.serializer(), body),
                ChatMutationResultDto.serializer(),
                timeoutSeconds = SEND_TIMEOUT_SECONDS,
            )
        }
        return decode {
            val result = ChatMapper.toDomain(response.data, response.serverTime)
            if (response.data.resource.userMessage.clientId != null) {
                require(result.resource.userMessage.clientId == clientMessageId)
            }
            result.copy(
                resource = result.resource.copy(
                    userMessage = result.resource.userMessage.copy(clientId = clientMessageId, source = source),
                ),
            )
        }
    }

    override suspend fun fetchMessages(cursor: String?, limit: Int): MessagesPage {
        val response = call {
            api.get(ChatPaths.messagesPath(limit, cursor), MessagesPageDto.serializer(), HISTORY_TIMEOUT_SECONDS)
        }
        return decode { ChatMapper.toDomain(response) }
    }

    private suspend fun <T> call(request: suspend () -> T): T = try {
        request()
    } catch (failure: ApiRequestException) {
        throw when (failure.error) {
            AppError.NetworkUnavailable, AppError.TimedOut -> ChatMutationError.NetworkUnavailable
            is AppError.InvalidInput -> ChatMutationError.InvalidInput
            else -> ChatMutationError.Service(failure.error)
        }
    }

    private fun <T> decode(map: () -> T): T = try {
        map()
    } catch (_: IllegalArgumentException) {
        throw ChatMutationError.Service(AppError.Decoding)
    } catch (_: IllegalStateException) {
        throw ChatMutationError.Service(AppError.Decoding)
    }

    private companion object {
        const val SEND_TIMEOUT_SECONDS = 48L
        const val HISTORY_TIMEOUT_SECONDS = 15L
    }
}
