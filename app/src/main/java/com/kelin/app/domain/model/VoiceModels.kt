package com.kelin.app.domain.model

import java.net.URI
import java.time.Instant

enum class ChatComposerMode {
    TEXT,
    VOICE,
}

sealed class VoiceComposerPhase {
    data object Idle : VoiceComposerPhase()

    data object RequestingPermission : VoiceComposerPhase()

    data class Recording(
        val durationSeconds: Double,
        val willCancel: Boolean,
    ) : VoiceComposerPhase()

    data object Uploading : VoiceComposerPhase()

    data object Transcribing : VoiceComposerPhase()

    val isRecording: Boolean
        get() = this is Recording

    val isProcessing: Boolean
        get() = this is Uploading || this is Transcribing

    val willCancel: Boolean
        get() = (this as? Recording)?.willCancel == true

    val recordingDurationSeconds: Double
        get() = (this as? Recording)?.durationSeconds ?: 0.0
}

enum class AudioOccupant {
    NONE,
    RECORDING,
    PLAYBACK,
}

data class VoiceClip(
    val data: ByteArray,
    val mimeType: String,
    val durationSeconds: Double,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is VoiceClip) return false
        return data.contentEquals(other.data) &&
            mimeType == other.mimeType &&
            durationSeconds == other.durationSeconds
    }

    override fun hashCode(): Int {
        var result = data.contentHashCode()
        result = 31 * result + mimeType.hashCode()
        result = 31 * result + durationSeconds.hashCode()
        return result
    }
}

data class TranscriptResult(
    val text: String,
    val durationMs: Int,
    val language: String,
    val providerRequestId: String?,
    val patch: SessionPatch,
)

data class ChatInlineSpeechAudio(
    val audioUrl: URI,
    val playbackUrl: URI,
    val mime: String,
    val durationMs: Int,
    val expiresAt: Instant,
    val cacheHit: Boolean,
)

data class SpeechAudioResult(
    val audioUrl: URI,
    val playbackUrl: URI,
    val mime: String,
    val durationMs: Int,
    val expiresAt: Instant,
    val cacheHit: Boolean,
    val patch: SessionPatch,
)
