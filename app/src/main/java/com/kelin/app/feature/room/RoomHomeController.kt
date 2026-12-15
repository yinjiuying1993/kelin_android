package com.kelin.app.feature.room

import com.kelin.app.core.error.AppError
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.core.session.SessionPatchApplier
import com.kelin.app.core.session.SessionSnapshotReader
import com.kelin.app.data.recall.RecallClientIdStore
import com.kelin.app.data.recall.RecallService
import com.kelin.app.data.room.RoomSpiritProfileService
import com.kelin.app.domain.model.RecallMutationError
import com.kelin.app.domain.model.RoomMoreMenuModel
import com.kelin.app.domain.model.SessionStoreError
import com.kelin.app.domain.model.SpiritStatus
import com.kelin.app.domain.rules.RoomMoreMenuRules
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

data class RoomHomeUiOverlayState(
    val directorySpiritName: String? = null,
    val directoryAvatarUrl: String? = null,
    val isRecalling: Boolean = false,
    val recallHidden: Boolean = false,
    val recallMessage: String? = null,
)

/**
 * Coordinates live Room network interactions (`GET /spirits/me` directory chrome and `POST /recall`)
 * without inventing local vitality or presence state.
 */
class RoomHomeController(
    private val session: SessionSnapshotReader,
    private val patchApplier: SessionPatchApplier?,
    private val recallService: RecallService?,
    private val spiritProfileService: RoomSpiritProfileService?,
    private val recallClientIds: RecallClientIdStore = RecallClientIdStore(),
    private val accountUserId: UUID? = null,
    private val onBootstrapRefresh: () -> Unit = {},
) {
    private val _state = MutableStateFlow(RoomHomeUiOverlayState())
    val state: StateFlow<RoomHomeUiOverlayState> = _state.asStateFlow()

    private var directoryGeneration: Long = 0L
    private var lastObservedSpiritId: UUID? = null
    private var lastObservedSpiritVersion: Int? = null
    private var lastObservedPrimaryState: SpiritStatus? = null

    /** Syncs recall visibility and resets directory cache when spirit changes. */
    fun syncWithSnapshot(primaryState: SpiritStatus?) {
        val spirit = session.snapshot?.spirit
        val spiritId = spirit?.id
        val spiritVersion = spirit?.version

        if (spiritId != null && lastObservedSpiritId != null && spiritId != lastObservedSpiritId) {
            directoryGeneration += 1
            _state.value = RoomHomeUiOverlayState()
        }

        val versionChanged = spiritVersion != null && lastObservedSpiritVersion != null && spiritVersion != lastObservedSpiritVersion
        val leftAway = primaryState != null && primaryState != SpiritStatus.AWAY
        if (leftAway || versionChanged) {
            _state.update { it.copy(recallHidden = false) }
        }
        if (primaryState == SpiritStatus.HOME) {
            _state.update { it.copy(recallMessage = null) }
        }

        lastObservedSpiritId = spiritId
        lastObservedSpiritVersion = spiritVersion
        lastObservedPrimaryState = primaryState
    }

    /** Builds the More Menu drawer model combining authoritative snapshot + `/spirits/me` chrome. */
    fun moreMenuModel(nowEpochMillis: Long = System.currentTimeMillis()): RoomMoreMenuModel? {
        val snapshot = session.snapshot ?: return null
        val spirit = snapshot.spirit ?: return null
        val overlay = _state.value
        val base = RoomMoreMenuRules.make(
            spirit = spirit,
            latestMemories = snapshot.latestMemories,
            nowEpochMillis = nowEpochMillis,
        )
        return base.copy(
            spiritName = overlay.directorySpiritName ?: base.spiritName,
            avatarUrl = overlay.directoryAvatarUrl,
        )
    }

    /** Refreshes drawer display name & avatar from `GET /spirits/me`, guarding out-of-order responses. */
    suspend fun reloadOwnSpiritChrome(isOffline: Boolean) {
        if (isOffline) return
        val service = spiritProfileService ?: return
        val generation = ++directoryGeneration
        try {
            val profile = service.fetchOwnSpiritProfile()
            if (generation != directoryGeneration) return
            _state.update {
                it.copy(
                    directorySpiritName = profile.displayName ?: it.directorySpiritName,
                    directoryAvatarUrl = profile.avatarUrl ?: it.directoryAvatarUrl,
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Silently ignore chrome refresh failure; keep snapshot spirit name & default glyph.
        }
    }

    /** Applies an authoritative OwnSpirit profile returned after saving nickname or avatar. */
    fun applyOwnSpiritProfile(displayName: String, avatarUrl: String?) {
        directoryGeneration += 1
        _state.update {
            it.copy(
                directorySpiritName = displayName.trim().takeIf { name -> name.isNotEmpty() } ?: it.directorySpiritName,
                directoryAvatarUrl = avatarUrl,
            )
        }
    }

    /** Submits `POST /recall` (method=food) with persistent idempotent client_id. */
    suspend fun submitFoodRecall(isOffline: Boolean) {
        if (_state.value.isRecalling) return
        val service = recallService
        val account = accountUserId
        if (isOffline || service == null || account == null) {
            _state.update {
                it.copy(recallMessage = ErrorCopy.app(AppError.NetworkUnavailable).message)
            }
            return
        }

        _state.update { it.copy(isRecalling = true, recallMessage = null) }
        val key = RecallClientIdStore.FOOD_KEY
        val clientId = recallClientIds.clientId(key = key, accountUserId = account)
        try {
            val mutation = service.recallFood(clientId)
            recallClientIds.forget(key = key, accountUserId = account)
            try {
                patchApplier?.applyAuthoritativePatch(mutation.patch)
            } catch (_: SessionStoreError.StalePatch) {
                onBootstrapRefresh()
            } catch (_: SessionStoreError.MissingSnapshot) {
                onBootstrapRefresh()
            }
            _state.update { it.copy(recallMessage = null) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: RecallMutationError) {
            if (!RoomRecallRules.isRetryableWithoutNewClientId(error)) {
                recallClientIds.forget(key = key, accountUserId = account)
            }
            if (error == RecallMutationError.SpiritNotAway) {
                _state.update {
                    it.copy(
                        recallHidden = true,
                        recallMessage = RoomRecallRules.errorMessage(error),
                    )
                }
                onBootstrapRefresh()
            } else {
                _state.update {
                    it.copy(recallMessage = RoomRecallRules.errorMessage(error))
                }
            }
        } finally {
            _state.update { it.copy(isRecalling = false) }
        }
    }
}
