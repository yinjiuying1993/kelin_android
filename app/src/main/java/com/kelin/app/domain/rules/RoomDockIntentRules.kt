package com.kelin.app.domain.rules

import com.kelin.app.domain.model.RoomDockAction
import com.kelin.app.domain.model.RoomUserIntent

/** Map dock primary CTA → user intent only (A4-T04). */
object RoomDockIntentRules {
    fun intentForPrimary(action: RoomDockAction): RoomUserIntent = when (action) {
        RoomDockAction.CHAT -> RoomUserIntent.OpenChat
        RoomDockAction.RECALL -> RoomUserIntent.OpenRecallGuide
        RoomDockAction.SOCIAL -> RoomUserIntent.OpenSocial
        RoomDockAction.HISTORY -> RoomUserIntent.OpenHistory
    }

    fun tabIntents(): List<RoomUserIntent> = listOf(
        RoomUserIntent.OpenCraft,
        RoomUserIntent.OpenAsk,
        RoomUserIntent.OpenWizard,
    )
}
