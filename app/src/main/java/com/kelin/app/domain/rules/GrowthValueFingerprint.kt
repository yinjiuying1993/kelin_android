package com.kelin.app.domain.rules

import com.kelin.app.core.session.SessionStore
import com.kelin.app.domain.model.GrowthTraitsFacts
import com.kelin.app.domain.model.SpiritStage
import com.kelin.app.domain.model.StageImageKey
import com.kelin.app.feature.growth.GrowthFeatureModel

/**
 * Snapshot of growth-facing fields for A6-T05 immutability regression.
 * Compare before/after Feature interactions; only [SessionStore.apply] may change store fields.
 */
data class GrowthValueFingerprint(
    val snapshotVersion: Int,
    val stage: SpiritStage?,
    val stageImageKey: StageImageKey?,
    val spiritName: String?,
    val spiritVersion: Int?,
    val traitsFacts: GrowthTraitsFacts?,
) {
    companion object {
        fun capture(
            store: SessionStore,
            growth: GrowthFeatureModel? = null,
        ): GrowthValueFingerprint {
            val spirit = store.snapshot?.spirit
            val room = store.snapshot?.room
            return GrowthValueFingerprint(
                snapshotVersion = store.snapshotVersion,
                stage = spirit?.stage,
                stageImageKey = room?.stageImageKey,
                spiritName = spirit?.name,
                spiritVersion = spirit?.version,
                traitsFacts = growth?.traitsFacts,
            )
        }
    }
}
