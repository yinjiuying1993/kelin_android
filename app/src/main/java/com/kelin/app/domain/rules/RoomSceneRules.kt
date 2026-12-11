package com.kelin.app.domain.rules

import com.kelin.app.domain.model.RoomCanvasLayer
import com.kelin.app.domain.model.RoomLetter
import com.kelin.app.domain.model.RoomSceneModel
import com.kelin.app.domain.model.RoomSnapshot
import com.kelin.app.domain.model.Spirit
import com.kelin.app.domain.model.StageImageKey
import com.kelin.app.domain.model.toSpiritStatus

/**
 * Builds the room scene for Host canvas layers.
 * Does not settle presence or invent weather/motion/light layers.
 */
object RoomSceneRules {
    fun makeScene(
        spirit: Spirit,
        room: RoomSnapshot?,
        isOffline: Boolean,
    ): RoomSceneModel {
        val spiritStatus = spirit.status.toSpiritStatus()
        val roomStatus = room?.status?.toSpiritStatus()
        val primary = RoomPresenceRules.displayedStatus(room = roomStatus, spirit = spiritStatus)
        val statusText = room?.textStatus
            ?.takeIf { it.isNotBlank() }
            ?: RoomPresenceRules.fallbackStatusText(primary)
        return RoomSceneModel(
            primaryState = primary,
            isOffline = isOffline,
            title = RoomPresenceRules.title(primary, spirit.name),
            statusText = statusText,
            offlineBannerText = OfflinePresentationRules.bannerText(isOffline),
            letter = primaryLetter(room?.letterKey),
            spiritVisible = RoomPresenceRules.spiritVisible(primary),
            primaryDockAction = RoomPresenceRules.primaryDockAction(primary, isOffline),
            stageImageName = stageImageName(room?.stageImageKey),
        )
    }

    fun stageImageName(key: StageImageKey?): String =
        GrowthResourcePlaceholderRules.resolve(key).resourceName

    fun primaryLetter(letterKey: String?): RoomLetter? {
        val key = letterKey?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return RoomLetter(
            titleKey = key,
            displayTitle = localizedLetterTitle(key),
        )
    }

    private fun localizedLetterTitle(titleKey: String): String = when (titleKey) {
        "lost_recall", "room.letter.lost" -> "我想起那盏坏掉的灯。"
        "study_pact" -> "共学回讲"
        "away_visit", "room.letter.visit" -> "有客来过"
        "care_in_app", "room.letter.care" -> "它想你了"
        "pact_ready", "room.letter.pact" -> "今天的约定"
        "promise_due", "room.letter.promise" -> "之前的约定到期了"
        else -> "有一张新字条"
    }

    fun assertNoLegacyEnvironmentLayers(layerNames: Collection<String>) {
        for (name in layerNames) {
            val lower = name.lowercase()
            require(RoomCanvasLayer.forbiddenLegacyLayers.none { lower.contains(it) }) {
                "room canvas must not include legacy layer $name"
            }
        }
    }
}
