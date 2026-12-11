package com.kelin.app.domain.model

/**
 * Read-only growth stage projection (A6-T01 / A6-T04).
 * Image follows [stageImageKey]; title follows [stage] — both from server, never derived.
 * [stageImageIsPlaceholder] when key/asset missing → safe whelp placeholder.
 */
data class GrowthStageModel(
    val stage: SpiritStage,
    val stageTitle: String,
    val stageImageKey: StageImageKey,
    val stageImageName: String,
    val spiritName: String,
    val stageImageIsPlaceholder: Boolean = false,
)
