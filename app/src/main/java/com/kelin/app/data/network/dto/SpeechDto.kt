package com.kelin.app.data.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class TranscriptResourceDto(
    val type: String,
    val text: String,
    @SerialName("duration_ms") val durationMs: Int,
    val language: String,
    @SerialName("provider_request_id") val providerRequestId: String? = null,
)

@Serializable
data class TranscribeMutationResultDto(
    val resource: TranscriptResourceDto,
    val patch: SessionPatchDto,
    val quotas: List<QuotaUsageDto> = emptyList(),
    val events: List<MutationEventDto> = emptyList(),
)

@Serializable
data class SynthesizeRequestDto(
    @SerialName("client_id") val clientId: String,
    @SerialName("message_id") val messageId: String,
    @SerialName("voice_profile") val voiceProfile: String,
)

@Serializable
data class SpeechAudioResourceDto(
    val type: String,
    @SerialName("audio_url") val audioUrl: String,
    val mime: String,
    @SerialName("duration_ms") val durationMs: Int,
    @SerialName("expires_at") val expiresAt: String,
    @SerialName("cache_hit") val cacheHit: Boolean,
)

@Serializable
data class SynthesizeMutationResultDto(
    val resource: SpeechAudioResourceDto,
    val patch: SessionPatchDto,
    val quotas: List<QuotaUsageDto> = emptyList(),
    val events: List<MutationEventDto> = emptyList(),
)
