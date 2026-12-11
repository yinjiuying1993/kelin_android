package com.kelin.app.data.audio

import com.kelin.app.domain.model.AudioOccupant

/**
 * A7-T06 mutex skeleton. Recording and TTS playback cannot own the session together.
 * Real AudioRecord / MediaPlayer stays off this JVM path (device checklist).
 */
class AudioSessionCoordinator {
    var occupant: AudioOccupant = AudioOccupant.NONE
        private set

    var onInterrupt: (() -> Unit)? = null

    fun beginRecording(): Boolean {
        if (occupant == AudioOccupant.PLAYBACK) return false
        occupant = AudioOccupant.RECORDING
        return true
    }

    fun endRecording() {
        if (occupant == AudioOccupant.RECORDING) {
            occupant = AudioOccupant.NONE
        }
    }

    fun beginPlayback(): Boolean {
        if (occupant == AudioOccupant.RECORDING) return false
        occupant = AudioOccupant.PLAYBACK
        return true
    }

    fun endPlayback() {
        if (occupant == AudioOccupant.PLAYBACK) {
            occupant = AudioOccupant.NONE
        }
    }

    fun interrupt() {
        occupant = AudioOccupant.NONE
        onInterrupt?.invoke()
    }
}
