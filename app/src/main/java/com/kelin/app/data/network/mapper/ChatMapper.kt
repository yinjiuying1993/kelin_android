package com.kelin.app.data.network.mapper

import com.kelin.app.data.network.dto.ChatContextDto
import com.kelin.app.data.network.dto.ChatMessageDto
import com.kelin.app.data.network.dto.ChatMutationResultDto
import com.kelin.app.data.network.dto.ChatRequestDto
import com.kelin.app.data.network.dto.MessageItemDto
import com.kelin.app.data.network.dto.MessageSourceRefDto
import com.kelin.app.data.network.dto.MessagesPageDto
import com.kelin.app.domain.model.ChatContext
import com.kelin.app.domain.model.ChatMessage
import com.kelin.app.domain.model.ChatMessageStatus
import com.kelin.app.domain.model.ChatRole
import com.kelin.app.domain.model.ChatSource
import com.kelin.app.domain.model.ChatTurnResource
import com.kelin.app.domain.model.ChatTurnResult
import com.kelin.app.domain.model.ChatUsage
import com.kelin.app.domain.model.MessageSourceRef
import com.kelin.app.domain.model.MessagesPage
import java.net.URI
import java.util.UUID

object ChatMapper {
    fun makeRequest(
        clientMessageId: UUID,
        content: String,
        context: ChatContext,
        source: ChatSource = ChatSource.TEXT,
    ): ChatRequestDto =
        ChatRequestDto(
            clientMessageId = clientMessageId.toString(),
            content = content,
            source = sourceWire(source),
            context = ChatContextDto(
                timezone = context.timezone,
                localHour = context.localHour,
                weather = context.weather,
                city = context.city,
            ),
        )

    fun toDomain(
        result: ChatMutationResultDto,
        serverTime: String? = null,
        apiBaseUrl: URI = DEFAULT_API_BASE_URL,
    ): ChatTurnResult {
        require(result.resource.type == "chat_turn") {
            "chat resource type must be chat_turn"
        }
        val patch = SessionPatchMapper.toDomain(result, serverTime)
        val createdAt = serverTime ?: "1970-01-01T00:00:00Z"
        val speechAudio = result.resource.speechAudio?.let {
            SpeechMapper.mapInlineSpeechAudio(it, apiBaseUrl)
        }
        val user = mapTurnMessage(
            dto = result.resource.userMessage,
            role = ChatRole.USER,
            status = ChatMessageStatus.ACCEPTED,
            createdAt = createdAt,
        )
        val spirit = mapTurnMessage(
            dto = result.resource.spiritMessage,
            role = ChatRole.SPIRIT,
            status = ChatMessageStatus.GENERATED,
            createdAt = createdAt,
            speechDurationMs = speechAudio?.durationMs,
        )
        return ChatTurnResult(
            resource = ChatTurnResource(
                userMessage = user,
                spiritMessage = spirit,
                conversationWindowId = UUID.fromString(result.resource.conversationWindowId),
                shouldExtract = result.resource.shouldExtract,
                usage = ChatUsage(
                    inputUnits = result.resource.usage.inputUnits,
                    outputUnits = result.resource.usage.outputUnits,
                ),
                generationSource = result.resource.generationSource,
                speechAudio = speechAudio,
            ),
            patch = patch,
        )
    }

    fun toDomain(dto: MessagesPageDto): MessagesPage =
        MessagesPage(
            items = dto.items.map(::toDomain),
            nextCursor = dto.nextCursor,
            hasMore = dto.hasMore,
            snapshotAt = dto.snapshotAt,
        )

    fun toDomain(dto: MessageItemDto): ChatMessage =
        ChatMessage(
            id = UUID.fromString(dto.id),
            clientId = UUID.fromString(dto.clientId ?: dto.id),
            role = mapRole(dto.role),
            content = dto.content,
            source = mapSource(dto.source),
            status = mapStatus(dto.status),
            sourceRefs = dto.sourceRefs.map(::mapSourceRef),
            createdAt = dto.createdAt,
        )

    fun mapSourceRef(dto: MessageSourceRefDto): MessageSourceRef {
        val title = when {
            !dto.title.isNullOrEmpty() -> dto.title
            dto.type == "web" && !dto.url.isNullOrEmpty() -> hostOf(dto.url) ?: "来源"
            dto.type == "memory" -> "记忆"
            dto.type == "pact" -> "契约"
            dto.type == "builtin_bank" || dto.type == "knowledge" -> "题库"
            dto.type == "web" -> "来源"
            else -> dto.type
        }
        return MessageSourceRef(
            kind = dto.type,
            title = title,
            memoryId = if (dto.type == "web") null else dto.id?.let(UUID::fromString),
            url = dto.url,
        )
    }

    private fun mapTurnMessage(
        dto: ChatMessageDto,
        role: ChatRole,
        status: ChatMessageStatus,
        createdAt: String,
        speechDurationMs: Int? = null,
    ): ChatMessage =
        ChatMessage(
            id = UUID.fromString(dto.id),
            clientId = UUID.fromString(dto.clientId ?: dto.id),
            role = role,
            content = dto.content,
            source = ChatSource.TEXT,
            status = status,
            sourceRefs = dto.sourceRefs.map(::mapSourceRef),
            createdAt = createdAt,
            speechDurationMs = speechDurationMs,
        )

    private fun mapRole(raw: String): ChatRole = when (raw) {
        "user" -> ChatRole.USER
        "spirit" -> ChatRole.SPIRIT
        else -> error("unknown chat role: $raw")
    }

    private fun mapSource(raw: String): ChatSource = when (raw) {
        "text" -> ChatSource.TEXT
        "voice" -> ChatSource.VOICE
        else -> error("unknown chat source: $raw")
    }

    private fun mapStatus(raw: String): ChatMessageStatus = when (raw) {
        "queued" -> ChatMessageStatus.QUEUED
        "sending" -> ChatMessageStatus.SENDING
        "accepted" -> ChatMessageStatus.ACCEPTED
        "generated" -> ChatMessageStatus.GENERATED
        "failed" -> ChatMessageStatus.FAILED
        else -> error("unknown chat status: $raw")
    }

    private fun sourceWire(source: ChatSource): String = when (source) {
        ChatSource.TEXT -> "text"
        ChatSource.VOICE -> "voice"
    }

    private fun hostOf(url: String): String? =
        runCatching {
            java.net.URI(url).host?.takeIf { it.isNotEmpty() }
        }.getOrNull()

    private val DEFAULT_API_BASE_URL: URI = URI("http://192.168.100.212:8000")
}
