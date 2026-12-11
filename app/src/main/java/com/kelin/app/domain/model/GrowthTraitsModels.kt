package com.kelin.app.domain.model

/** Five personality dimensions (server wire keys). */
enum class TraitDimension {
    CLOSENESS,
    CURIOSITY,
    SHARPNESS,
    NOCTURNAL,
    STUBBORN,
}

/** Band for 0–100 trait scores (A6-T02). */
enum class TraitBand {
    LOW,
    MID,
    HIGH,
}

/** Cognition readiness tiers from growth rules. */
enum class CognitionTier {
    INTRO,
    FAMILIAR,
    MASTERED,
}

/** Authoritative server trait / cognition facts. Scores are 0–100. */
data class GrowthTraitsFacts(
    val closeness: Int,
    val curiosity: Int,
    val sharpness: Int,
    val nocturnal: Int,
    val stubborn: Int,
    val cognition: CognitionTier,
) {
    fun score(dimension: TraitDimension): Int =
        when (dimension) {
            TraitDimension.CLOSENESS -> closeness
            TraitDimension.CURIOSITY -> curiosity
            TraitDimension.SHARPNESS -> sharpness
            TraitDimension.NOCTURNAL -> nocturnal
            TraitDimension.STUBBORN -> stubborn
        }
}

data class TraitDisplayRow(
    val dimension: TraitDimension,
    val title: String,
    val score: Int,
    val band: TraitBand,
    val bandTitle: String,
)

data class GrowthTraitsModel(
    val rows: List<TraitDisplayRow>,
    val cognition: CognitionTier,
    val cognitionTitle: String,
)
