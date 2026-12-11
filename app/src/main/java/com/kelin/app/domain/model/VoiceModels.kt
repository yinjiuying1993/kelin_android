package com.kelin.app.domain.model

enum class ChatComposerMode {
    TEXT,
    VOICE,
}

sealed class VoiceComposerPhase {
    data object Idle : VoiceComposerPhase()

    data class Recording(
        val durationSeconds: Double,
        val willCancel: Boolean,
    ) : VoiceComposerPhase()

    data object Uploading : VoiceComposerPhase()

    data object Transcribing : VoiceComposerPhase()

    val isRecording: Boolean
        get() = this is Recording
}

enum class AudioOccupant {
    NONE,
    RECORDING,
    PLAYBACK,
}
