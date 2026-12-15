package com.kelin.app.domain.rules

import com.kelin.app.core.error.AppError
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.core.error.QuotaKind
import com.kelin.app.domain.model.ChatMessage
import com.kelin.app.domain.model.ChatMessageStatus
import com.kelin.app.domain.model.ChatRole
import com.kelin.app.domain.model.QuotaUsage
import com.kelin.app.domain.model.VoiceComposerPhase
import java.net.URI
import java.time.Instant
import java.util.Locale

sealed class VoiceFailureOutcome {
    data object Silent : VoiceFailureOutcome()
    data class Status(val message: String) : VoiceFailureOutcome()
    data class SwitchToText(val message: String) : VoiceFailureOutcome()
}

object VoiceComposerPresentation {
    const val TAP_HINT = "按住说话，松开发送"

    fun holdLabel(isRecording: Boolean, willCancel: Boolean): String = when {
        !isRecording -> "按住说话"
        willCancel -> "松开 取消"
        else -> "松开 发送"
    }

    fun hintLabel(willCancel: Boolean): String =
        if (willCancel) "松开取消" else "上滑取消录音"

    fun processingLabel(phase: VoiceComposerPhase): String? = when (phase) {
        VoiceComposerPhase.Uploading -> "它在听"
        VoiceComposerPhase.Transcribing -> "它在辨认你说的话"
        else -> null
    }

    fun outcome(error: AppError): VoiceFailureOutcome = when (error) {
        AppError.Cancelled -> VoiceFailureOutcome.Silent
        AppError.AsrEmptyResult -> VoiceFailureOutcome.Status(ErrorCopy.ASR_EMPTY_RESULT)
        is AppError.QuotaExceeded -> if (error.kind == QuotaKind.ASR) {
            VoiceFailureOutcome.SwitchToText(ErrorCopy.TTS_QUOTA_EXCEEDED)
        } else {
            VoiceFailureOutcome.Status(ErrorCopy.app(error).message)
        }
        else -> VoiceFailureOutcome.Status(ErrorCopy.app(error).message)
    }

    fun blocksChrome(phase: VoiceComposerPhase): Boolean = phase.isRecording
}

/**
 * A7-T06 / P14 voice admission. Cancel, short hold, and empty ASR never enter the send queue.
 * TTS speaks only an already stored spirit reply. No local extract, no Bailian.
 */
object VoiceRules {
    const val MIN_HOLD_SECONDS: Double = 0.8
    const val MAX_HOLD_SECONDS: Double = 30.0
    const val TAP_MAX_SECONDS: Double = 0.2
    const val CANCEL_DISTANCE_DP: Float = 80f
    const val MAX_AUDIO_BYTES: Int = 5_242_880
    const val VOICE_PROFILE_DEFAULT: String = "default"
    const val PLAYBACK_HOST_TO_REWRITE: String = "kelin.invalid"

    val ALLOWED_AUDIO_MIME_TYPES: Set<String> = setOf(
        "audio/mp4",
        "audio/m4a",
        "audio/x-m4a",
        "audio/aac",
    )

    fun willCancel(verticalTranslationDp: Float): Boolean =
        verticalTranslationDp <= -CANCEL_DISTANCE_DP

    fun shouldDiscard(durationSeconds: Double): Boolean =
        durationSeconds < MIN_HOLD_SECONDS

    fun shouldAutoStop(durationSeconds: Double): Boolean =
        durationSeconds >= MAX_HOLD_SECONDS

    fun isTap(durationSeconds: Double): Boolean =
        durationSeconds < TAP_MAX_SECONDS

    fun formattedHoldDuration(durationSeconds: Double): String {
        val seconds = durationSeconds.toInt().coerceIn(0, MAX_HOLD_SECONDS.toInt())
        return String.format(Locale.US, "0:%02d", seconds)
    }

    fun formattedPlaybackDuration(milliseconds: Int): String {
        val seconds = (milliseconds.coerceAtLeast(1) / 1_000).coerceAtMost(99)
        return String.format(Locale.US, "0:%02d", seconds)
    }

    fun isPlaybackExpired(expiresAt: Instant, now: Instant): Boolean =
        !expiresAt.isAfter(now)

    /**
     * Same chat queue as text, but only after a real transcript.
     * Cancelled, too short, or blank recognition stays out.
     */
    fun shouldEnqueue(
        durationSeconds: Double,
        transcript: String?,
        cancelled: Boolean,
    ): Boolean {
        if (cancelled) return false
        if (shouldDiscard(durationSeconds)) return false
        if (transcript.isNullOrBlank()) return false
        return true
    }

    fun canSpeak(message: ChatMessage): Boolean =
        message.role == ChatRole.SPIRIT &&
            message.status == ChatMessageStatus.GENERATED &&
            message.content.isNotBlank()

    fun spokenText(message: ChatMessage): String? =
        if (canSpeak(message)) message.content else null

    fun isTtsQuotaExhausted(quotas: List<QuotaUsage>?): Boolean {
        val tts = quotas?.firstOrNull { it.capability == "tts" } ?: return false
        return tts.limit > 0 && tts.used >= tts.limit
    }

    fun rewrittenPlaybackUrl(audioUrl: URI, apiBaseUrl: URI): URI {
        val path = audioUrl.rawPath.orEmpty()
        val shouldRewrite = audioUrl.host == PLAYBACK_HOST_TO_REWRITE || path.contains("/object/kelin-tts/")
        if (!shouldRewrite) return audioUrl
        return runCatching {
            URI(
                apiBaseUrl.scheme,
                audioUrl.rawUserInfo,
                apiBaseUrl.host,
                apiBaseUrl.port,
                audioUrl.rawPath,
                audioUrl.rawQuery,
                audioUrl.rawFragment,
            )
        }.getOrDefault(audioUrl)
    }
}

object SpeechSettlementBan {
    fun callBailian(): Nothing =
        error("client must not call Bailian; ASR/TTS stay on the server adapter")

    fun extractLocally(windowId: String): Nothing =
        error("client must not run extract locally (window=$windowId)")

    fun inventSpiritBubble(content: String): Nothing =
        error("model failure must not insert a local spirit bubble (content=$content)")

    fun enqueueDiscardedVoice(): Nothing =
        error("cancelled, short, or empty ASR must not enter the send queue")
}
