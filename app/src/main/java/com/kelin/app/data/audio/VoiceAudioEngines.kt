package com.kelin.app.data.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import com.kelin.app.domain.model.VoiceClip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.net.URI
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

interface VoiceRecorderEngine {
    fun start()

    fun stop(): VoiceClip

    fun cancel()

    fun purgeOrphans()
}

interface TtsAudioPlayer {
    val isPlaying: Boolean

    suspend fun play(
        url: URI,
        onFailed: () -> Unit,
        onFinished: () -> Unit,
    )

    fun stop()
}

object VoiceTempCleanup {
    const val ASR_FILE_PREFIX: String = "kelin-asr-"
    const val TTS_FILE_PREFIX: String = "kelin-tts-"

    fun purgeOrphans(directory: File) {
        directory.listFiles()?.forEach { file ->
            val name = file.name
            if (name.startsWith(ASR_FILE_PREFIX) || name.startsWith(TTS_FILE_PREFIX)) {
                runCatching { file.delete() }
            }
        }
    }
}

/**
 * Android voice recorder matching iOS `VoiceRecorder` (MPEG-4 AAC, 16kHz, mono, m4a).
 */
class AndroidVoiceRecorder(
    context: Context,
    private val onAudioFocusLoss: (() -> Unit)? = null,
) : VoiceRecorderEngine {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAtElapsedMs: Long = 0L
    private var focusRequest: AudioFocusRequest? = null

    override fun start() {
        cancel()
        purgeOrphans()
        requestRecordingFocus()

        val file = File(
            appContext.cacheDir,
            "${VoiceTempCleanup.ASR_FILE_PREFIX}${UUID.randomUUID().toString().lowercase()}.m4a",
        )
        val instance = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(appContext)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        try {
            instance.setAudioSource(MediaRecorder.AudioSource.MIC)
            instance.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            instance.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            instance.setAudioSamplingRate(16_000)
            instance.setAudioChannels(1)
            instance.setAudioEncodingBitRate(32_000)
            instance.setOutputFile(file.absolutePath)
            instance.prepare()
            instance.start()
            recorder = instance
            outputFile = file
            startedAtElapsedMs = SystemClock.elapsedRealtime()
        } catch (error: Exception) {
            runCatching { instance.reset() }
            runCatching { instance.release() }
            runCatching { file.delete() }
            abandonRecordingFocus()
            throw IOException("Failed to start voice recording", error)
        }
    }

    override fun stop(): VoiceClip {
        val currentRecorder = recorder
        val file = outputFile
        val elapsedSeconds = if (startedAtElapsedMs > 0L) {
            ((SystemClock.elapsedRealtime() - startedAtElapsedMs).coerceAtLeast(0L)) / 1000.0
        } else {
            0.0
        }
        recorder = null
        outputFile = null
        startedAtElapsedMs = 0L

        try {
            if (currentRecorder != null) {
                runCatching { currentRecorder.stop() }
                runCatching { currentRecorder.reset() }
                runCatching { currentRecorder.release() }
            }
            if (file == null || !file.exists()) {
                throw IOException("No recorded audio file available")
            }
            val bytes = file.readBytes()
            return VoiceClip(
                data = bytes,
                mimeType = "audio/mp4",
                durationSeconds = elapsedSeconds,
            )
        } finally {
            if (file != null) {
                runCatching { file.delete() }
            }
            abandonRecordingFocus()
        }
    }

    override fun cancel() {
        val currentRecorder = recorder
        val file = outputFile
        recorder = null
        outputFile = null
        startedAtElapsedMs = 0L

        if (currentRecorder != null) {
            runCatching { currentRecorder.stop() }
            runCatching { currentRecorder.reset() }
            runCatching { currentRecorder.release() }
        }
        if (file != null) {
            runCatching { file.delete() }
        }
        abandonRecordingFocus()
    }

    override fun purgeOrphans() {
        VoiceTempCleanup.purgeOrphans(appContext.cacheDir)
    }

    private fun requestRecordingFocus() {
        val manager = audioManager ?: return
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
            .setAudioAttributes(attrs)
            .setOnAudioFocusChangeListener { change ->
                if (change == AudioManager.AUDIOFOCUS_LOSS ||
                    change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
                ) {
                    onAudioFocusLoss?.invoke()
                }
            }
            .build()
        focusRequest = request
        runCatching { manager.requestAudioFocus(request) }
    }

    private fun abandonRecordingFocus() {
        val request = focusRequest ?: return
        focusRequest = null
        runCatching { audioManager?.abandonAudioFocusRequest(request) }
    }
}

/**
 * Android TTS player matching iOS `TTSPlayer` (downloads signed m4a to cache, plays via MediaPlayer).
 */
class AndroidTtsAudioPlayer(
    context: Context,
    private val http: OkHttpClient = OkHttpClient(),
    private val onAudioFocusLoss: (() -> Unit)? = null,
) : TtsAudioPlayer {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var mediaPlayer: MediaPlayer? = null
    private var tempFile: File? = null
    private var focusRequest: AudioFocusRequest? = null
    private val failureReported = AtomicBoolean(false)

    override val isPlaying: Boolean
        get() = runCatching { mediaPlayer?.isPlaying == true }.getOrDefault(false)

    override suspend fun play(
        url: URI,
        onFailed: () -> Unit,
        onFinished: () -> Unit,
    ) {
        stop()
        failureReported.set(false)
        val localFile = try {
            downloadToTempFile(url)
        } catch (_: Exception) {
            reportFailure(onFailed)
            return
        }

        val player = MediaPlayer()
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

        try {
            requestPlaybackFocus(attrs)
            player.setAudioAttributes(attrs)
            player.setDataSource(localFile.absolutePath)
            player.setVolume(1f, 1f)
            player.setOnCompletionListener {
                stop()
                onFinished()
            }
            player.setOnErrorListener { _, _, _ ->
                reportFailure(onFailed)
                true
            }
            player.prepare()
            tempFile = localFile
            mediaPlayer = player
            player.start()
        } catch (_: Exception) {
            runCatching { player.release() }
            runCatching { localFile.delete() }
            reportFailure(onFailed)
        }
    }

    override fun stop() {
        val player = mediaPlayer
        val file = tempFile
        mediaPlayer = null
        tempFile = null

        if (player != null) {
            runCatching { player.setOnCompletionListener(null) }
            runCatching { player.setOnErrorListener(null) }
            runCatching { if (player.isPlaying) player.stop() }
            runCatching { player.reset() }
            runCatching { player.release() }
        }
        if (file != null) {
            runCatching { file.delete() }
        }
        abandonPlaybackFocus()
    }

    private suspend fun downloadToTempFile(url: URI): File = withContext(Dispatchers.IO) {
        val client = http.newBuilder()
            .callTimeout(20, TimeUnit.SECONDS)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
        val request = Request.Builder()
            .url(url.toString())
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("TTS download failed with HTTP ${response.code}")
            }
            val bytes = response.body?.bytes()
            if (bytes == null || bytes.isEmpty()) {
                throw IOException("Empty TTS audio response")
            }
            val file = File(
                appContext.cacheDir,
                "${VoiceTempCleanup.TTS_FILE_PREFIX}${UUID.randomUUID().toString().lowercase()}.m4a",
            )
            file.writeBytes(bytes)
            file
        }
    }

    private fun reportFailure(onFailed: () -> Unit) {
        if (failureReported.compareAndSet(false, true)) {
            stop()
            onFailed()
        }
    }

    private fun requestPlaybackFocus(attrs: AudioAttributes) {
        val manager = audioManager ?: return
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attrs)
            .setOnAudioFocusChangeListener { change ->
                if (change == AudioManager.AUDIOFOCUS_LOSS ||
                    change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
                ) {
                    onAudioFocusLoss?.invoke()
                }
            }
            .build()
        focusRequest = request
        runCatching { manager.requestAudioFocus(request) }
    }

    private fun abandonPlaybackFocus() {
        val request = focusRequest ?: return
        focusRequest = null
        runCatching { audioManager?.abandonAudioFocusRequest(request) }
    }
}
