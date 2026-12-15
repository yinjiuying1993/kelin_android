package com.kelin.app.data.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class VisitCardPeerDto(
    val title: String,
    val stage: String,
)

@Serializable
data class VisitFootprintDto(
    val id: String,
    val kind: String,
    val official: Boolean,
    val unread: Boolean,
    @SerialName("occurred_at") val occurredAt: String,
    val peer: VisitCardPeerDto,
    @SerialName("is_default") val isDefault: Boolean,
    val body: String? = null,
    @SerialName("voice_key") val voiceKey: String? = null,
    @SerialName("voice_seconds") val voiceSeconds: Int? = null,
    @SerialName("voice_title") val voiceTitle: String? = null,
    @SerialName("voice_url") val voiceUrl: String? = null,
    @SerialName("image_key") val imageKey: String? = null,
    @SerialName("image_title") val imageTitle: String? = null,
    @SerialName("image_caption") val imageCaption: String? = null,
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("reply_title") val replyTitle: String? = null,
    @SerialName("reply_status") val replyStatus: String? = null,
)

@Serializable
data class VisitFootprintPageDto(
    val items: List<VisitFootprintDto>,
    @SerialName("next_cursor") val nextCursor: String? = null,
    @SerialName("has_more") val hasMore: Boolean,
)

@Serializable
data class VisitCardReplyDto(
    val id: String,
    val status: String,
    val body: String? = null,
    @SerialName("voice_key") val voiceKey: String? = null,
    @SerialName("voice_seconds") val voiceSeconds: Int? = null,
    @SerialName("voice_title") val voiceTitle: String? = null,
    @SerialName("voice_url") val voiceUrl: String? = null,
    @SerialName("image_key") val imageKey: String? = null,
    @SerialName("image_title") val imageTitle: String? = null,
    @SerialName("image_caption") val imageCaption: String? = null,
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("reply_title") val replyTitle: String? = null,
    @SerialName("client_id") val clientId: String,
)

@Serializable
data class VisitCardSealedDto(
    val id: String,
    val kind: String,
    val status: String,
    @SerialName("is_default") val isDefault: Boolean,
    val official: Boolean,
    val unread: Boolean,
    @SerialName("occurred_at") val occurredAt: String,
    val peer: VisitCardPeerDto,
    val body: String? = null,
    @SerialName("voice_key") val voiceKey: String? = null,
    @SerialName("voice_seconds") val voiceSeconds: Int? = null,
    @SerialName("voice_title") val voiceTitle: String? = null,
    @SerialName("voice_url") val voiceUrl: String? = null,
    @SerialName("image_key") val imageKey: String? = null,
    @SerialName("image_title") val imageTitle: String? = null,
    @SerialName("image_caption") val imageCaption: String? = null,
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("reply_title") val replyTitle: String? = null,
    @SerialName("reply_status") val replyStatus: String? = null,
    val reply: VisitCardReplyDto? = null,
)

@Serializable
data class VisitCardReplyRequestDto(
    @SerialName("client_id") val clientId: String,
    val body: String? = null,
    @SerialName("reply_title") val replyTitle: String? = null,
)

@Serializable
data class VisitCardUploadRequestDto(
    @SerialName("client_id") val clientId: String,
    val kind: String,
    val mime: String,
    @SerialName("size_bytes") val sizeBytes: Int,
)

@Serializable
data class VisitCardUploadDto(
    @SerialName("object_key") val objectKey: String,
    @SerialName("put_url") val putUrl: String,
    @SerialName("expires_at") val expiresAt: String,
)

@Serializable
data class VisitCardReplyResultDto(
    val id: String,
    val status: String,
    val body: String? = null,
    @SerialName("voice_key") val voiceKey: String? = null,
    @SerialName("voice_seconds") val voiceSeconds: Int? = null,
    @SerialName("voice_title") val voiceTitle: String? = null,
    @SerialName("voice_url") val voiceUrl: String? = null,
    @SerialName("image_key") val imageKey: String? = null,
    @SerialName("image_title") val imageTitle: String? = null,
    @SerialName("image_caption") val imageCaption: String? = null,
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("reply_title") val replyTitle: String? = null,
    @SerialName("client_id") val clientId: String,
    val kind: String,
    val official: Boolean,
    val unread: Boolean,
    @SerialName("occurred_at") val occurredAt: String,
    val peer: VisitCardPeerDto,
    @SerialName("is_default") val isDefault: Boolean,
    @SerialName("reply_status") val replyStatus: String,
)

@Serializable
data class VisitCardReadResultDto(
    val id: String,
    val unread: Boolean,
)
