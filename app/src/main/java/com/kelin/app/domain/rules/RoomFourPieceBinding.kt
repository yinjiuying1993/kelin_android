package com.kelin.app.domain.rules

import com.kelin.app.domain.model.BootstrapSnapshot
import com.kelin.app.domain.model.RoomFourPiece
import com.kelin.app.domain.model.RoomSnapshot

/**
 * A4-T02: map SessionStore snapshot → four-piece fields only.
 * Never reorders multiple letters; never invents emotion from hunger/energy.
 */
object RoomFourPieceBinding {
    fun fromSnapshot(snapshot: BootstrapSnapshot?): RoomFourPiece? {
        val room = snapshot?.room ?: return null
        return fromRoom(
            room = room,
            snapshotVersion = snapshot.snapshotVersion,
        )
    }

    fun fromRoom(
        room: RoomSnapshot,
        snapshotVersion: Int,
    ): RoomFourPiece {
        return RoomFourPiece(
            snapshotVersion = snapshotVersion,
            stageImageKey = room.stageImageKey,
            // RoomPublic has no primary_emotion_label in the locked OpenAPI shape.
            emotionLabel = null,
            letter = RoomSceneRules.primaryLetter(room.letterKey),
            // Raw presence keys become empty; Host may fall back to scene copy.
            textStatus = VitalityDisplayRules.userFacingTextStatus(room.textStatus),
            status = room.status,
        )
    }

    /** Exactly zero or one letter for the homepage. */
    fun letterCount(piece: RoomFourPiece): Int = if (piece.letter == null) 0 else 1
}
