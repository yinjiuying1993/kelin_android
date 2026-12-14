package com.kelin.app.domain.model

import com.kelin.app.core.error.AppError
import java.util.UUID

/** Public visit face only: title, stage, public status, public marks. */
data class PublicSpiritProfile(
    val id: UUID,
    val title: String,
    val stage: SpiritStage,
    val publicMarks: List<String> = emptyList(),
    val status: PresenceStatus,
)

data class Friend(
    val friendId: UUID,
    val spirit: PublicSpiritProfile,
    val createdAt: String,
)

data class FriendPage(
    val items: List<Friend>,
    val nextCursor: String?,
    val hasMore: Boolean,
    val snapshotAt: String,
)

data class FriendAddResult(
    val friend: Friend,
    val patch: SessionPatch,
    val upserted: List<Friend>,
)

sealed class FriendMutationError : Exception() {
    data object InvalidInput : FriendMutationError()
    data object SelfNotAllowed : FriendMutationError()
    data object OfflineBlocked : FriendMutationError()
    data object Conflict : FriendMutationError()
    data object NetworkUnavailable : FriendMutationError()
    data object Unknown : FriendMutationError()
    data class Service(val error: AppError) : FriendMutationError()
}
