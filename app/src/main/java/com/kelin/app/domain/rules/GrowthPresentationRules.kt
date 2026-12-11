package com.kelin.app.domain.rules

import com.kelin.app.domain.model.BootstrapSnapshot
import com.kelin.app.domain.model.GrowthStageModel
import com.kelin.app.domain.model.ResolvedStageImage
import com.kelin.app.domain.model.RoomSnapshot
import com.kelin.app.domain.model.Spirit
import com.kelin.app.domain.model.SpiritStage
import com.kelin.app.domain.model.StageImageKey

/**
 * Stage / stage_image_key display only (A6-T01).
 * Image key is authoritative for the stage sprite; spirit.stage is for title copy.
 * Missing keys use [GrowthResourcePlaceholderRules] (A6-T04).
 * Never invent stage from bond / traits / mood / elapsed time
 * (hard-fail APIs: [GrowthStageDerivationBan], A6-T03).
 */
object GrowthPresentationRules {
    fun stageTitle(stage: SpiritStage): String =
        when (stage) {
            SpiritStage.WHELP -> "幼灵"
            SpiritStage.FORMED -> "成形期"
            SpiritStage.AWAKE -> "觉醒"
        }

    fun stageImageName(key: StageImageKey): String =
        GrowthResourcePlaceholderRules.resourceName(key)

    fun wireImageKey(key: StageImageKey): String = stageImageName(key)

    fun resolveStageImage(key: StageImageKey?): ResolvedStageImage =
        GrowthResourcePlaceholderRules.resolve(key)

    fun make(
        spirit: Spirit,
        room: RoomSnapshot,
    ): GrowthStageModel {
        val image = resolveStageImage(room.stageImageKey)
        return GrowthStageModel(
            stage = spirit.stage,
            stageTitle = stageTitle(spirit.stage),
            stageImageKey = image.sourceKey ?: room.stageImageKey,
            stageImageName = image.resourceName,
            spiritName = spirit.name,
            stageImageIsPlaceholder = image.isPlaceholder,
        )
    }

    fun fromSnapshot(snapshot: BootstrapSnapshot?): GrowthStageModel? {
        val spirit = snapshot?.spirit ?: return null
        val room = snapshot.room ?: return null
        return make(spirit = spirit, room = room)
    }

    /**
     * Growth image must follow [StageImageKey], even when spirit.stage disagrees.
     * Used by tests to lock "no client stage derivation".
     */
    fun imageFollowsKeyNotStage(
        key: StageImageKey,
        stage: SpiritStage,
    ): String {
        // stage is intentionally unused — image never comes from enum alone.
        @Suppress("UNUSED_PARAMETER")
        val ignored = stage
        return stageImageName(key)
    }
}
