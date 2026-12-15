package com.kelin.app.feature.ownspirit

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.kelin.app.domain.rules.OwnSpiritRules
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Scales and compresses picked avatar images matching iOS `OwnSpiritImagePrep`:
 * longest side capped at 512 px, JPEG quality 82, max 5,000,000 bytes.
 */
internal object OwnSpiritImagePrep {
    private const val MAX_SIDE_PX = 512f
    private const val JPEG_QUALITY = 82

    fun toJpegBytes(rawBytes: ByteArray): ByteArray? {
        if (rawBytes.isEmpty()) return null
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size) ?: return null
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
            jpeg.takeIf { it.isNotEmpty() && it.size <= OwnSpiritRules.MAX_AVATAR_UPLOAD_BYTES }
        } finally {
            if (scaled !== decoded) {
                scaled.recycle()
            }
            decoded.recycle()
        }
    }

    fun decodeImageBitmap(jpegBytes: ByteArray): ImageBitmap? {
        if (jpegBytes.isEmpty()) return null
        return BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size)?.asImageBitmap()
    }
}
