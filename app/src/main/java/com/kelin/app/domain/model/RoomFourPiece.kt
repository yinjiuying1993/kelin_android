package com.kelin.app.domain.model

/**
 * Homepage four-piece bound from SessionStore.room (OpenAPI RoomPublic).
 *
 * Product pieces:
 * 1. stage image — [stageImageKey]
 * 2. emotion label — not on current RoomPublic; always null (do not invent from vitals)
 * 3. one letter — [letter]
 * 4. necessary text status — [textStatus] (user-facing)
 *
 * [status] is the room wire presence that accompanies the four-piece projection.
 */
data class RoomFourPiece(
    val snapshotVersion: Int,
    val stageImageKey: StageImageKey,
    val emotionLabel: String?,
    val letter: RoomLetter?,
    val textStatus: String,
    val status: PresenceStatus,
)
