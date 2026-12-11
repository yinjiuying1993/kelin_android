package com.kelin.app.domain.rules

import com.kelin.app.domain.model.CraftTreasury
import java.util.UUID

/**
 * Doll redeem gap from the account total (A3X-T04).
 * The line is 1000, matching the server redeem constant.
 * A skill's points_to_next is a rank step and is not used here.
 */
object CraftPresentationRules {
    const val REDEEM_THRESHOLD: Int = 1000

    fun redeemGap(totalPoints: Int): Int = maxOf(0, REDEEM_THRESHOLD - totalPoints)

    fun parseCraftId(raw: String): UUID? = runCatching { UUID.fromString(raw) }.getOrNull()

    fun treasury(totalPoints: Int): CraftTreasury = CraftTreasury(
        points = totalPoints,
        redeemThreshold = REDEEM_THRESHOLD,
        redeemGap = redeemGap(totalPoints),
    )
}
