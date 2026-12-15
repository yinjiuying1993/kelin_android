package com.kelin.app.domain.model

import com.kelin.app.core.error.AppError
import java.util.UUID

data class NpcProfile(
    val npcId: String,
    val title: String,
    val publicMarks: List<String> = emptyList(),
)

data class VisitContext(
    val title: String,
    val stage: SpiritStage,
    val weather: String,
    val publicMarks: List<String> = emptyList(),
)

data class VisitPublic(
    val id: UUID,
    val planId: UUID,
    val destinationIndex: Int,
    val status: String,
    val host: PublicSpiritProfile? = null,
    val npc: NpcProfile? = null,
    val publicContext: VisitContext,
)

data class Postcard(
    val id: UUID,
    val visitId: UUID,
    val sender: PublicSpiritProfile? = null,
    val npc: NpcProfile? = null,
    val text: String,
    val readAt: String? = null,
    val createdAt: String,
    val visit: VisitPublic,
) {
    val isUnread: Boolean
        get() = readAt == null

    val senderTitle: String
        get() = sender?.title ?: npc?.title.orEmpty()
}

data class PostcardPage(
    val items: List<Postcard>,
    val nextCursor: String?,
    val hasMore: Boolean,
    val snapshotAt: String,
)

data class PostcardReadResult(
    val postcardId: UUID,
    val readAt: String,
    val patch: SessionPatch,
    val upsertedPostcards: List<Postcard> = emptyList(),
)

sealed class PostcardError : Exception() {
    data object OfflineBlocked : PostcardError()
    data object InvalidCursor : PostcardError()
    data object NotAllowed : PostcardError()
    data object Unknown : PostcardError()
    data class Service(val error: AppError) : PostcardError()
}
