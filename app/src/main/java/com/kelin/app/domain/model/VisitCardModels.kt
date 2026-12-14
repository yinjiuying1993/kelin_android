package com.kelin.app.domain.model

import com.kelin.app.core.error.AppError
import java.util.UUID

enum class VisitCardBox {
    INBOX,
    OUTBOX,
}

enum class VisitCardKind {
    VISIT,
    LATE,
}

enum class VisitCardReplyStatus {
    OPEN,
    RETURNED,
    LATE,
}

enum class VisitCardMediaKind(val wireValue: String) {
    VOICE("voice"),
    IMAGE("image"),
}

data class VisitCardPeer(
    val title: String,
    val stage: SpiritStage,
)

data class VisitCardRow(
    val id: UUID,
    val kind: VisitCardKind,
    val official: Boolean,
    val unread: Boolean,
    val occurredAt: String,
    val peer: VisitCardPeer,
    val isDefault: Boolean,
    val body: String?,
    val voiceKey: String? = null,
    val voiceSeconds: Int? = null,
    val voiceTitle: String? = null,
    val voiceUrl: String? = null,
    val imageKey: String? = null,
    val imageTitle: String? = null,
    val imageCaption: String? = null,
    val imageUrl: String? = null,
    val replyTitle: String? = null,
    val replyStatus: VisitCardReplyStatus? = null,
)

data class VisitCardReply(
    val id: UUID,
    val status: VisitCardReplyStatus,
    val body: String?,
    val replyTitle: String?,
    val clientId: UUID,
    val voiceKey: String? = null,
    val voiceSeconds: Int? = null,
    val voiceTitle: String? = null,
    val voiceUrl: String? = null,
    val imageKey: String? = null,
    val imageTitle: String? = null,
    val imageCaption: String? = null,
    val imageUrl: String? = null,
)

data class VisitCardDetail(
    val row: VisitCardRow,
    val reply: VisitCardReply?,
)

data class VisitCardPage(
    val items: List<VisitCardRow>,
    val nextCursor: String?,
    val hasMore: Boolean,
)

data class VisitCardReplyDraft(
    val body: String,
    val replyTitle: String? = null,
)

data class VisitCardUploadTicket(
    val objectKey: String,
    val putUrl: String,
    val expiresAt: String,
)

data class VisitCardWrite(
    val body: String? = null,
    val voiceKey: String? = null,
    val voiceSeconds: Int? = null,
    val voiceTitle: String? = null,
    val imageKey: String? = null,
    val imageTitle: String? = null,
    val imageCaption: String? = null,
    val replyTitle: String? = null,
) {
    val isEmpty: Boolean
        get() = body.isNullOrBlank() && voiceKey.isNullOrBlank() && imageKey.isNullOrBlank()
}

sealed class VisitCardError : Exception() {
    data object InvalidInput : VisitCardError()
    data object NotAllowed : VisitCardError()
    data object Closed : VisitCardError()
    data object OfflineBlocked : VisitCardError()
    data object Conflict : VisitCardError()
    data object NetworkUnavailable : VisitCardError()
    data object Unknown : VisitCardError()
    data class Service(val error: AppError) : VisitCardError()
}
