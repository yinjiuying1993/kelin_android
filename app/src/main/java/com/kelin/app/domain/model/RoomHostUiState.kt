package com.kelin.app.domain.model

import com.kelin.app.core.error.ErrorCopy

/**
 * A4-T03 room host surface states.
 * Offline is not a fifth presence; it overlays a cached Ready scene.
 */
sealed class RoomHostUiState {
    data object Loading : RoomHostUiState()

    data class Empty(
        val copy: ErrorCopy,
    ) : RoomHostUiState()

    data class Ready(
        val scene: RoomSceneModel,
        val fourPiece: RoomFourPiece?,
        val isRefreshing: Boolean = false,
    ) : RoomHostUiState()

    data class Offline(
        val scene: RoomSceneModel,
        val fourPiece: RoomFourPiece?,
        val copy: ErrorCopy,
    ) : RoomHostUiState()

    data class Error(
        val copy: ErrorCopy,
        val retainedScene: RoomSceneModel? = null,
        val retainedFourPiece: RoomFourPiece? = null,
    ) : RoomHostUiState()
}
