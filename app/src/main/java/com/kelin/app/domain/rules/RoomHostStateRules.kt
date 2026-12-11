package com.kelin.app.domain.rules

import com.kelin.app.core.error.RoomErrorCopy
import com.kelin.app.domain.model.BootstrapSnapshot
import com.kelin.app.domain.model.RoomFourPiece
import com.kelin.app.domain.model.RoomHostUiState
import com.kelin.app.domain.model.RoomSceneModel

/**
 * Derive room host UI state from SessionStore + connectivity flags.
 * Refresh keeps cached scene; first load without cache shows Loading.
 */
object RoomHostStateRules {
    fun resolve(
        snapshot: BootstrapSnapshot?,
        scene: RoomSceneModel?,
        fourPiece: RoomFourPiece?,
        isLoading: Boolean,
        isOffline: Boolean,
        hasError: Boolean,
    ): RoomHostUiState {
        val hasSpirit = snapshot?.spirit != null && scene != null

        if (isLoading && !hasSpirit) {
            return RoomHostUiState.Loading
        }

        if (!hasSpirit) {
            return if (hasError) {
                RoomHostUiState.Error(copy = RoomErrorCopy.bootstrapFailed)
            } else {
                RoomHostUiState.Empty(copy = RoomErrorCopy.emptyNoSpirit)
            }
        }

        val readyScene = requireNotNull(scene)

        if (isOffline) {
            return RoomHostUiState.Offline(
                scene = readyScene,
                fourPiece = fourPiece,
                copy = RoomErrorCopy.offline,
            )
        }

        if (hasError) {
            return RoomHostUiState.Error(
                copy = RoomErrorCopy.bootstrapFailed,
                retainedScene = readyScene,
                retainedFourPiece = fourPiece,
            )
        }

        return RoomHostUiState.Ready(
            scene = readyScene,
            fourPiece = fourPiece,
            isRefreshing = isLoading,
        )
    }
}
