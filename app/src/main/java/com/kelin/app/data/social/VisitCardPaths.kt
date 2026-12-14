package com.kelin.app.data.social

import com.kelin.app.data.network.dto.VisitCardReplyRequestDto
import com.kelin.app.data.network.dto.VisitCardUploadRequestDto
import com.kelin.app.domain.model.VisitCardBox
import com.kelin.app.domain.model.VisitCardMediaKind
import com.kelin.app.domain.model.VisitCardReplyDraft
import com.kelin.app.domain.model.VisitCardWrite
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.UUID

object VisitCardPaths {
    const val LIST_PATH: String = "/visit-cards"
    const val DRAFT_PATH: String = "/visit-card"
    const val UPLOAD_PATH: String = "/visit-card/uploads"

    fun listPath(
        box: VisitCardBox,
        limit: Int = 20,
        cursor: String? = null,
    ): String {
        val base = "/visit-cards?box=${boxWire(box)}&limit=$limit"
        return if (cursor.isNullOrEmpty()) base else "$base&cursor=$cursor"
    }

    fun detailPath(cardId: UUID): String = "/visit-cards/${cardId.toString().lowercase()}"

    fun readPath(cardId: UUID): String = "/visit-cards/${cardId.toString().lowercase()}/read"

    fun replyPath(cardId: UUID): String = "/visit-cards/${cardId.toString().lowercase()}/reply"

    fun replyBody(
        clientId: UUID,
        draft: VisitCardReplyDraft,
    ): VisitCardReplyRequestDto =
        VisitCardReplyRequestDto(
            clientId = clientId.toString(),
            body = draft.body,
            replyTitle = draft.replyTitle,
        )

    fun uploadBody(
        clientId: UUID,
        kind: VisitCardMediaKind,
        mime: String,
        sizeBytes: Int,
    ): VisitCardUploadRequestDto =
        VisitCardUploadRequestDto(
            clientId = clientId.toString().lowercase(),
            kind = kind.wireValue,
            mime = mime,
            sizeBytes = sizeBytes,
        )

    /**
     * Encodes `VisitCardWrite` matching iOS `VisitCardWriteDTO.encode(to:)` (omitting blank/null fields).
     */
    fun writeJson(
        clientId: UUID,
        write: VisitCardWrite,
    ): String = buildJsonObject {
        put("client_id", clientId.toString().lowercase())
        blankToNull(write.body)?.let { put("body", it) }
        blankToNull(write.voiceKey)?.let { put("voice_key", it) }
        write.voiceSeconds?.let { put("voice_seconds", it) }
        blankToNull(write.voiceTitle)?.let { put("voice_title", it) }
        blankToNull(write.imageKey)?.let { put("image_key", it) }
        blankToNull(write.imageTitle)?.let { put("image_title", it) }
        blankToNull(write.imageCaption)?.let { put("image_caption", it) }
        blankToNull(write.replyTitle)?.let { put("reply_title", it) }
    }.toString()

    fun boxWire(box: VisitCardBox): String = when (box) {
        VisitCardBox.INBOX -> "inbox"
        VisitCardBox.OUTBOX -> "outbox"
    }

    private fun blankToNull(value: String?): String? =
        value?.trim()?.takeIf { it.isNotEmpty() }
}
