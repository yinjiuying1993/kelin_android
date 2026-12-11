package com.kelin.app.domain.rules

import com.kelin.app.domain.model.RoomDockAction
import com.kelin.app.domain.model.SpiritStatus

/**
 * A3-T04: offline is a network overlay, never a fifth presence state.
 * Cached room snapshot stays on screen; banner explains the connection gap.
 */
object OfflinePresentationRules {
    const val roomBanner: String = "连不上，房间还在"
    const val retryHint: String = "再试一次"

    fun bannerText(isOffline: Boolean): String? =
        if (isOffline) roomBanner else null

    fun keepsCachedSnapshot(
        isOffline: Boolean,
        hasCachedSnapshot: Boolean,
    ): Boolean = isOffline && hasCachedSnapshot

    /**
     * Offline must not rewrite presence. Callers keep the last server status.
     */
    fun primaryStatusUnchanged(
        beforeOffline: SpiritStatus,
        whileOffline: SpiritStatus,
    ): Boolean = beforeOffline == whileOffline

    fun dockActionWhileOffline(status: SpiritStatus): RoomDockAction =
        RoomPresenceRules.primaryDockAction(status, isOffline = true)
}
