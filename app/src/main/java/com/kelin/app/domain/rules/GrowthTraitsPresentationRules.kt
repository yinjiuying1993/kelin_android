package com.kelin.app.domain.rules

import com.kelin.app.domain.model.CognitionTier
import com.kelin.app.domain.model.GrowthTraitsFacts
import com.kelin.app.domain.model.GrowthTraitsModel
import com.kelin.app.domain.model.TraitBand
import com.kelin.app.domain.model.TraitDimension
import com.kelin.app.domain.model.TraitDisplayRow

/**
 * Read-only five-trait + cognition display (A6-T02).
 * Scores must already be server-settled; never invent deltas or slider edits.
 */
object GrowthTraitsPresentationRules {
    val displayOrder: List<TraitDimension> = listOf(
        TraitDimension.CLOSENESS,
        TraitDimension.CURIOSITY,
        TraitDimension.SHARPNESS,
        TraitDimension.NOCTURNAL,
        TraitDimension.STUBBORN,
    )

    fun requireScore(score: Int): Int {
        require(score in 0..100) { "trait score must be 0–100" }
        return score
    }

    fun bandFor(score: Int): TraitBand {
        val clamped = requireScore(score)
        return when {
            clamped <= 39 -> TraitBand.LOW
            clamped <= 69 -> TraitBand.MID
            else -> TraitBand.HIGH
        }
    }

    fun bandTitle(band: TraitBand): String =
        when (band) {
            TraitBand.LOW -> "低"
            TraitBand.MID -> "中"
            TraitBand.HIGH -> "高"
        }

    fun dimensionTitle(dimension: TraitDimension): String =
        when (dimension) {
            TraitDimension.CLOSENESS -> "亲近"
            TraitDimension.CURIOSITY -> "好奇"
            TraitDimension.SHARPNESS -> "锋利"
            TraitDimension.NOCTURNAL -> "夜行"
            TraitDimension.STUBBORN -> "固执"
        }

    fun wireKey(dimension: TraitDimension): String =
        when (dimension) {
            TraitDimension.CLOSENESS -> "closeness"
            TraitDimension.CURIOSITY -> "curiosity"
            TraitDimension.SHARPNESS -> "sharpness"
            TraitDimension.NOCTURNAL -> "nocturnal"
            TraitDimension.STUBBORN -> "stubborn"
        }

    fun cognitionTitle(tier: CognitionTier): String =
        when (tier) {
            CognitionTier.INTRO -> "刚接触"
            CognitionTier.FAMILIAR -> "熟悉"
            CognitionTier.MASTERED -> "掌握"
        }

    fun validateFacts(facts: GrowthTraitsFacts): GrowthTraitsFacts {
        requireScore(facts.closeness)
        requireScore(facts.curiosity)
        requireScore(facts.sharpness)
        requireScore(facts.nocturnal)
        requireScore(facts.stubborn)
        return facts
    }

    fun make(facts: GrowthTraitsFacts): GrowthTraitsModel {
        val valid = validateFacts(facts)
        val rows = displayOrder.map { dimension ->
            val score = valid.score(dimension)
            val band = bandFor(score)
            TraitDisplayRow(
                dimension = dimension,
                title = dimensionTitle(dimension),
                score = score,
                band = band,
                bandTitle = bandTitle(band),
            )
        }
        return GrowthTraitsModel(
            rows = rows,
            cognition = valid.cognition,
            cognitionTitle = cognitionTitle(valid.cognition),
        )
    }
}

/**
 * Hard fail for optimistic trait edits (mirrors [ClientSettlementBan]).
 */
object GrowthTraitsSettlementBan {
    fun adjustTrait(
        dimension: TraitDimension,
        current: Int,
        delta: Int,
    ): Nothing {
        error(
            "client must not settle trait ${GrowthTraitsPresentationRules.wireKey(dimension)} " +
                "locally (current=$current delta=$delta); apply server facts only",
        )
    }

    fun setTraitLocally(
        dimension: TraitDimension,
        value: Int,
    ): Nothing {
        error(
            "client must not set trait ${GrowthTraitsPresentationRules.wireKey(dimension)} " +
                "locally to $value; apply server facts only",
        )
    }

    fun setCognitionLocally(tier: CognitionTier): Nothing {
        error("client must not set cognition locally to $tier; apply server facts only")
    }
}
