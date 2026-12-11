package com.kelin.app.domain.rules

/**
 * A7-T02: completing a promise must not invent local bond (+5).
 * Only SessionStore authoritative patch may change spirit.
 */
object PromiseSettlementBan {
    fun increaseBondOnComplete(current: Int, delta: Int = 5): Nothing {
        ClientSettlementBan.increaseBond(current, delta)
    }

    fun markCompletedLocally(): Nothing {
        error("client must not mark promise completed locally; apply server patch only")
    }

    fun markCancelledLocally(): Nothing {
        error("client must not mark promise cancelled locally; apply server patch only")
    }
}
