package com.kelin.app.feature.room

import com.kelin.app.core.session.SessionSnapshotReader
import com.kelin.app.domain.model.PresenceStatus
import com.kelin.app.domain.model.RoomDockAction
import com.kelin.app.domain.model.RoomFourPiece
import com.kelin.app.domain.model.RoomHostUiState
import com.kelin.app.domain.model.RoomLetter
import com.kelin.app.domain.model.RoomMoreMenuModel
import com.kelin.app.domain.model.RoomSceneModel
import com.kelin.app.domain.model.RoomSnapshot
import com.kelin.app.domain.model.RoomUserIntent
import com.kelin.app.domain.model.SpiritStatus
import com.kelin.app.domain.model.StageImageKey
import com.kelin.app.domain.model.toSpiritStatus
import com.kelin.app.domain.rules.LostPresentationRules
import com.kelin.app.domain.rules.OfflinePresentationRules
import com.kelin.app.domain.rules.RoomDockIntentRules
import com.kelin.app.domain.rules.RoomFourPieceBinding
import com.kelin.app.domain.rules.RoomHostStateRules
import com.kelin.app.domain.rules.RoomMoreMenuRules
import com.kelin.app.domain.rules.RoomPresenceRules
import com.kelin.app.domain.rules.RoomSceneRules
import com.kelin.app.domain.rules.VitalityDisplayRules

/**
 * Room feature reads the shared SessionStore only.
 * It must never mutate Chat/Memory state or invent vitality values.
 */
class RoomFeatureModel(
    private val session: SessionSnapshotReader,
    val intents: RoomIntentBus = RoomIntentBus(),
) {
    var isMoreMenuOpen: Boolean = false
        private set

    val snapshotVersion: Int
        get() = session.snapshotVersion

    val room: RoomSnapshot?
        get() = session.snapshot?.room

    /** Four-piece projection bound 1:1 from SessionStore (A4-T02). */
    val fourPiece: RoomFourPiece?
        get() = RoomFourPieceBinding.fromSnapshot(session.snapshot)

    val stageImageKey: StageImageKey?
        get() = fourPiece?.stageImageKey

    val letter: RoomLetter?
        get() = fourPiece?.letter

    val letterKey: String?
        get() = room?.letterKey

    val emotionLabel: String?
        get() = fourPiece?.emotionLabel

    val status: PresenceStatus?
        get() = fourPiece?.status

    val textStatus: String?
        get() = room?.textStatus

    /** User-facing room line; strips raw status keys (A3-T02). */
    val userFacingTextStatus: String?
        get() = fourPiece?.textStatus

    /** Display destination from server room/spirit status + lost letter (A3-T01 / A7-T04). */
    val primaryStatus: SpiritStatus?
        get() {
            val spiritStatus = session.snapshot?.spirit?.status?.toSpiritStatus() ?: return null
            val roomStatus = room?.status?.toSpiritStatus()
            val presence = RoomPresenceRules.displayedStatus(room = roomStatus, spirit = spiritStatus)
            return LostPresentationRules.displayStatus(
                presence = presence,
                letterKey = room?.letterKey,
            )
        }

    val presenceTitle: String?
        get() {
            val primary = primaryStatus ?: return null
            val name = session.snapshot?.spirit?.name.orEmpty()
            return RoomPresenceRules.title(primary, name)
        }

    val spiritVisible: Boolean
        get() = primaryStatus?.let(RoomPresenceRules::spiritVisible) ?: false

    /** Network overlay only; does not invent a fifth presence state. */
    var isOffline: Boolean = false
        private set

    /** True while showing last persisted bootstrap after a failed refresh. */
    var isShowingCachedSnapshot: Boolean = false
        private set

    var isLoading: Boolean = false
        private set

    var hasError: Boolean = false
        private set

    fun applyConnectivity(
        isOffline: Boolean,
        isShowingCachedSnapshot: Boolean = false,
    ) {
        this.isOffline = isOffline
        this.isShowingCachedSnapshot = isShowingCachedSnapshot
        if (isOffline) {
            hasError = false
        }
    }

    fun applyLoadState(
        isLoading: Boolean,
        hasError: Boolean = false,
    ) {
        this.isLoading = isLoading
        this.hasError = hasError
    }

    val offlineBannerText: String?
        get() = OfflinePresentationRules.bannerText(isOffline)

    val keepsCachedSnapshotVisible: Boolean
        get() = OfflinePresentationRules.keepsCachedSnapshot(
            isOffline = isOffline,
            hasCachedSnapshot = session.snapshot != null,
        )

    val primaryDockAction: RoomDockAction?
        get() {
            val primary = primaryStatus ?: return null
            return RoomPresenceRules.primaryDockAction(primary, isOffline = isOffline)
        }

    val primaryDockTitle: String?
        get() = primaryDockAction?.let(RoomPresenceRules::dockActionTitle)

    val isLost: Boolean
        get() = primaryStatus?.let(LostPresentationRules::isLost) ?: false

    val opensRecallGuide: Boolean
        get() = !isOffline && (primaryStatus?.let(LostPresentationRules::opensRecallGuide) ?: false)

    val recallGuideTitle: String?
        get() = if (opensRecallGuide) LostPresentationRules.guideTitle else null

    /** Host canvas input; null when spirit is not yet created. */
    val scene: RoomSceneModel?
        get() {
            val spirit = session.snapshot?.spirit ?: return null
            return RoomSceneRules.makeScene(
                spirit = spirit,
                room = room,
                isOffline = isOffline,
            )
        }

    val uiState: RoomHostUiState
        get() = RoomHostStateRules.resolve(
            snapshot = session.snapshot,
            scene = scene,
            fourPiece = fourPiece,
            isLoading = isLoading,
            isOffline = isOffline,
            hasError = hasError,
        )

    val moreMenu: RoomMoreMenuModel?
        get() {
            val spirit = session.snapshot?.spirit ?: return null
            return RoomMoreMenuRules.make(
                spirit = spirit,
                latestMemories = session.snapshot?.latestMemories.orEmpty(),
            )
        }

    /** Dock / more menu entry: intents only, never local vitality writes. */
    fun dispatch(intent: RoomUserIntent) {
        when (intent) {
            RoomUserIntent.OpenMoreMenu -> isMoreMenuOpen = true
            RoomUserIntent.DismissMoreMenu -> isMoreMenuOpen = false
            else -> Unit
        }
        intents.emit(intent)
    }

    fun dispatchPrimaryDock() {
        val action = primaryDockAction ?: return
        dispatch(RoomDockIntentRules.intentForPrimary(action))
    }
}
