package com.kelin.app.data.spiritchat

import com.kelin.app.data.network.dto.SpiritChatClearDataDto
import com.kelin.app.data.network.dto.SpiritChatClearFrameDto
import com.kelin.app.data.network.dto.SpiritChatIncomingFrameDto
import com.kelin.app.data.network.dto.SpiritChatListItemDto
import com.kelin.app.data.network.dto.SpiritChatListPageDto
import com.kelin.app.data.network.dto.SpiritChatMessageDto
import com.kelin.app.data.network.dto.SpiritChatMessagePageDto
import com.kelin.app.data.network.dto.SpiritChatOpenDto
import com.kelin.app.data.network.dto.SpiritChatPingFrameDto
import com.kelin.app.data.network.dto.SpiritChatReadDataDto
import com.kelin.app.data.network.dto.SpiritChatReadFrameDto
import com.kelin.app.data.network.dto.SpiritChatSendDataDto
import com.kelin.app.data.network.dto.SpiritChatSendFrameDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.domain.model.SpiritChatMessage
import com.kelin.app.domain.model.SpiritChatMessagePage
import com.kelin.app.domain.model.SpiritChatOpenResult
import com.kelin.app.domain.model.SpiritChatSocketEvent
import com.kelin.app.domain.model.SpiritChatThreadPage
import com.kelin.app.domain.model.SpiritChatThreadSummary
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import java.util.UUID

object SpiritChatMapper {
    private val wsJson: Json = Json {
        ignoreUnknownKeys = true
        isLenient = false
        explicitNulls = true
        encodeDefaults = true
    }

    fun toDomain(dto: SpiritChatListPageDto): SpiritChatThreadPage = SpiritChatThreadPage(
        items = dto.items.map(::toDomain),
        unreadTotal = dto.unreadTotal,
        hasMore = dto.hasMore,
        nextCursor = dto.nextCursor,
    )

    fun toDomain(dto: SpiritChatListItemDto): SpiritChatThreadSummary = SpiritChatThreadSummary(
        threadId = UUID.fromString(dto.threadId),
        spiritId = UUID.fromString(dto.spiritId),
        displayName = dto.displayName,
        avatarUrl = dto.avatarUrl,
        peerAvailable = dto.peerAvailable,
        text = dto.text,
        createdAt = dto.createdAt,
        unread = dto.unread,
    )

    fun toDomain(dto: SpiritChatOpenDto): SpiritChatOpenResult = SpiritChatOpenResult(
        threadId = dto.threadId?.let(UUID::fromString),
        peerAvailable = dto.peerAvailable,
        displayName = dto.displayName,
        avatarUrl = dto.avatarUrl,
        ownDisplayName = dto.ownDisplayName,
        ownAvatarUrl = dto.ownAvatarUrl,
        messages = dto.messages.map(::toDomain),
        hasMore = dto.hasMore,
        nextCursor = dto.nextCursor,
    )

    fun toDomain(dto: SpiritChatMessagePageDto): SpiritChatMessagePage = SpiritChatMessagePage(
        items = dto.items.map(::toDomain),
        hasMore = dto.hasMore,
        nextCursor = dto.nextCursor,
    )

    fun toDomain(dto: SpiritChatMessageDto): SpiritChatMessage = SpiritChatMessage(
        id = UUID.fromString(dto.id),
        seq = dto.seq,
        mine = dto.mine,
        text = dto.text,
        createdAt = dto.createdAt,
        pendingClientId = null,
    )

    fun encodePing(): String =
        KelinJson.api.encodeToString(SpiritChatPingFrameDto.serializer(), SpiritChatPingFrameDto())

    fun encodeSend(clientId: UUID, peerSpiritId: UUID, text: String): String =
        KelinJson.api.encodeToString(
            SpiritChatSendFrameDto.serializer(),
            SpiritChatSendFrameDto(
                data = SpiritChatSendDataDto(
                    clientId = clientId.toString().lowercase(),
                    peerSpiritId = peerSpiritId.toString().lowercase(),
                    text = text,
                ),
            ),
        )

    fun encodeRead(threadId: UUID): String =
        KelinJson.api.encodeToString(
            SpiritChatReadFrameDto.serializer(),
            SpiritChatReadFrameDto(
                data = SpiritChatReadDataDto(threadId = threadId.toString().lowercase()),
            ),
        )

    fun encodeClear(clientId: UUID, threadId: UUID): String =
        KelinJson.api.encodeToString(
            SpiritChatClearFrameDto.serializer(),
            SpiritChatClearFrameDto(
                data = SpiritChatClearDataDto(
                    clientId = clientId.toString().lowercase(),
                    threadId = threadId.toString().lowercase(),
                ),
            ),
        )

    fun decodeSocketEvent(raw: String): SpiritChatSocketEvent? {
        val frame = runCatching {
            wsJson.decodeFromString(SpiritChatIncomingFrameDto.serializer(), raw)
        }.getOrNull() ?: return null
        val data = frame.data ?: return null
        return when (frame.type) {
            "message.ack" -> decodeMessageAck(frame, data)
            "message.created" -> decodeMessageCreated(frame, data)
            "thread.updated" -> decodeThreadUpdated(frame, data)
            else -> null
        }
    }

    private fun decodeMessageAck(
        frame: SpiritChatIncomingFrameDto,
        data: JsonObject,
    ): SpiritChatSocketEvent? {
        val eventId = frame.eventId?.let(::parseUuid) ?: return null
        val threadId = (frame.threadId ?: data.string("thread_id"))?.let(::parseUuid)
        val errorObj = data["error"] as? JsonObject
        if (errorObj != null) {
            val code = errorObj.string("code") ?: "UNKNOWN"
            return SpiritChatSocketEvent.MessageAckError(
                eventId = eventId,
                threadId = threadId,
                code = code,
            )
        }
        val messageId = data.uuid("message_id") ?: return null
        val seq = data.int("seq") ?: return null
        val text = data.string("text") ?: return null
        val createdAt = data.string("created_at") ?: return null
        val peerSpiritId = data.uuid("peer_spirit_id") ?: return null
        val displayName = data.string("display_name") ?: return null
        return SpiritChatSocketEvent.MessageAckSuccess(
            eventId = eventId,
            threadId = threadId,
            messageId = messageId,
            seq = seq,
            text = text,
            createdAt = createdAt,
            peerSpiritId = peerSpiritId,
            displayName = displayName,
            avatarUrl = data.string("avatar_url"),
            available = data.bool("available") ?: true,
        )
    }

    private fun decodeMessageCreated(
        frame: SpiritChatIncomingFrameDto,
        data: JsonObject,
    ): SpiritChatSocketEvent.MessageCreated? {
        val threadId = (frame.threadId ?: data.string("thread_id"))?.let(::parseUuid) ?: return null
        val messageId = data.uuid("message_id") ?: return null
        val seq = data.int("seq") ?: return null
        val text = data.string("text") ?: return null
        return SpiritChatSocketEvent.MessageCreated(
            threadId = threadId,
            messageId = messageId,
            seq = seq,
            text = text,
            mine = data.bool("mine") ?: false,
            createdAt = data.string("created_at"),
        )
    }

    private fun decodeThreadUpdated(
        frame: SpiritChatIncomingFrameDto,
        data: JsonObject,
    ): SpiritChatSocketEvent.ThreadUpdated? {
        val threadId = (frame.threadId ?: data.string("thread_id"))?.let(::parseUuid) ?: return null
        return SpiritChatSocketEvent.ThreadUpdated(
            threadId = threadId,
            hidden = data.bool("hidden"),
            unread = data.int("unread"),
            peerSpiritId = data.uuid("peer_spirit_id"),
            displayName = data.string("display_name"),
            avatarUrl = data.string("avatar_url"),
            ownAvatarUrl = data.string("own_avatar_url"),
            available = data.bool("available"),
            text = data.string("text"),
            createdAt = data.string("created_at"),
        )
    }

    private fun parseUuid(raw: String): UUID? = runCatching { UUID.fromString(raw) }.getOrNull()

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull

    private fun JsonObject.uuid(key: String): UUID? = string(key)?.let(::parseUuid)

    private fun JsonObject.int(key: String): Int? =
        (this[key] as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull

    private fun JsonObject.bool(key: String): Boolean? =
        (this[key] as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull
}
