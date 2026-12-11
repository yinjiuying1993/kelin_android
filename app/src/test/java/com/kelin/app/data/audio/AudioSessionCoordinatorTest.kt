package com.kelin.app.data.audio

import com.kelin.app.domain.model.AudioOccupant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioSessionCoordinatorTest {
    @Test
    fun recordingAndPlaybackAreExclusive() {
        val audio = AudioSessionCoordinator()
        assertTrue(audio.beginRecording())
        assertEquals(AudioOccupant.RECORDING, audio.occupant)
        assertFalse(audio.beginPlayback())
        assertEquals(AudioOccupant.RECORDING, audio.occupant)
        audio.endRecording()
        assertTrue(audio.beginPlayback())
        assertEquals(AudioOccupant.PLAYBACK, audio.occupant)
        assertFalse(audio.beginRecording())
        audio.endPlayback()
        assertEquals(AudioOccupant.NONE, audio.occupant)
    }

    @Test
    fun interruptReleasesBoth() {
        val audio = AudioSessionCoordinator()
        var interrupted = false
        audio.onInterrupt = { interrupted = true }
        audio.beginPlayback()
        audio.interrupt()
        assertEquals(AudioOccupant.NONE, audio.occupant)
        assertTrue(interrupted)
        audio.beginRecording()
        audio.interrupt()
        assertEquals(AudioOccupant.NONE, audio.occupant)
    }
}
