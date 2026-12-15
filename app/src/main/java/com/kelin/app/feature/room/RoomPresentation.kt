package com.kelin.app.feature.room

import com.kelin.app.R
import com.kelin.app.domain.model.RoomDockAction
import com.kelin.app.domain.model.RoomFourPiece
import com.kelin.app.domain.model.RoomHostUiState
import com.kelin.app.domain.model.RoomSceneModel
import com.kelin.app.domain.rules.RoomPresenceRules
import com.kelin.app.domain.rules.RoomSceneRules
import com.kelin.app.domain.rules.VitalityDisplayRules

/** Stage art is bundled locally. Keys are never used as resource paths or display text. */
internal fun roomStageDrawable(name: String, available: (Int) -> Boolean = { true }): Int? {
    val requested = when (name) {
        "whelp_image" -> R.drawable.room_spirit_whelp
        "formed_image" -> R.drawable.room_spirit_formed
        "awake_image" -> R.drawable.room_spirit_awake
        else -> null
    }
    return requested?.takeIf(available) ?: R.drawable.room_spirit_whelp.takeIf(available)
}

internal fun roomStageName(scene: RoomSceneModel, fourPiece: RoomFourPiece?): String =
    fourPiece?.let { RoomSceneRules.stageImageName(it.stageImageKey) } ?: scene.stageImageName

internal fun roomStatusLine(scene: RoomSceneModel, fourPiece: RoomFourPiece?): String {
    val projectedText = fourPiece?.textStatus?.trim()?.takeIf { it.isNotEmpty() } ?: scene.statusText.trim()
    return VitalityDisplayRules.userFacingTextStatus(projectedText).ifBlank {
        RoomPresenceRules.fallbackStatusText(scene.primaryState)
    }
}

internal fun roomPrimaryAction(state: RoomHostUiState): RoomDockAction? = when (state) {
    is RoomHostUiState.Ready ->
        if (state.isRefreshing || state.scene.isOffline) RoomDockAction.HISTORY else state.scene.primaryDockAction
    is RoomHostUiState.Offline -> RoomDockAction.HISTORY
    is RoomHostUiState.Error -> state.retainedScene?.let { RoomDockAction.HISTORY }
    is RoomHostUiState.Empty, RoomHostUiState.Loading -> null
}

internal fun roomDockActionAvailable(
    action: RoomDockAction,
    hasChat: Boolean,
    hasSocial: Boolean = false,
    hasRecall: Boolean = false,
): Boolean = when (action) {
    RoomDockAction.CHAT, RoomDockAction.HISTORY -> hasChat
    RoomDockAction.SOCIAL -> hasSocial
    RoomDockAction.RECALL -> hasRecall
}
