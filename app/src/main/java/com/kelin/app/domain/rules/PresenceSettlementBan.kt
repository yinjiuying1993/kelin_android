package com.kelin.app.domain.rules

import com.kelin.app.domain.model.SpiritStatus

/**
 * A3-T05: presence changes only arrive via server snapshot/patch.
 * Local 18h / 72h / lastInteract elapsed must never rewrite destination.
 */
object PresenceSettlementBan {
    fun advanceByElapsedHours(
        current: SpiritStatus,
        elapsedHours: Long,
    ): Nothing {
        reject(
            action = "advanceByElapsedHours",
            detail = "current=$current elapsedHours=$elapsedHours",
        )
    }

    fun settleAwayIfIdle18h(
        current: SpiritStatus,
        idleHours: Long,
    ): Nothing {
        reject(
            action = "settleAwayIfIdle18h",
            detail = "current=$current idleHours=$idleHours",
        )
    }

    fun settleLostIfIdle72h(
        current: SpiritStatus,
        idleHours: Long,
    ): Nothing {
        reject(
            action = "settleLostIfIdle72h",
            detail = "current=$current idleHours=$idleHours",
        )
    }

    fun setStatusFromLastInteractAt(
        current: SpiritStatus,
        lastInteractEpochMillis: Long,
        nowEpochMillis: Long,
    ): Nothing {
        reject(
            action = "setStatusFromLastInteractAt",
            detail = "current=$current lastInteract=$lastInteractEpochMillis now=$nowEpochMillis",
        )
    }

    private fun reject(action: String, detail: String): Nothing {
        error(
            "client must not settle presence locally via $action ($detail); " +
                "apply server patch only",
        )
    }
}
