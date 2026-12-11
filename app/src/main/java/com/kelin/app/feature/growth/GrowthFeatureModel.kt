package com.kelin.app.feature.growth

import com.kelin.app.core.session.SessionSnapshotReader
import com.kelin.app.domain.model.GrowthStageModel
import com.kelin.app.domain.model.GrowthTraitsFacts
import com.kelin.app.domain.model.GrowthTraitsModel
import com.kelin.app.domain.model.SpiritStage
import com.kelin.app.domain.model.StageImageKey
import com.kelin.app.domain.rules.GrowthPresentationRules
import com.kelin.app.domain.rules.GrowthTraitsPresentationRules

/**
 * Growth display (A6-T01 stage / A6-T02 traits).
 * Stage comes from SessionStore. Traits only via full server [GrowthTraitsFacts] replace.
 * SpiritPublic wire does not yet expose trait scores (S6 SHA 待核实).
 */
class GrowthFeatureModel(
    private val session: SessionSnapshotReader,
) {
    val snapshotVersion: Int
        get() = session.snapshotVersion

    val stageModel: GrowthStageModel?
        get() = GrowthPresentationRules.fromSnapshot(session.snapshot)

    val stage: SpiritStage?
        get() = stageModel?.stage

    val stageTitle: String?
        get() = stageModel?.stageTitle

    val stageImageKey: StageImageKey?
        get() = stageModel?.stageImageKey

    val stageImageName: String?
        get() = stageModel?.stageImageName

    val stageImageIsPlaceholder: Boolean
        get() = stageModel?.stageImageIsPlaceholder == true

    val spiritName: String?
        get() = stageModel?.spiritName

    var traitsFacts: GrowthTraitsFacts? = null
        private set

    val traitsModel: GrowthTraitsModel?
        get() = traitsFacts?.let(GrowthTraitsPresentationRules::make)

    /**
     * Replace trait / cognition facts with an authoritative server snapshot.
     * Never merge partial local deltas.
     */
    fun applyServerTraits(facts: GrowthTraitsFacts) {
        traitsFacts = GrowthTraitsPresentationRules.validateFacts(facts)
    }

    fun clearTraits() {
        traitsFacts = null
    }
}
