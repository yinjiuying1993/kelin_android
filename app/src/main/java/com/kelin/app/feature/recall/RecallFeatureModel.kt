package com.kelin.app.feature.recall

import com.kelin.app.core.session.SessionPatchApplier
import com.kelin.app.core.session.SessionSnapshotReader
import com.kelin.app.data.recall.RecallClientIdStore
import com.kelin.app.data.recall.RecallService
import com.kelin.app.domain.model.RecallMutation
import com.kelin.app.domain.model.RecallMutationError
import com.kelin.app.domain.model.SessionStoreError
import com.kelin.app.domain.model.SpiritStatus
import com.kelin.app.domain.model.toSpiritStatus
import com.kelin.app.domain.rules.LostPresentationRules
import com.kelin.app.domain.rules.RecallPresentationRules
import com.kelin.app.domain.rules.RecallSubmissionRules
import com.kelin.app.domain.rules.RoomPresenceRules
import java.util.UUID

/**
 * Lost food recall via POST /recall (A7-T04).
 * Never reuses POST /feed; never sight_memory; success only applies server patch.
 */
class RecallFeatureModel(
    private val session: SessionSnapshotReader,
    private val recallService: RecallService? = null,
    private val patchApplier: SessionPatchApplier? = null,
    private val clientIds: RecallClientIdStore? = null,
    private val accountUserId: UUID? = null,
    var isOffline: Boolean = false,
) {
    val snapshotVersion: Int
        get() = session.snapshotVersion

    val primaryStatus: SpiritStatus?
        get() {
            val spiritStatus = session.snapshot?.spirit?.status?.toSpiritStatus() ?: return null
            val roomStatus = session.snapshot?.room?.status?.toSpiritStatus()
            val presence = RoomPresenceRules.displayedStatus(room = roomStatus, spirit = spiritStatus)
            return LostPresentationRules.displayStatus(
                presence = presence,
                letterKey = session.snapshot?.room?.letterKey,
            )
        }

    val isLost: Boolean
        get() = primaryStatus?.let(LostPresentationRules::isLost) ?: false

    val guideTitle: String
        get() = RecallPresentationRules.title

    val guideMessage: String
        get() = RecallPresentationRules.message

    val foodButton: String
        get() = RecallPresentationRules.foodButton

    var isMutating: Boolean = false
        private set

    var mutationError: RecallMutationError? = null
        private set

    var lastMutation: RecallMutation? = null
        private set

    var lastUsedClientId: UUID? = null
        private set

    val canSubmit: Boolean
        get() = RecallPresentationRules.canSubmit(
            status = primaryStatus,
            isOffline = isOffline,
            isMutating = isMutating,
        )

    suspend fun submitFoodRecall() {
        if (isOffline) {
            mutationError = RecallMutationError.OfflineBlocked
            return
        }
        val status = primaryStatus
        if (status == null || !RecallSubmissionRules.allows(status)) {
            mutationError = RecallMutationError.NotLost
            return
        }

        isMutating = true
        mutationError = null
        val key = RecallClientIdStore.FOOD_KEY
        try {
            val clientId = resolveClientId(key)
            lastUsedClientId = clientId
            val mutation = requireService().recallFood(clientId)
            lastMutation = mutation
            try {
                patchApplier?.applyAuthoritativePatch(mutation.patch)
            } catch (_: SessionStoreError.StalePatch) {
                mutationError = RecallMutationError.Conflict
                return
            } catch (_: SessionStoreError.MissingSnapshot) {
                mutationError = RecallMutationError.Conflict
                return
            }
            forgetClientId(key)
        } catch (error: RecallMutationError) {
            mutationError = error
        } finally {
            isMutating = false
        }
    }

    private fun resolveClientId(key: String): UUID {
        val store = clientIds
        val account = accountUserId
        if (store != null && account != null) {
            return store.clientId(key = key, accountUserId = account)
        }
        return UUID.randomUUID()
    }

    private fun forgetClientId(key: String) {
        val store = clientIds ?: return
        val account = accountUserId ?: return
        store.forget(key = key, accountUserId = account)
    }

    private fun requireService(): RecallService =
        recallService ?: error("RecallService required for food recall")
}
