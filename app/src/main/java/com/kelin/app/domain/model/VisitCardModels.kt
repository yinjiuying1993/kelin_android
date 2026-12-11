package com.kelin.app.domain.model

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
    val voiceSeconds: Int? = null,
    val voiceTitle: String? = null,
    val voiceUrl: String? = null,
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

sealed class VisitCardError : Exception() {
    data object InvalidInput : VisitCardError()
    data object NotAllowed : VisitCardError()
    data object Closed : VisitCardError()
    data object OfflineBlocked : VisitCardError()
    data object Conflict : VisitCardError()
    data object NetworkUnavailable : VisitCardError()
    data object Unknown : VisitCardError()
}
