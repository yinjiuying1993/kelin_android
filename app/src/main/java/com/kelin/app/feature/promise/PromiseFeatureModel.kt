package com.kelin.app.feature.promise

import com.kelin.app.core.session.SessionPatchApplier
import com.kelin.app.core.session.SessionSnapshotReader
import com.kelin.app.data.feed.FeedClientIdStore
import com.kelin.app.data.feed.PromiseService
import com.kelin.app.domain.model.FeedMutation
import com.kelin.app.domain.model.FeedMutationError
import com.kelin.app.domain.model.FeedResource
import com.kelin.app.domain.model.PromiseStatus
import com.kelin.app.domain.model.SessionStoreError
import com.kelin.app.domain.model.SpiritStatus
import com.kelin.app.domain.model.toSpiritStatus
import com.kelin.app.domain.rules.PromisePresentationRules
import com.kelin.app.domain.rules.PromiseSubmissionRules
import com.kelin.app.domain.rules.RoomPresenceRules
import java.util.UUID

/**
 * Promise create / patch / complete / cancel (A7-T02).
 * Success only applies server [SessionPatch]; never invents local bond.
 */
class PromiseFeatureModel(
    private val session: SessionSnapshotReader,
    private val promiseService: PromiseService? = null,
    private val patchApplier: SessionPatchApplier? = null,
    private val clientIds: FeedClientIdStore? = null,
    private val accountUserId: UUID? = null,
    var isOffline: Boolean = false,
) {
    val snapshotVersion: Int
        get() = session.snapshotVersion

    val spiritVersion: Int?
        get() = session.snapshot?.spirit?.version

    val primaryStatus: SpiritStatus?
        get() {
            val spiritStatus = session.snapshot?.spirit?.status?.toSpiritStatus() ?: return null
            val roomStatus = session.snapshot?.room?.status?.toSpiritStatus()
            return RoomPresenceRules.displayedStatus(room = roomStatus, spirit = spiritStatus)
        }

    var activePromise: FeedResource? = null
        private set

    var draftText: String = ""

    var draftRemindAt: String = ""

    var isMutating: Boolean = false
        private set

    var mutationError: FeedMutationError? = null
        private set

    var lastMutation: FeedMutation? = null
        private set

    var lastUsedClientId: UUID? = null
        private set

    val promiseStatusTitle: String
        get() = PromisePresentationRules.statusTitle(activePromise?.promiseStatus)

    val canCreate: Boolean
        get() = PromisePresentationRules.canCreate(
            status = primaryStatus,
            active = activePromise,
            isOffline = isOffline,
            isMutating = isMutating,
        )

    val canPatch: Boolean
        get() = PromisePresentationRules.canPatch(
            status = primaryStatus,
            active = activePromise,
            isOffline = isOffline,
            isMutating = isMutating,
        )

    val canCompleteOrCancel: Boolean
        get() = PromisePresentationRules.canCompleteOrCancel(
            status = primaryStatus,
            active = activePromise,
            isOffline = isOffline,
            isMutating = isMutating,
        )

    fun bindActivePromise(resource: FeedResource?) {
        activePromise = resource
    }

    suspend fun submitCreate() {
        val payload = try {
            PromiseSubmissionRules.validateCreate(draftText, draftRemindAt)
        } catch (_: IllegalArgumentException) {
            mutationError = FeedMutationError.InvalidInput
            return
        }
        if (!canCreate) {
            mutationError = when {
                isOffline -> FeedMutationError.OfflineBlocked
                PromiseSubmissionRules.isActive(activePromise) -> FeedMutationError.Conflict
                else -> FeedMutationError.NotAllowed
            }
            return
        }
        val key = FeedClientIdStore.keyFor(com.kelin.app.domain.model.FeedKind.PROMISE)
        runMutation(key) { clientId ->
            requireService().create(
                text = payload.text,
                remindAt = payload.remindAt,
                clientId = clientId,
            )
        }
        if (mutationError == null && activePromise?.promiseStatus == PromiseStatus.ACTIVE) {
            draftText = ""
            draftRemindAt = ""
        }
    }

    suspend fun submitPatch() {
        val resource = activePromise
        if (resource == null || !PromiseSubmissionRules.isActive(resource)) {
            mutationError = FeedMutationError.NotAllowed
            return
        }
        val text = try {
            PromiseSubmissionRules.validatePatchText(draftText)
        } catch (_: IllegalArgumentException) {
            mutationError = FeedMutationError.InvalidInput
            return
        }
        val remindAt = try {
            PromiseSubmissionRules.validateRemindAt(draftRemindAt)
        } catch (_: IllegalArgumentException) {
            mutationError = FeedMutationError.InvalidInput
            return
        }
        if (!canPatch) {
            mutationError = if (isOffline) {
                FeedMutationError.OfflineBlocked
            } else {
                FeedMutationError.NotAllowed
            }
            return
        }
        val expected = spiritVersion ?: run {
            mutationError = FeedMutationError.Conflict
            return
        }
        val key = FeedClientIdStore.promisePatchKey(resource.id)
        runMutation(key) { clientId ->
            requireService().patch(
                feedId = resource.id,
                expectedVersion = expected,
                text = text,
                remindAt = remindAt,
                clientId = clientId,
            )
        }
    }

    suspend fun submitComplete() {
        submitLifecycle(complete = true)
    }

    suspend fun submitCancel() {
        submitLifecycle(complete = false)
    }

    private suspend fun submitLifecycle(complete: Boolean) {
        val resource = activePromise
        if (resource == null || !PromiseSubmissionRules.isActive(resource)) {
            mutationError = FeedMutationError.NotAllowed
            return
        }
        if (!canCompleteOrCancel) {
            mutationError = if (isOffline) {
                FeedMutationError.OfflineBlocked
            } else {
                FeedMutationError.NotAllowed
            }
            return
        }
        val expected = spiritVersion ?: run {
            mutationError = FeedMutationError.Conflict
            return
        }
        val key = if (complete) {
            FeedClientIdStore.promiseCompleteKey(resource.id)
        } else {
            FeedClientIdStore.promiseCancelKey(resource.id)
        }
        runMutation(key) { clientId ->
            if (complete) {
                requireService().complete(
                    feedId = resource.id,
                    expectedVersion = expected,
                    clientId = clientId,
                )
            } else {
                requireService().cancel(
                    feedId = resource.id,
                    expectedVersion = expected,
                    clientId = clientId,
                )
            }
        }
    }

    private suspend fun runMutation(
        key: String,
        work: suspend (UUID) -> FeedMutation,
    ) {
        isMutating = true
        mutationError = null
        try {
            val clientId = resolveClientId(key)
            lastUsedClientId = clientId
            val mutation = work(clientId)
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
            activePromise = mutation.resource
            if (mutation.resource.promiseStatus != PromiseStatus.ACTIVE) {
                // Terminal — keep resource for status title, allow create again via canCreate.
            }
            forgetClientId(key)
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

    private fun requireService(): PromiseService =
        promiseService ?: error("PromiseService required for promise mutations")
}
