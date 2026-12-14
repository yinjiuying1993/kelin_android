package com.kelin.app.feature.room

import com.kelin.app.core.error.AppError
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.domain.model.RecallMutationError
import com.kelin.app.domain.model.RoomDockAction
import com.kelin.app.domain.model.RoomFourPiece
import com.kelin.app.domain.model.RoomLetter
import com.kelin.app.domain.model.RoomSceneModel
import com.kelin.app.domain.model.SpiritStatus
import com.kelin.app.domain.rules.VitalityDisplayRules
import com.kelin.app.feature.launch.RoomTab

/**
 * Pure Kotlin parity rules for iOS Room / Home presentation, dock, crossfade, and recall.
 */
object RoomHomeRules {
    const val FOREGROUND_REFRESH_INTERVAL_MS: Long = 0L
    const val CROSSFADE_DURATION_MS: Int = 350
    const val AWAY_FALLBACK_NOTE: String = "去看看守灯的那只，天亮前回来。"

    private val hiddenLetterKeys: Set<String> = setOf(
        "promise_due",
        "room.letter.promise",
    )

    /** Top bar subtitle: strips raw status keys (`home` / `away` / `study` / `lost`). */
    fun topBarSubtitle(scene: RoomSceneModel, fourPiece: RoomFourPiece?): String {
        val raw = fourPiece?.textStatus?.trim()?.takeIf { it.isNotEmpty() } ?: scene.statusText.trim()
        return VitalityDisplayRules.userFacingTextStatus(raw).trim()
    }

    /** Presence short copy between canvas and dock; only `.study` renders a line. */
    fun presenceShortCopy(primaryState: SpiritStatus): String? = when (primaryState) {
        SpiritStatus.STUDY -> "它在学。"
        SpiritStatus.HOME, SpiritStatus.AWAY, SpiritStatus.LOST -> null
    }

    /** Room paper note mapping matching iOS `RoomRules.mapLetter(_:)` (omits promise_due). */
    fun visiblePaperNoteLetter(letterKey: String?): RoomLetter? {
        val key = letterKey?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (key in hiddenLetterKeys) return null
        val displayTitle = when (key) {
            "lost_recall", "room.letter.lost" -> "我想起那盏坏掉的灯。"
            "study_pact" -> "共学回讲"
            "away_visit", "room.letter.visit" -> "有客来过"
            "care_in_app", "room.letter.care" -> "它想你了"
            "pact_ready", "room.letter.pact" -> "今天的约定"
            else -> key
        }
        return RoomLetter(titleKey = key, displayTitle = displayTitle)
    }

    /** Filters promise_due out of an already-projected RoomLetter for the Room paper note surface. */
    fun visiblePaperNoteLetter(letter: RoomLetter?): RoomLetter? =
        letter?.let { visiblePaperNoteLetter(it.titleKey) }

    /** Body copy shown inside the `.away` folded paper note card. */
    fun awayCardBodyText(letter: RoomLetter?): String {
        val title = visiblePaperNoteLetter(letter)?.displayTitle?.trim().orEmpty()
        return if (title.isNotEmpty() && title != "有客来过") {
            "“$title”"
        } else {
            "“$AWAY_FALLBACK_NOTE”"
        }
    }

    /** Fallback letter when opening `RoomPaperNoteSheet` without an active server letter. */
    fun sheetFallbackLetter(letter: RoomLetter?): RoomLetter =
        visiblePaperNoteLetter(letter) ?: RoomLetter(
            titleKey = "away_visit",
            displayTitle = AWAY_FALLBACK_NOTE,
        )
}

internal object RoomDockRules {
    /** Dynamic first-slot label matching iOS `RoomDockView`. */
    fun primarySlotTitle(action: RoomDockAction): String = when (action) {
        RoomDockAction.CHAT, RoomDockAction.SOCIAL -> "房间"
        RoomDockAction.RECALL -> "叫它回来"
        RoomDockAction.HISTORY -> "查看历史"
    }

    /** First slot is highlighted only on Room tab when not in `.away` (`.social`) mode. */
    fun isPrimarySlotHighlighted(selectedTab: RoomTab, primaryAction: RoomDockAction): Boolean =
        selectedTab == RoomTab.ROOM && primaryAction != RoomDockAction.SOCIAL

    fun isTabHighlighted(selectedTab: RoomTab, tab: RoomTab): Boolean =
        selectedTab == tab
}

data class RoomSceneVisualIdentity(
    val primaryState: SpiritStatus,
    val title: String,
    val statusText: String,
    val letter: RoomLetter?,
    val spiritVisible: Boolean,
    val stageImageName: String,
) {
    companion object {
        fun from(scene: RoomSceneModel, fourPiece: RoomFourPiece? = null): RoomSceneVisualIdentity =
            RoomSceneVisualIdentity(
                primaryState = scene.primaryState,
                title = scene.title,
                statusText = RoomHomeRules.topBarSubtitle(scene, fourPiece),
                letter = RoomHomeRules.visiblePaperNoteLetter(fourPiece?.letter ?: scene.letter),
                spiritVisible = scene.spiritVisible,
                stageImageName = roomStageName(scene, fourPiece),
            )
    }
}

object RoomRefreshRules {
    fun shouldCrossFade(
        previous: RoomSceneVisualIdentity?,
        next: RoomSceneVisualIdentity,
        animated: Boolean,
    ): Boolean = animated && previous != null && previous != next
}

object RoomRecallRules {
    /** Matches iOS `V3WriteMutationRules.isRetryableWithoutNewClientID`. */
    fun isRetryableWithoutNewClientId(error: RecallMutationError): Boolean = when (error) {
        RecallMutationError.NetworkUnavailable,
        RecallMutationError.RateLimited,
        -> true
        RecallMutationError.InvalidInput,
        RecallMutationError.NotAllowed,
        RecallMutationError.NotLost,
        RecallMutationError.SpiritNotAway,
        RecallMutationError.OfflineBlocked,
        RecallMutationError.Conflict,
        RecallMutationError.Unknown,
        -> false
    }

    fun errorMessage(error: RecallMutationError): String = when (error) {
        RecallMutationError.SpiritNotAway -> ErrorCopy.app(AppError.SpiritNotAway).message
        RecallMutationError.NotLost -> ErrorCopy.app(AppError.SpiritNotLost).message
        RecallMutationError.NetworkUnavailable,
        RecallMutationError.OfflineBlocked,
        -> ErrorCopy.app(AppError.NetworkUnavailable).message
        RecallMutationError.RateLimited -> ErrorCopy.app(AppError.RateLimited).message
        RecallMutationError.Conflict -> ErrorCopy.app(AppError.Conflict).message
        RecallMutationError.InvalidInput,
        RecallMutationError.NotAllowed,
        -> ErrorCopy.app(AppError.RecallSourceInvalid).message
        RecallMutationError.Unknown -> ErrorCopy.app(AppError.Unknown("")).message
    }
}
