package com.kelin.app.feature.craft

import com.kelin.app.core.error.AppError
import com.kelin.app.core.error.CraftWriteInvalidField
import com.kelin.app.core.session.SessionSnapshotReader
import com.kelin.app.data.craft.CraftMapper
import com.kelin.app.data.craft.CraftService
import com.kelin.app.data.v3.V3ClientIdStore
import com.kelin.app.domain.model.CraftCreateDraft
import com.kelin.app.domain.model.CraftRequestException
import com.kelin.app.domain.model.CraftSkillDetail
import com.kelin.app.domain.rules.CraftCreateRules
import com.kelin.app.domain.rules.V3SpiritGateRules
import kotlinx.coroutines.delay
import java.util.UUID

/**
 * One owned skill: read, save, visibility, delete (A3X-T06).
 * Points stay whatever the server last returned. Delete does not edit the list total.
 */
class CraftSkillDetailModel(
    private val craftId: UUID,
    private val session: SessionSnapshotReader,
    private val craftService: CraftService? = null,
    var isOffline: Boolean = false,
    private val clientIds: V3ClientIdStore? = null,
    private val accountUserId: UUID? = null,
) {
    var detail: CraftSkillDetail? = null
        private set

    var loadError: AppError? = null
        private set

    var mutationError: AppError? = null
        private set

    var highlightedField: CraftWriteInvalidField? = null
        private set

    var isDeleted: Boolean = false
        private set

    var isMutating: Boolean = false
        private set

    suspend fun load() {
        if (!ready()) {
            loadError = blockedError()
            return
        }
        if (isOffline) {
            loadError = AppError.NetworkUnavailable
            return
        }
        try {
            detail = requireService().fetchSkill(craftId)
            loadError = null
        } catch (error: CraftRequestException) {
            loadError = error.error
        }
    }

    suspend fun save(draft: CraftCreateDraft): CraftSkillDetail? {
        if (isMutating) return null
        mutationError = null
        highlightedField = null
        if (!ready()) {
            mutationError = blockedError()
            return null
        }
        if (isOffline) {
            mutationError = AppError.NetworkUnavailable
            return null
        }
        val payload = try {
            CraftCreateRules.normalize(draft)
        } catch (error: CraftRequestException) {
            recordMutation(error.error)
            return null
        }
        val account = accountUserId ?: return unauthenticated()
        val ids = clientIds ?: return unauthenticated()
        val clientId = ids.clientId(V3ClientIdStore.craftPatch(craftId), account)
        val saved = mutate {
            requireService().updateSkill(craftId, CraftMapper.createRequest(clientId, payload))
        } ?: return null
        ids.forget(V3ClientIdStore.craftPatch(craftId), account)
        detail = saved
        return saved
    }

    suspend fun setPublic(isPublic: Boolean): CraftSkillDetail? {
        if (isMutating) return null
        mutationError = null
        highlightedField = null
        if (!ready()) {
            mutationError = blockedError()
            return null
        }
        if (isOffline) {
            mutationError = AppError.NetworkUnavailable
            return null
        }
        val account = accountUserId ?: return unauthenticated()
        val ids = clientIds ?: return unauthenticated()
        val clientId = ids.clientId(V3ClientIdStore.craftVisibility(craftId), account)
        val saved = mutate {
            requireService().setVisibility(
                craftId,
                CraftMapper.visibilityRequest(clientId, isPublic),
            )
        } ?: return null
        ids.forget(V3ClientIdStore.craftVisibility(craftId), account)
        detail = saved
        return saved
    }

    /**
     * Deletes on the server, then runs [onDeleted] so the list can reload.
     * The skill's points are not subtracted locally.
     */
    suspend fun delete(onDeleted: suspend () -> Unit): Boolean {
        if (isMutating) return false
        mutationError = null
        if (!ready()) {
            mutationError = blockedError()
            return false
        }
        if (isOffline) {
            mutationError = AppError.NetworkUnavailable
            return false
        }
        val account = accountUserId
        val ids = clientIds
        if (account == null || ids == null) {
            mutationError = AppError.Unauthenticated
            return false
        }
        val clientId = ids.clientId(V3ClientIdStore.craftDelete(craftId), account)
        val removed = mutate {
            requireService().deleteSkill(craftId, CraftMapper.deleteRequest(clientId))
        } ?: return false
        if (!removed.deleted || removed.id != craftId) {
            recordMutation(AppError.Decoding)
            return false
        }
        ids.forget(V3ClientIdStore.craftDelete(craftId), account)
        isDeleted = true
        onDeleted()
        return true
    }

    private fun ready(): Boolean = V3SpiritGateRules.hasSpirit(session.snapshot)

    private fun blockedError(): AppError = AppError.NotFound

    private fun <T> unauthenticated(): T? {
        mutationError = AppError.Unauthenticated
        return null
    }

    private fun recordMutation(error: AppError) {
        mutationError = error
        highlightedField = (error as? AppError.InvalidInput)
            ?.field
            ?.let(CraftWriteInvalidField::fromApi)
    }

    private suspend fun <T> mutate(call: suspend () -> T): T? {
        isMutating = true
        try {
            var last: AppError = AppError.Unknown(requestId = "")
            for (attempt in 1..ATTEMPTS) {
                try {
                    return call()
                } catch (error: CraftRequestException) {
                    last = error.error
                    if (error.error is AppError.IdempotencyInProgress && attempt < ATTEMPTS) {
                        delay(IN_PROGRESS_DELAY_MS)
                        continue
                    }
                    recordMutation(error.error)
                    return null
                }
            }
            recordMutation(last)
            return null
        } finally {
            isMutating = false
        }
    }

    private fun requireService(): CraftService = requireNotNull(craftService)

    private companion object {
        const val ATTEMPTS: Int = 4
        const val IN_PROGRESS_DELAY_MS: Long = 450
    }
}
