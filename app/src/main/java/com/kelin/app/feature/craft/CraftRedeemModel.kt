package com.kelin.app.feature.craft

import com.kelin.app.core.error.AppError
import com.kelin.app.core.session.SessionSnapshotReader
import com.kelin.app.data.craft.CraftService
import com.kelin.app.domain.model.CraftRedeemStatus
import com.kelin.app.domain.model.CraftRequestException
import com.kelin.app.domain.model.CraftTreasury
import com.kelin.app.domain.rules.CraftPresentationRules
import com.kelin.app.domain.rules.CraftRedeemRules
import com.kelin.app.domain.rules.V3SpiritGateCopy
import com.kelin.app.domain.rules.V3SpiritGateRules

/**
 * Read redeem eligibility (A3X-T08).
 * Contact follows `eligible`. The client does not mark a spirit redeemed.
 */
class CraftRedeemModel(
    private val session: SessionSnapshotReader,
    private val craftService: CraftService? = null,
    var isOffline: Boolean = false,
) {
    var status: CraftRedeemStatus? = null
        private set

    var loadError: AppError? = null
        private set

    var statusMessage: String? = null
        private set

    val treasury: CraftTreasury
        get() = CraftPresentationRules.treasury(status?.totalPoints ?: 0)

    val isEligibleForContact: Boolean
        get() = status?.let { CraftRedeemRules.allowsContact(it.eligible) } == true

    val hasCompletedRedeem: Boolean
        get() = status?.redeemed == true

    val contactTitle: String
        get() = CraftRedeemRules.contactTitle(
            eligible = status?.eligible == true,
            redeemed = status?.redeemed == true,
        )

    val statusLabel: String
        get() = CraftRedeemRules.statusLabel(
            eligible = status?.eligible == true,
            redeemed = status?.redeemed == true,
        )

    suspend fun load() {
        loadError = null
        if (!V3SpiritGateRules.hasSpirit(session.snapshot)) {
            status = null
            statusMessage = V3SpiritGateCopy.craftBlocked.title
            return
        }
        if (isOffline) {
            loadError = AppError.NetworkUnavailable
            statusMessage = null
            return
        }
        try {
            status = requireService().fetchRedeemStatus()
            statusMessage = null
        } catch (error: CraftRequestException) {
            loadError = error.error
            status = null
        }
    }

    private fun requireService(): CraftService = requireNotNull(craftService)
}
