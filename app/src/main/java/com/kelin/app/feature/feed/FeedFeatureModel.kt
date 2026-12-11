package com.kelin.app.feature.feed

import com.kelin.app.core.session.SessionPatchApplier
import com.kelin.app.core.session.SessionSnapshotReader
import com.kelin.app.data.feed.FeedClientIdStore
import com.kelin.app.data.feed.FeedService
import com.kelin.app.domain.model.FeedEmotionKind
import com.kelin.app.domain.model.FeedKind
import com.kelin.app.domain.model.FeedMutation
import com.kelin.app.domain.model.FeedMutationError
import com.kelin.app.domain.model.FeedPayload
import com.kelin.app.domain.model.QuotaChipModel
import com.kelin.app.domain.model.QuotaUsage
import com.kelin.app.domain.model.SessionStoreError
import com.kelin.app.domain.model.SpiritStatus
import com.kelin.app.domain.model.toSpiritStatus
import com.kelin.app.domain.rules.FeedPresentationRules
import com.kelin.app.domain.rules.FeedSubmissionRules
import com.kelin.app.domain.rules.LostPresentationRules
import com.kelin.app.domain.rules.QuotaPresentationRules
import com.kelin.app.domain.rules.RoomPresenceRules
import java.util.UUID

/**
 * Food / knowledge / emotion feed + quota display (A7-T01).
 * Success only forwards the server [SessionPatch] via [SessionPatchApplier].
 * Never bumps quotas or vitality locally.
 */
class FeedFeatureModel(
    private val session: SessionSnapshotReader,
    private val feedService: FeedService? = null,
    private val patchApplier: SessionPatchApplier? = null,
    private val clientIds: FeedClientIdStore? = null,
    private val accountUserId: UUID? = null,
    var isOffline: Boolean = false,
) {
    val snapshotVersion: Int
        get() = session.snapshotVersion

    val quotas: List<QuotaUsage>
        get() = session.snapshot?.quotas.orEmpty()

    val foodQuota: QuotaChipModel?
        get() = QuotaPresentationRules.chip(FeedKind.FOOD, quotas)

    val knowledgeQuota: QuotaChipModel?
        get() = QuotaPresentationRules.chip(FeedKind.KNOWLEDGE, quotas)

    val emotionQuota: QuotaChipModel?
        get() = QuotaPresentationRules.chip(FeedKind.EMOTION, quotas)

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

    var knowledgeDraft: String = ""

    var emotionKind: FeedEmotionKind? = null

    var emotionNote: String = ""

    var isMutating: Boolean = false
        private set

    var mutationError: FeedMutationError? = null
        private set

    var lastMutation: FeedMutation? = null
        private set

    var lastUsedClientId: UUID? = null
        private set

    fun canSubmit(kind: FeedKind): Boolean =
        FeedPresentationRules.canSubmit(
            kind = kind,
            status = primaryStatus,
            quotas = quotas,
            isOffline = isOffline,
            isMutating = isMutating,
        )

    fun quotaChip(kind: FeedKind): QuotaChipModel? =
        FeedPresentationRules.quotaChip(kind, quotas)

    suspend fun submitFood() {
        submit(FeedPayload.Food)
    }

    suspend fun submitKnowledge() {
        val payload = try {
            FeedSubmissionRules.validate(FeedPayload.Knowledge(knowledgeDraft))
        } catch (_: IllegalArgumentException) {
            mutationError = FeedMutationError.InvalidInput
            return
        }
        submit(payload)
    }

    suspend fun submitEmotion() {
        val kind = emotionKind
        if (kind == null) {
            mutationError = FeedMutationError.InvalidInput
            return
        }
        val payload = try {
            FeedSubmissionRules.validate(FeedPayload.Emotion(kind = kind, note = emotionNote))
        } catch (_: IllegalArgumentException) {
            mutationError = FeedMutationError.InvalidInput
            return
        }
        submit(payload)
    }

    private suspend fun submit(payload: FeedPayload) {
        val kind = FeedSubmissionRules.kindOf(payload)
        if (isOffline) {
            mutationError = FeedMutationError.OfflineBlocked
            return
        }
        val status = primaryStatus
        if (status == null || !FeedSubmissionRules.allows(kind, status)) {
            mutationError = FeedMutationError.NotAllowed
            return
        }
        val chip = QuotaPresentationRules.chip(kind, quotas)
        if (chip != null && chip.isExhausted) {
            mutationError = FeedMutationError.QuotaExhausted
            return
        }

        isMutating = true
        mutationError = null
        val key = FeedClientIdStore.keyFor(kind)
        try {
            val clientId = resolveClientId(key)
            lastUsedClientId = clientId
            val mutation = requireService().create(payload = payload, clientId = clientId)
            lastMutation = mutation
            try {
                patchApplier?.applyAuthoritativePatch(mutation.patch)
            } catch (_: SessionStoreError.StalePatch) {
                mutationError = FeedMutationError.Conflict
                return
            } catch (_: SessionStoreError.MissingSnapshot) {
                mutationError = FeedMutationError.Conflict
                return
            }
            forgetClientId(key)
            if (kind == FeedKind.KNOWLEDGE) {
                knowledgeDraft = ""
            }
            if (kind == FeedKind.EMOTION) {
                emotionKind = null
                emotionNote = ""
            }
        } catch (error: FeedMutationError) {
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

    private fun requireService(): FeedService =
        feedService ?: error("FeedService required for feed create")
}
