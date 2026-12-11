package com.kelin.app.domain.rules

import com.kelin.app.domain.model.QuotaUsage

/**
 * A7-T01: feed success must not invent local vitality / quota deltas.
 * Only SessionStore authoritative patch may change numbers.
 */
object FeedSettlementBan {
    fun decrementQuotaLocally(current: QuotaUsage): Nothing {
        error(
            "client must not decrement quota locally" +
                " (capability=${current.capability} used=${current.used}); apply server quotas only",
        )
    }

    fun bumpUsedLocally(current: QuotaUsage, delta: Int = 1): Nothing {
        error(
            "client must not bump quota used locally" +
                " (capability=${current.capability} used=${current.used} delta=$delta);" +
                " apply server quotas only",
        )
    }

    fun increaseBondFromFeed(current: Int, delta: Int = 1): Nothing {
        ClientSettlementBan.increaseBond(current, delta)
    }

    fun applyOptimisticHunger(current: Int, delta: Int): Nothing {
        ClientSettlementBan.adjustHunger(current, delta)
    }

    fun applyOptimisticMood(current: Int, delta: Int): Nothing {
        ClientSettlementBan.adjustMood(current, delta)
    }
}
