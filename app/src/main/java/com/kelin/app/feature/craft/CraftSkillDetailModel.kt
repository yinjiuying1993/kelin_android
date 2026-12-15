package com.kelin.app.feature.craft

import com.kelin.app.core.error.ApiRequestException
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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
    private val changes = MutableStateFlow(0)
    val updates: StateFlow<Int> = changes

    var detail: CraftSkillDetail? = null
        private set

    var isLoading: Boolean = false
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

    val canMutate: Boolean
        get() = !isMutating && !isOffline && detail != null

    suspend fun load() {
        if (!ready()) {
            loadError = blockedError()
            notifyChanged()
            return
        }
        if (isOffline) {
            loadError = AppError.NetworkUnavailable
            notifyChanged()
            return
        }
        isLoading = true
        notifyChanged()
        try {
            detail = requireService().fetchSkill(craftId)
            loadError = null
        } catch (error: CraftRequestException) {
            loadError = error.error
        } catch (error: ApiRequestException) {
            loadError = error.error
        } finally {
            isLoading = false
            notifyChanged()
        }
    }

    suspend fun save(draft: CraftCreateDraft): CraftSkillDetail? {
        if (isMutating) return null
        mutationError = null
        highlightedField = null
        notifyChanged()
        if (!ready()) {
            mutationError = blockedError()
            notifyChanged()
            return null
        }
        if (isOffline) {
            mutationError = AppError.NetworkUnavailable
            notifyChanged()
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
        notifyChanged()
        return saved
    }

    suspend fun setPublic(isPublic: Boolean): CraftSkillDetail? {
        if (isMutating) return null
        mutationError = null
        highlightedField = null
        notifyChanged()
        if (!ready()) {
            mutationError = blockedError()
            notifyChanged()
            return null
        }
        if (isOffline) {
            mutationError = AppError.NetworkUnavailable
            notifyChanged()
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
        notifyChanged()
        return saved
    }

    /**
     * Deletes on the server, then runs [onDeleted] so the list can reload.
     * The skill's points are not subtracted locally.
     */
    suspend fun delete(onDeleted: suspend () -> Unit): Boolean {
        if (isMutating) return false
        mutationError = null
        notifyChanged()
        if (!ready()) {
            mutationError = blockedError()
            notifyChanged()
            return false
        }
        if (isOffline) {
            mutationError = AppError.NetworkUnavailable
            notifyChanged()
            return false
        }
        val account = accountUserId
        val ids = clientIds
        if (account == null || ids == null) {
            mutationError = AppError.Unauthenticated
            notifyChanged()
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
        notifyChanged()
        onDeleted()
        return true
    }

    private fun ready(): Boolean = V3SpiritGateRules.hasSpirit(session.snapshot)

    private fun blockedError(): AppError = AppError.NotFound

    private fun <T> unauthenticated(): T? {
        mutationError = AppError.Unauthenticated
        notifyChanged()
        return null
    }

    private fun recordMutation(error: AppError) {
        mutationError = error
        highlightedField = (error as? AppError.InvalidInput)
            ?.field
            ?.let(CraftWriteInvalidField::fromApi)
        notifyChanged()
    }

    private suspend fun <T> mutate(call: suspend () -> T): T? {
        isMutating = true
        notifyChanged()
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
                } catch (error: ApiRequestException) {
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
            notifyChanged()
        }
    }

    private fun notifyChanged() {
        changes.value += 1
    }

    private fun requireService(): CraftService = requireNotNull(craftService)

    private companion object {
        const val ATTEMPTS: Int = 4
        const val IN_PROGRESS_DELAY_MS: Long = 450
    }
}
