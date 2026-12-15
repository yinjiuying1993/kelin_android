package com.kelin.app.data.chat

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.KelinApiClient
import com.kelin.app.data.network.dto.SynthesizeMutationResultDto
import com.kelin.app.data.network.dto.SynthesizeRequestDto
import com.kelin.app.data.network.dto.TranscribeMutationResultDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.SpeechMapper
import com.kelin.app.domain.model.SpeechAudioResult
import com.kelin.app.domain.model.TranscriptResult
import com.kelin.app.domain.model.VoiceClip
import com.kelin.app.domain.rules.VoiceRules
import kotlinx.coroutines.delay
import java.util.UUID

interface SpeechService {
    suspend fun transcribe(clientId: UUID, clip: VoiceClip): TranscriptResult

    suspend fun synthesize(clientId: UUID, messageId: UUID): SpeechAudioResult
}

object SpeechPaths {
    const val TRANSCRIBE_PATH: String = "/transcribe"
    const val SYNTHESIZE_PATH: String = "/synthesize"
}

/** Live HTTP transport for `POST /api/v1/transcribe` and `POST /api/v1/synthesize`. */
internal class HttpSpeechService(
    private val api: KelinApiClient,
) : SpeechService {
    override suspend fun transcribe(clientId: UUID, clip: VoiceClip): TranscriptResult =
        sendTranscribe(clientId, clip, allowInProgressRetry = true)

    override suspend fun synthesize(clientId: UUID, messageId: UUID): SpeechAudioResult =
        sendSynthesize(clientId, messageId, allowInProgressRetry = true)

    private suspend fun sendTranscribe(
        clientId: UUID,
        clip: VoiceClip,
        allowInProgressRetry: Boolean,
    ): TranscriptResult {
        if (!SpeechMapper.isAllowedAudioMime(clip.mimeType)) {
            throw ApiRequestException(AppError.InvalidInput(null))
        }
        if (clip.data.isEmpty() || clip.data.size > VoiceRules.MAX_AUDIO_BYTES) {
            throw ApiRequestException(AppError.InvalidInput(null))
        }
        val multipart = SpeechMapper.makeMultipartBody(
            clientId = clientId,
            audio = clip.data,
            mimeType = SpeechMapper.normalizedAudioMime(clip.mimeType),
        )
        return try {
            val response = api.postMultipartWithMetadata(
                path = SpeechPaths.TRANSCRIBE_PATH,
                bodyBytes = multipart.body,
                boundary = multipart.boundary,
                serializer = TranscribeMutationResultDto.serializer(),
                timeoutSeconds = TRANSCRIBE_TIMEOUT_SECONDS,
            )
            SpeechMapper.mapTranscript(response.data, response.serverTime)
        } catch (failure: ApiRequestException) {
            if (failure.error == AppError.IdempotencyInProgress && allowInProgressRetry) {
                delay(failure.retryAfterMillis ?: IN_PROGRESS_RETRY_DELAY_MS)
                sendTranscribe(clientId, clip, allowInProgressRetry = false)
            } else {
                throw failure
            }
        }
    }

    private suspend fun sendSynthesize(
        clientId: UUID,
        messageId: UUID,
        allowInProgressRetry: Boolean,
    ): SpeechAudioResult {
        val request = SpeechMapper.makeSynthesizeRequest(clientId = clientId, messageId = messageId)
        val body = KelinJson.api.encodeToString(SynthesizeRequestDto.serializer(), request)
        return try {
            val response = api.postWithMetadata(
                path = SpeechPaths.SYNTHESIZE_PATH,
                jsonBody = body,
                serializer = SynthesizeMutationResultDto.serializer(),
                timeoutSeconds = SYNTHESIZE_TIMEOUT_SECONDS,
            )
            SpeechMapper.mapSpeechAudio(
                dto = response.data,
                apiBaseUrl = api.apiBaseUri,
                serverTime = response.serverTime,
            )
        } catch (failure: ApiRequestException) {
            if (failure.error == AppError.IdempotencyInProgress && allowInProgressRetry) {
                delay(failure.retryAfterMillis ?: IN_PROGRESS_RETRY_DELAY_MS)
                sendSynthesize(clientId, messageId, allowInProgressRetry = false)
            } else {
                throw failure
            }
        }
    }

    private companion object {
        const val TRANSCRIBE_TIMEOUT_SECONDS = 28L
        const val SYNTHESIZE_TIMEOUT_SECONDS = 23L
        const val IN_PROGRESS_RETRY_DELAY_MS = 800L
    }
}
