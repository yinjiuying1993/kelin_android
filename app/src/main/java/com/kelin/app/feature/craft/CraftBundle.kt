package com.kelin.app.feature.craft

import com.kelin.app.core.session.SessionSnapshotReader
import com.kelin.app.data.craft.CraftService
import com.kelin.app.data.v3.V3ClientIdStore
import com.kelin.app.domain.model.SpiritStage
import com.kelin.app.domain.rules.V3SpiritGateRules
import java.util.UUID

/**
 * Per-owner craft services for the Compose host (A15-T02).
 * Feature models share one [V3ClientIdStore] so create / patch / delete keep stable ids.
 */
class CraftBundle(
    val session: SessionSnapshotReader,
    val service: CraftService,
    val clientIds: V3ClientIdStore,
    val accountUserId: UUID,
) {
    val feature: CraftFeatureModel = CraftFeatureModel(
        session = session,
        craftService = service,
        clientIds = clientIds,
        accountUserId = accountUserId,
    )

    fun hasSpirit(): Boolean = V3SpiritGateRules.hasSpirit(session.snapshot)

    fun spiritName(): String = session.snapshot?.spirit?.name?.takeIf { it.isNotBlank() } ?: "寄灵"

    fun spiritStage(): SpiritStage = session.snapshot?.spirit?.stage ?: SpiritStage.WHELP

    fun detail(craftId: UUID): CraftSkillDetailModel = CraftSkillDetailModel(
        craftId = craftId,
        session = session,
        craftService = service,
        clientIds = clientIds,
        accountUserId = accountUserId,
    )

    fun selfTest(craftId: UUID?): CraftSelfTestModel = CraftSelfTestModel(
        craftId = craftId,
        session = session,
        craftService = service,
    )

    fun redeem(): CraftRedeemModel = CraftRedeemModel(
        session = session,
        craftService = service,
    )

    fun teachForm(): TeachSkillFormModel = TeachSkillFormModel(feature)
}
