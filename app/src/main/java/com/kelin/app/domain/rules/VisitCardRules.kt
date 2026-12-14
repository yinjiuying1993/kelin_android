package com.kelin.app.domain.rules

import com.kelin.app.domain.model.VisitCardBox
import com.kelin.app.domain.model.VisitCardReplyDraft
import com.kelin.app.domain.model.VisitCardReplyStatus
import com.kelin.app.domain.model.VisitCardRow

/**
 * A8-T02. Sealed cards are read-only. Reply is a host inbox entry, text only.
 * The letter body is never written into the memory list.
 */
object VisitCardRules {
    const val TEXT_MAX: Int = 200
    const val TITLE_MAX: Int = 12
    const val IMAGE_CAPTION_MAX: Int = 40
    const val MAX_VOICE_SECONDS: Int = 30
    const val MIN_VOICE_DURATION_SECONDS: Double = 0.3
    const val MAX_MEDIA_BYTES: Int = 5 * 1_024 * 1_024
    const val VOICE_MIME_TYPE: String = "audio/mp4"
    const val IMAGE_MIME_TYPE: String = "image/jpeg"
    const val EMPTY_COPY: String = "门口还没有新的足迹"

    fun allowsReply(
        box: VisitCardBox,
        replyStatus: VisitCardReplyStatus?,
    ): Boolean =
        box == VisitCardBox.INBOX &&
            (replyStatus == null || replyStatus == VisitCardReplyStatus.OPEN)

    fun validateReply(rawBody: String, rawTitle: String?): VisitCardReplyDraft {
        val body = rawBody.trim()
        require(body.isNotEmpty()) { "visit card reply empty" }
        require(body.length <= TEXT_MAX) { "visit card reply too long" }
        val title = rawTitle?.trim()?.takeIf { it.isNotEmpty() }
        if (title != null) {
            require(title.length <= TITLE_MAX) { "visit card reply title too long" }
        }
        return VisitCardReplyDraft(body = body, replyTitle = title)
    }

    fun isValidMediaSize(sizeBytes: Int): Boolean =
        sizeBytes in 1..MAX_MEDIA_BYTES

    fun clampVoiceSeconds(durationSeconds: Double, hasMedia: Boolean): Int? {
        if (!hasMedia) return null
        return kotlin.math.round(durationSeconds).toInt().coerceIn(1, MAX_VOICE_SECONDS)
    }

    fun formatVoiceClock(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        return "${safe / 60}:${"%02d".format(java.util.Locale.US, safe % 60)}"
    }

    fun letterText(row: VisitCardRow): String = row.body.orEmpty()
}

object VisitCardSettlementBan {
    fun editSealedBody(): Nothing =
        error("client must not edit a sealed visit card body")

    fun writeLetterIntoMemory(): Nothing =
        error("client must not write a visit card into the memory list")

    fun inventReplyLocally(): Nothing =
        error("client must not insert a reply before the server accepts it")
}
