package com.kelin.app.domain.model

/** Why a stage image fell back to the placeholder (A6-T04). */
enum class StageImagePlaceholderReason {
    MISSING_KEY,
    UNKNOWN_KEY,
    ASSET_UNAVAILABLE,
}

/**
 * Resolved stage sprite name for Compose / Room canvas.
 * [isPlaceholder] true means UI must show the safe default, not invent from stage/traits.
 */
data class ResolvedStageImage(
    val resourceName: String,
    val sourceKey: StageImageKey?,
    val isPlaceholder: Boolean,
    val reason: StageImagePlaceholderReason? = null,
)
