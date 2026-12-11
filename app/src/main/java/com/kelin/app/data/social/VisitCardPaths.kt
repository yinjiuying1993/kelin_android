package com.kelin.app.data.social

import com.kelin.app.data.network.dto.VisitCardReplyRequestDto
import com.kelin.app.domain.model.VisitCardBox
import com.kelin.app.domain.model.VisitCardReplyDraft
import java.util.UUID

object VisitCardPaths {
    const val LIST_PATH: String = "/visit-cards"

    fun listPath(
        box: VisitCardBox,
        limit: Int = 20,
        cursor: String? = null,
    ): String {
        val base = "/visit-cards?box=${boxWire(box)}&limit=$limit"
        return if (cursor.isNullOrEmpty()) base else "$base&cursor=$cursor"
    }

    fun detailPath(cardId: UUID): String = "/visit-cards/$cardId"

    fun readPath(cardId: UUID): String = "/visit-cards/$cardId/read"

    fun replyPath(cardId: UUID): String = "/visit-cards/$cardId/reply"

    fun replyBody(
        clientId: UUID,
        draft: VisitCardReplyDraft,
    ): VisitCardReplyRequestDto =
        VisitCardReplyRequestDto(
            clientId = clientId.toString(),
            body = draft.body,
            replyTitle = draft.replyTitle,
        )

    fun boxWire(box: VisitCardBox): String = when (box) {
        VisitCardBox.INBOX -> "inbox"
        VisitCardBox.OUTBOX -> "outbox"
    }
}
