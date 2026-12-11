package com.kelin.app.domain.rules

import com.kelin.app.domain.model.SpiritStage
import com.kelin.app.domain.model.StageImageKey
import com.kelin.app.domain.model.TraitDimension

/**
 * A6-T03: client must never evolve / derive spirit stage or stage_image_key.
 * Formation thresholds live only on the server growth module.
 * These APIs hard-fail so tests can lock "bond>=20 → 成形" and similar local guesses.
 */
object GrowthStageDerivationBan {
    /** Documented server thresholds — not for client evaluation. */
    const val SERVER_FORMED_BOND_THRESHOLD: Int = 20
    const val SERVER_AWAKE_BOND_THRESHOLD: Int = 50
    const val SERVER_FORMED_ACTIVE_TYPE_COUNT: Int = 3

    fun deriveStageFromBond(
        bond: Int,
        activeMemoryTypeCount: Int = 0,
    ): Nothing {
        reject(
            reason = "derive stage from bond/memory stats",
            detail = "bond=$bond activeTypes=$activeMemoryTypeCount",
        )
    }

    fun deriveStageImageFromStage(stage: SpiritStage): Nothing {
        reject(
            reason = "map stage_image_key from spirit.stage",
            detail = "stage=$stage",
        )
    }

    fun deriveStageImageFromTraits(
        traits: Map<TraitDimension, Int>,
    ): Nothing {
        reject(
            reason = "map stage_image_key from traits",
            detail = "traits=$traits",
        )
    }

    fun advanceStageByElapsed(
        elapsedHours: Long,
    ): Nothing {
        reject(
            reason = "advance stage by elapsed time",
            detail = "elapsedHours=$elapsedHours",
        )
    }

    fun purchaseStageUpgrade(
        target: SpiritStage,
    ): Nothing {
        reject(
            reason = "purchase / pay to unlock stage",
            detail = "target=$target",
        )
    }

    fun evaluateEvolution(
        current: SpiritStage,
        bond: Int,
        hasKnowledgeGrowth: Boolean,
        hasLifeExperience: Boolean,
    ): Nothing {
        reject(
            reason = "evaluate evolution locally",
            detail = "current=$current bond=$bond knowledge=$hasKnowledgeGrowth life=$hasLifeExperience",
        )
    }

    fun setStageImageLocally(key: StageImageKey): Nothing {
        reject(
            reason = "set stage_image_key locally",
            detail = "key=$key",
        )
    }

    private fun reject(
        reason: String,
        detail: String,
    ): Nothing {
        error(
            "client must not $reason ($detail); apply server stage / stage_image_key patch only",
        )
    }
}
