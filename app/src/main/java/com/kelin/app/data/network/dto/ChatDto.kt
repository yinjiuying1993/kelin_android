package com.kelin.app.data.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ChatContextDto(
    val timezone: String,
    @SerialName("local_hour") val localHour: Int,
    val weather: String,
    val city: String? = null,
)

@Serializable
data class ChatRequestDto(
    @SerialName("client_message_id") val clientMessageId: String,
    val content: String,
    val source: String = "text",
    val context: ChatContextDto,
)

@Serializable
data class MessageSourceRefDto(
    val type: String,
    val id: String? = null,
    val url: String? = null,
    @SerialName("fetched_at") val fetchedAt: String? = null,
    val title: String? = null,
)

@Serializable
data class ChatMessageDto(
    val id: String,
    val content: String,
    @SerialName("client_id") val clientId: String? = null,
    @SerialName("source_refs") val sourceRefs: List<MessageSourceRefDto> = emptyList(),
)

@Serializable
data class ChatUsageDto(
    @SerialName("input_units") val inputUnits: Int,
    @SerialName("output_units") val outputUnits: Int,
)

@Serializable
data class ChatTurnResourceDto(
    val type: String,
    @SerialName("user_message") val userMessage: ChatMessageDto,
    @SerialName("spirit_message") val spiritMessage: ChatMessageDto,
    @SerialName("conversation_window_id") val conversationWindowId: String,
    @SerialName("should_extract") val shouldExtract: Boolean,
    val usage: ChatUsageDto,
    @SerialName("generation_source") val generationSource: String? = null,
    @SerialName("speech_audio") val speechAudio: SpeechAudioResourceDto? = null,
)

/** Chat mutations use typed chat_turn resource (not MutationResourceDto). */
@Serializable
data class ChatMutationResultDto(
    val resource: ChatTurnResourceDto,
    val patch: SessionPatchDto,
    val quotas: List<QuotaUsageDto> = emptyList(),
    val events: List<MutationEventDto> = emptyList(),
)

@Serializable
data class MessageItemDto(
    val id: String,
    @SerialName("client_id") val clientId: String? = null,
    val role: String,
    val content: String,
    val source: String,
    val status: String,
    @SerialName("reply_to_message_id") val replyToMessageId: String? = null,
    @SerialName("source_refs") val sourceRefs: List<MessageSourceRefDto> = emptyList(),
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class MessagesPageDto(
    val items: List<MessageItemDto>,
    @SerialName("next_cursor") val nextCursor: String? = null,
    @SerialName("has_more") val hasMore: Boolean,
    @SerialName("snapshot_at") val snapshotAt: String,
)
