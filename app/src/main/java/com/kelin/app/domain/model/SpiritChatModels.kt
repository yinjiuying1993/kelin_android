package com.kelin.app.domain.model

import java.util.UUID

data class SpiritChatThreadSummary(
    val threadId: UUID,
    val spiritId: UUID,
    val displayName: String,
    val avatarUrl: String?,
    val peerAvailable: Boolean,
    val text: String,
    val createdAt: String,
    val unread: Int,
)

data class SpiritChatThreadPage(
    val items: List<SpiritChatThreadSummary>,
    val unreadTotal: Int,
    val hasMore: Boolean,
    val nextCursor: String?,
)

data class SpiritChatMessage(
    val id: UUID?,
    val seq: Int?,
    val mine: Boolean,
    val text: String,
    val createdAt: String?,
    val pendingClientId: UUID? = null,
) {
    val isPending: Boolean get() = pendingClientId != null && id == null
}

data class SpiritChatOpenResult(
    val threadId: UUID?,
    val peerAvailable: Boolean,
    val displayName: String,
    val avatarUrl: String?,
    val ownDisplayName: String,
    val ownAvatarUrl: String?,
    val messages: List<SpiritChatMessage>,
    val hasMore: Boolean,
    val nextCursor: String?,
)

data class SpiritChatMessagePage(
    val items: List<SpiritChatMessage>,
    val hasMore: Boolean,
    val nextCursor: String?,
)

sealed interface SpiritChatSocketEvent {
    data class MessageAckSuccess(
        val eventId: UUID,
        val threadId: UUID?,
        val messageId: UUID,
        val seq: Int,
        val text: String,
        val createdAt: String,
        val peerSpiritId: UUID,
        val displayName: String,
        val avatarUrl: String?,
        val available: Boolean,
    ) : SpiritChatSocketEvent

    data class MessageAckError(
        val eventId: UUID,
        val threadId: UUID?,
        val code: String,
    ) : SpiritChatSocketEvent

    data class MessageCreated(
        val threadId: UUID,
        val messageId: UUID,
        val seq: Int,
        val text: String,
        val mine: Boolean,
        val createdAt: String?,
    ) : SpiritChatSocketEvent

    data class ThreadUpdated(
        val threadId: UUID,
        val hidden: Boolean?,
        val unread: Int?,
        val peerSpiritId: UUID?,
        val displayName: String?,
        val avatarUrl: String?,
        val ownAvatarUrl: String?,
        val available: Boolean?,
        val text: String?,
        val createdAt: String?,
    ) : SpiritChatSocketEvent
}
