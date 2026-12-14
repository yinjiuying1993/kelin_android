@file:UseSerializers(LocalUuidSerializer::class)

package com.kelin.app.domain.model

import com.kelin.app.core.serialization.LocalUuidSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.util.UUID

enum class ChatRole {
    USER,
    SPIRIT,
}

enum class ChatSource {
    TEXT,
    VOICE,
}

enum class ChatMessageStatus {
    QUEUED,
    SENDING,
    ACCEPTED,
    GENERATED,
    FAILED,
}

@Serializable
data class MessageSourceRef(
    val kind: String,
    val title: String,
    val memoryId: UUID? = null,
    val url: String? = null,
)

@Serializable
data class ChatMessage(
    val id: UUID,
    val clientId: UUID,
    val role: ChatRole,
    val content: String,
    val source: ChatSource,
    val status: ChatMessageStatus,
    val sourceRefs: List<MessageSourceRef> = emptyList(),
    val createdAt: String,
    /** Frozen wire context for queued user messages; not supplied by the history endpoint. */
    val outboundContext: ChatContext? = null,
    val speechDurationMs: Int? = null,
) {
    fun withStatus(status: ChatMessageStatus): ChatMessage = copy(status = status)

    fun withCreatedAt(createdAt: String): ChatMessage = copy(createdAt = createdAt)

    fun withSpeechDurationMs(durationMs: Int?): ChatMessage = copy(speechDurationMs = durationMs)
}

/** Session-only overlay. Must never be written into memory list (A7-T05). */
data class ChatSessionOverlay(
    val address: String? = null,
    val forbiddenAddress: String? = null,
    val doNotRemember: String? = null,
    val correction: String? = null,
) {
    companion object {
        val EMPTY: ChatSessionOverlay = ChatSessionOverlay()
    }
}

@Serializable
data class ChatContext(
    val timezone: String,
    val localHour: Int,
    val weather: String,
    val city: String? = null,
)

data class ChatUsage(
    val inputUnits: Int,
    val outputUnits: Int,
)

data class ChatTurnResource(
    val userMessage: ChatMessage,
    val spiritMessage: ChatMessage,
    val conversationWindowId: UUID,
    val shouldExtract: Boolean,
    val usage: ChatUsage,
    val generationSource: String?,
    val speechAudio: ChatInlineSpeechAudio? = null,
)

data class ChatTurnResult(
    val resource: ChatTurnResource,
    val patch: SessionPatch,
)

sealed class ChatGenerationState {
    data object Idle : ChatGenerationState()

    data class Generating(
        val clientMessageId: UUID,
    ) : ChatGenerationState()
}

sealed class ChatMutationError : Exception() {
    data object InvalidInput : ChatMutationError()
    data object NotAllowed : ChatMutationError()
    data object QueueFull : ChatMutationError()
    data object OfflineBlocked : ChatMutationError()
    data object NetworkUnavailable : ChatMutationError()
    data object Conflict : ChatMutationError()
    data class Service(val error: com.kelin.app.core.error.AppError) : ChatMutationError()
    data object StorageUnavailable : ChatMutationError()
    data object Unknown : ChatMutationError()
}

data class MessagesPage(
    val items: List<ChatMessage>,
    val nextCursor: String?,
    val hasMore: Boolean,
    val snapshotAt: String?,
)
