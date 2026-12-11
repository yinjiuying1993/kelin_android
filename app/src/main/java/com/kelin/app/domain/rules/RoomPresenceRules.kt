package com.kelin.app.domain.rules

import com.kelin.app.domain.model.RoomDockAction
import com.kelin.app.domain.model.SpiritStatus

/**
 * A3-T01/T03: read-only presence display mapping.
 * Priority matches product / iOS RoomRules: lost > study > away > home.
 * Never derives the next status from lastInteractAt / elapsed hours.
 */
object RoomPresenceRules {
    val priority: List<SpiritStatus> = listOf(
        SpiritStatus.LOST,
        SpiritStatus.STUDY,
        SpiritStatus.AWAY,
        SpiritStatus.HOME,
    )

    fun resolvePrimaryState(status: SpiritStatus): SpiritStatus = status

    fun resolvePrimaryState(from: List<SpiritStatus>): SpiritStatus {
        for (state in priority) {
            if (state in from) return state
        }
        return from.firstOrNull() ?: SpiritStatus.HOME
    }

    fun displayedStatus(room: SpiritStatus?, spirit: SpiritStatus): SpiritStatus {
        if (room == null) return spirit
        return resolvePrimaryState(listOf(room, spirit))
    }

    fun title(forStatus: SpiritStatus, spiritName: String): String = when (forStatus) {
        SpiritStatus.HOME -> spiritName
        SpiritStatus.STUDY -> "它出去学了"
        SpiritStatus.AWAY -> "它去了朋友家"
        SpiritStatus.LOST -> "它不在"
    }

    fun fallbackStatusText(forStatus: SpiritStatus): String = when (forStatus) {
        SpiritStatus.HOME -> "在家"
        SpiritStatus.STUDY -> "它出去学了"
        SpiritStatus.AWAY -> "它去了朋友家"
        SpiritStatus.LOST -> "房间里还留着一点温度"
    }

    fun spiritVisible(forStatus: SpiritStatus): Boolean = forStatus == SpiritStatus.HOME

    /** Offline overlays history; lost maps to recall guide, never local countdown settle. */
    fun primaryDockAction(forStatus: SpiritStatus, isOffline: Boolean): RoomDockAction {
        if (isOffline) return RoomDockAction.HISTORY
        return when (forStatus) {
            SpiritStatus.HOME -> RoomDockAction.CHAT
            SpiritStatus.STUDY -> RoomDockAction.CHAT
            SpiritStatus.AWAY -> RoomDockAction.SOCIAL
            SpiritStatus.LOST -> RoomDockAction.RECALL
        }
    }

    fun dockActionTitle(action: RoomDockAction): String = when (action) {
        RoomDockAction.CHAT -> "说话"
        RoomDockAction.SOCIAL -> "看行程"
        RoomDockAction.RECALL -> "叫它回来"
        RoomDockAction.HISTORY -> "查看历史"
    }
}
