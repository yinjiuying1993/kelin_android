package com.kelin.app.data.network.mapper

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.dto.SpeechAudioResourceDto
import com.kelin.app.data.network.dto.SynthesizeMutationResultDto
import com.kelin.app.data.network.dto.SynthesizeRequestDto
import com.kelin.app.data.network.dto.TranscribeMutationResultDto
import com.kelin.app.domain.model.ChatInlineSpeechAudio
import com.kelin.app.domain.model.SpeechAudioResult
import com.kelin.app.domain.model.TranscriptResult
import com.kelin.app.domain.rules.VoiceRules
import java.io.ByteArrayOutputStream
import java.net.URI
import java.time.Instant
import java.util.UUID

data class MultipartPayload(
    val boundary: String,
    val body: ByteArray,
)

object SpeechMapper {
    fun normalizedAudioMime(mimeType: String): String =
        mimeType
            .substringBefore(';')
            .trim()
            .lowercase()

    fun isAllowedAudioMime(mimeType: String): Boolean =
        VoiceRules.ALLOWED_AUDIO_MIME_TYPES.contains(normalizedAudioMime(mimeType))

    fun mapTranscript(
        dto: TranscribeMutationResultDto,
        serverTime: String? = null,
    ): TranscriptResult {
        if (dto.resource.type != "transcript") {
            throw ApiRequestException(AppError.Decoding)
        }
        val text = dto.resource.text.trim()
        if (text.isEmpty()) {
            throw ApiRequestException(AppError.AsrEmptyResult)
        }
        if (text.length !in 1..4_000) {
            throw ApiRequestException(AppError.Decoding)
        }
        if (dto.resource.durationMs !in 1..30_000) {
            throw ApiRequestException(AppError.Decoding)
        }
        val patch = SessionPatchMapper.toDomain(dto, serverTime)
        return TranscriptResult(
            text = text,
            durationMs = dto.resource.durationMs,
            language = dto.resource.language,
            providerRequestId = dto.resource.providerRequestId,
            patch = patch,
        )
    }

    fun makeSynthesizeRequest(
        clientId: UUID,
        messageId: UUID,
    ): SynthesizeRequestDto = SynthesizeRequestDto(
        clientId = clientId.toString().lowercase(),
        messageId = messageId.toString().lowercase(),
        voiceProfile = VoiceRules.VOICE_PROFILE_DEFAULT,
    )

    fun mapInlineSpeechAudio(
        dto: SpeechAudioResourceDto,
        apiBaseUrl: URI,
    ): ChatInlineSpeechAudio {
        if (dto.type != "speech_audio") {
            throw ApiRequestException(AppError.Decoding)
        }
        if (dto.mime != "audio/mp4") {
            throw ApiRequestException(AppError.Decoding)
        }
        if (dto.durationMs < 1) {
            throw ApiRequestException(AppError.Decoding)
        }
        val remoteUrl = runCatching { URI(dto.audioUrl) }.getOrNull()
            ?.takeIf { !it.scheme.isNullOrBlank() && !it.host.isNullOrBlank() }
            ?: throw ApiRequestException(AppError.Decoding)
        val expiresAt = runCatching { Instant.parse(dto.expiresAt) }.getOrNull()
            ?: throw ApiRequestException(AppError.Decoding)
        return ChatInlineSpeechAudio(
            audioUrl = remoteUrl,
            playbackUrl = VoiceRules.rewrittenPlaybackUrl(remoteUrl, apiBaseUrl),
            mime = dto.mime,
            durationMs = dto.durationMs,
            expiresAt = expiresAt,
            cacheHit = dto.cacheHit,
        )
    }

    fun mapSpeechAudio(
        dto: SynthesizeMutationResultDto,
        apiBaseUrl: URI,
        serverTime: String? = null,
    ): SpeechAudioResult {
        val audio = mapInlineSpeechAudio(dto.resource, apiBaseUrl)
        val patch = SessionPatchMapper.toDomain(dto, serverTime)
        return SpeechAudioResult(
            audioUrl = audio.audioUrl,
            playbackUrl = audio.playbackUrl,
            mime = audio.mime,
            durationMs = audio.durationMs,
            expiresAt = audio.expiresAt,
            cacheHit = audio.cacheHit,
            patch = patch,
        )
    }

    fun makeMultipartBody(
        clientId: UUID,
        audio: ByteArray,
        mimeType: String,
        boundary: String = "kelin-${UUID.randomUUID().toString().lowercase()}",
    ): MultipartPayload {
        val out = ByteArrayOutputStream()
        fun append(value: String) {
            out.write(value.toByteArray(Charsets.UTF_8))
        }
        append("--$boundary\r\n")
        append("Content-Disposition: form-data; name=\"client_id\"\r\n\r\n")
        append("${clientId.toString().lowercase()}\r\n")
        append("--$boundary\r\n")
        append("Content-Disposition: form-data; name=\"audio\"; filename=\"audio.m4a\"\r\n")
        append("Content-Type: $mimeType\r\n\r\n")
        out.write(audio)
        append("\r\n--$boundary--\r\n")
        return MultipartPayload(boundary = boundary, body = out.toByteArray())
    }
}
