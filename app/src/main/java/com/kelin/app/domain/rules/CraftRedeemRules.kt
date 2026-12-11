package com.kelin.app.domain.rules

/**
 * Redeem contact is the server `eligible` flag (A3X-T08).
 * Points only fill the gap line. They do not turn the flag on.
 */
object CraftRedeemRules {
    fun allowsContact(eligible: Boolean): Boolean = eligible

    fun contactTitle(eligible: Boolean, redeemed: Boolean): String = when {
        redeemed -> "已完成玩偶兑付"
        eligible -> "联系客服兑付"
        else -> "联系客服兑付 (需满 ${CraftPresentationRules.REDEEM_THRESHOLD} 分)"
    }

    fun statusLabel(eligible: Boolean, redeemed: Boolean): String = when {
        redeemed -> "已兑付"
        eligible -> "已解锁"
        else -> "未解锁"
    }
}
