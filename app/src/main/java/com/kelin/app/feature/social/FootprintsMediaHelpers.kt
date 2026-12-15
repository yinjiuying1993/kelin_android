package com.kelin.app.feature.social

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.kelin.app.domain.rules.VisitCardRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Scales and compresses visit-card photos matching iOS `LetterCardView.jpegData` / `ReplyCardView.jpegData`:
 * longest side capped at 2048 px, JPEG quality 82, max 5 MiB.
 */
internal object FootprintsImagePrep {
    private const val MAX_SIDE_PX = 2048f
    private const val JPEG_QUALITY = 82

    fun toJpegBytes(rawBytes: ByteArray): ByteArray? {
        if (rawBytes.isEmpty()) return null
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
            ?: return rawBytes.takeIf { VisitCardRules.isValidMediaSize(it.size) }
        val longest = max(decoded.width, decoded.height)
        val scale = if (longest > 0) min(1f, MAX_SIDE_PX / longest.toFloat()) else 1f
        val targetWidth = max(1, (decoded.width * scale).roundToInt())
        val targetHeight = max(1, (decoded.height * scale).roundToInt())
        val scaled = if (targetWidth != decoded.width || targetHeight != decoded.height) {
            Bitmap.createScaledBitmap(decoded, targetWidth, targetHeight, true)
        } else {
            decoded
        }
        return try {
            val out = ByteArrayOutputStream()
            val ok = scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            if (!ok) return null
            val jpeg = out.toByteArray()
            jpeg.takeIf { VisitCardRules.isValidMediaSize(it.size) }
        } finally {
            if (scaled !== decoded) {
                scaled.recycle()
            }
            decoded.recycle()
        }
    }

    fun decodeImageBitmap(bytes: ByteArray): ImageBitmap? {
        if (bytes.isEmpty()) return null
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }

    fun formatByteLabel(count: Int): String {
        if (count >= 1_048_576) {
            return String.format(Locale.US, "%.1fMB", count.toDouble() / 1_048_576.0)
        }
        val kb = max(count.toDouble() / 1024.0, 1.0)
        return String.format(Locale.US, "%.0fKB", kb)
    }
}

internal data class RecordedVisitVoice(
    val bytes: ByteArray,
    val durationSeconds: Double,
    val capped: Boolean,
)

/**
 * Local AAC `.m4a` voice recorder and preview player for LetterCard / ReplyCard,
 * matching iOS `AVAudioRecorder` (44.1kHz mono AAC, max 30s) and `AVAudioPlayer`.
 */
internal class FootprintsVoiceMediaHelper(
    context: Context,
    private val httpClient: OkHttpClient = OkHttpClient(),
) {
    private val appContext = context.applicationContext
    private var recorder: MediaRecorder? = null
    private var recordingFile: File? = null
    private var recordingStartMs: Long = 0L
    private var player: MediaPlayer? = null
    private var playbackTempFile: File? = null

    val isRecording: Boolean
        get() = recorder != null

    val isPlaying: Boolean
        get() = runCatching { player?.isPlaying == true }.getOrDefault(false)

    fun currentRecordingSeconds(): Double {
        if (recordingStartMs <= 0L) return 0.0
        return ((SystemClock.elapsedRealtime() - recordingStartMs).coerceAtLeast(0L)) / 1000.0
    }

    fun startRecording(fileTag: String): Boolean {
        stopAll()
        val file = File(appContext.cacheDir, "kelin-$fileTag-${UUID.randomUUID().toString().lowercase()}.m4a")
        val instance = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(appContext)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        return try {
            instance.setAudioSource(MediaRecorder.AudioSource.MIC)
            instance.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            instance.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            instance.setAudioSamplingRate(44_100)
            instance.setAudioChannels(1)
            instance.setAudioEncodingBitRate(64_000)
            instance.setOutputFile(file.absolutePath)
            instance.prepare()
            instance.start()
            recorder = instance
            recordingFile = file
            recordingStartMs = SystemClock.elapsedRealtime()
            true
        } catch (_: Exception) {
            runCatching { instance.reset() }
            runCatching { instance.release() }
            runCatching { file.delete() }
            false
        }
    }

    fun stopRecording(capped: Boolean): RecordedVisitVoice? {
        val current = recorder
        val file = recordingFile
        val elapsed = currentRecordingSeconds()
        recorder = null
        recordingFile = null
        recordingStartMs = 0L

        if (current != null) {
            runCatching { current.stop() }
            runCatching { current.reset() }
            runCatching { current.release() }
        }
        return try {
            if (file == null || !file.exists() || elapsed <= VisitCardRules.MIN_VOICE_DURATION_SECONDS) {
                null
            } else {
                val bytes = file.readBytes()
                if (bytes.isEmpty()) {
                    null
                } else {
                    RecordedVisitVoice(
                        bytes = bytes,
                        durationSeconds = min(elapsed, VisitCardRules.MAX_VOICE_SECONDS.toDouble()),
                        capped = capped,
                    )
                }
            }
        } finally {
            if (file != null) {
                runCatching { file.delete() }
            }
        }
    }

    fun playLocalBytes(
        bytes: ByteArray,
        onCompleted: () -> Unit,
        onError: () -> Unit,
    ) {
        stopPlayback()
        if (bytes.isEmpty()) {
            onError()
            return
        }
        val file = File(appContext.cacheDir, "kelin-visit-play-${UUID.randomUUID().toString().lowercase()}.m4a")
        try {
            file.writeBytes(bytes)
            startMediaPlayer(file, onCompleted, onError)
        } catch (_: Exception) {
            runCatching { file.delete() }
            onError()
        }
    }

    suspend fun playRemoteUrl(
        url: String,
        onCompleted: () -> Unit,
        onError: () -> Unit,
    ) {
        stopPlayback()
        val file = try {
            withContext(Dispatchers.IO) {
                val client = httpClient.newBuilder()
                    .callTimeout(20, TimeUnit.SECONDS)
                    .connectTimeout(15, TimeUnit.SECONDS)
                    .readTimeout(20, TimeUnit.SECONDS)
                    .build()
                val request = Request.Builder().url(url).get().build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                    val bytes = response.body?.bytes() ?: throw IOException("Empty audio body")
                    if (bytes.isEmpty()) throw IOException("Empty audio body")
                    val temp = File(
                        appContext.cacheDir,
                        "kelin-visit-remote-${UUID.randomUUID().toString().lowercase()}.m4a",
                    )
                    temp.writeBytes(bytes)
                    temp
                }
            }
        } catch (_: Exception) {
            onError()
            return
        }
        withContext(Dispatchers.Main) {
            startMediaPlayer(file, onCompleted, onError)
        }
    }

    fun stopPlayback() {
        val currentPlayer = player
        val temp = playbackTempFile
        player = null
        playbackTempFile = null
        if (currentPlayer != null) {
            runCatching { currentPlayer.setOnCompletionListener(null) }
            runCatching { currentPlayer.setOnErrorListener(null) }
            runCatching { if (currentPlayer.isPlaying) currentPlayer.stop() }
            runCatching { currentPlayer.reset() }
            runCatching { currentPlayer.release() }
        }
        if (temp != null) {
            runCatching { temp.delete() }
        }
    }

    fun stopAll() {
        val current = recorder
        val recFile = recordingFile
        recorder = null
        recordingFile = null
        recordingStartMs = 0L
        if (current != null) {
            runCatching { current.stop() }
            runCatching { current.reset() }
            runCatching { current.release() }
        }
        if (recFile != null) {
            runCatching { recFile.delete() }
        }
        stopPlayback()
    }

    private fun startMediaPlayer(
        file: File,
        onCompleted: () -> Unit,
        onError: () -> Unit,
    ) {
        val mediaPlayer = MediaPlayer()
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        try {
            mediaPlayer.setAudioAttributes(attrs)
            mediaPlayer.setDataSource(file.absolutePath)
            mediaPlayer.setOnCompletionListener {
                stopPlayback()
                onCompleted()
            }
            mediaPlayer.setOnErrorListener { _, _, _ ->
                stopPlayback()
                onError()
                true
            }
            mediaPlayer.prepare()
            playbackTempFile = file
            player = mediaPlayer
            mediaPlayer.start()
        } catch (_: Exception) {
            runCatching { mediaPlayer.release() }
            runCatching { file.delete() }
            onError()
        }
    }
}
