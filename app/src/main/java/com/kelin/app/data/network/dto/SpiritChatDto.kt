package com.kelin.app.data.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class SpiritChatListItemDto(
    @SerialName("thread_id") val threadId: String,
    @SerialName("spirit_id") val spiritId: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("peer_available") val peerAvailable: Boolean,
    val text: String,
    @SerialName("created_at") val createdAt: String,
    val unread: Int,
)

@Serializable
data class SpiritChatListPageDto(
    val items: List<SpiritChatListItemDto>,
    @SerialName("unread_total") val unreadTotal: Int,
    @SerialName("has_more") val hasMore: Boolean,
    @SerialName("next_cursor") val nextCursor: String? = null,
)

@Serializable
data class SpiritChatMessageDto(
    val id: String,
    val seq: Int,
    val mine: Boolean,
    val text: String,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class SpiritChatOpenDto(
    @SerialName("thread_id") val threadId: String? = null,
    @SerialName("peer_available") val peerAvailable: Boolean,
    @SerialName("display_name") val displayName: String,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("own_display_name") val ownDisplayName: String,
    @SerialName("own_avatar_url") val ownAvatarUrl: String? = null,
    val messages: List<SpiritChatMessageDto>,
    @SerialName("has_more") val hasMore: Boolean = false,
    @SerialName("next_cursor") val nextCursor: String? = null,
)

@Serializable
data class SpiritChatMessagePageDto(
    val items: List<SpiritChatMessageDto>,
    @SerialName("has_more") val hasMore: Boolean = false,
    @SerialName("next_cursor") val nextCursor: String? = null,
)

@Serializable
data class SpiritChatPingFrameDto(
    val type: String = "ping",
)

@Serializable
data class SpiritChatSendDataDto(
    @SerialName("client_id") val clientId: String,
    @SerialName("peer_spirit_id") val peerSpiritId: String,
    val text: String,
)

@Serializable
data class SpiritChatSendFrameDto(
    val type: String = "message.send",
    val data: SpiritChatSendDataDto,
)

@Serializable
data class SpiritChatReadDataDto(
    @SerialName("thread_id") val threadId: String,
)

@Serializable
data class SpiritChatReadFrameDto(
    val type: String = "thread.read",
    val data: SpiritChatReadDataDto,
)

@Serializable
data class SpiritChatClearDataDto(
    @SerialName("client_id") val clientId: String,
    @SerialName("thread_id") val threadId: String,
)

@Serializable
data class SpiritChatClearFrameDto(
    val type: String = "thread.clear",
    val data: SpiritChatClearDataDto,
)

@Serializable
data class SpiritChatIncomingFrameDto(
    val type: String,
    @SerialName("event_id") val eventId: String? = null,
    @SerialName("thread_id") val threadId: String? = null,
    val data: JsonObject? = null,
)

@Serializable
data class SpiritChatSocketErrorDto(
    val code: String,
)
