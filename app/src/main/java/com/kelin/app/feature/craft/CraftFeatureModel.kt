package com.kelin.app.feature.craft

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.core.error.CraftWriteInvalidField
import com.kelin.app.core.session.SessionSnapshotReader
import com.kelin.app.data.craft.CraftService
import com.kelin.app.data.v3.V3ClientIdStore
import com.kelin.app.domain.model.CraftCreateDraft
import com.kelin.app.domain.model.CraftRequestException
import com.kelin.app.domain.model.CraftSkillDetail
import com.kelin.app.domain.model.CraftSkillSummary
import com.kelin.app.domain.model.CraftTreasury
import com.kelin.app.domain.rules.CraftCreateRules
import com.kelin.app.domain.rules.CraftPresentationRules
import com.kelin.app.domain.rules.V3GatedListState
import com.kelin.app.domain.rules.V3SpiritGateRules
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.UUID

/**
 * Skill list, account total, and create (A3X-T04 / A3X-T05).
 * Redeem gap uses total_points. Rank fields are kept as the server sent them.
 * No spirit means neither list nor create is sent.
 * Create keeps one client_id until the server accepts it.
 */
class CraftFeatureModel(
    private val session: SessionSnapshotReader,
    private val craftService: CraftService? = null,
    var isOffline: Boolean = false,
    private val clientIds: V3ClientIdStore? = null,
    private val accountUserId: UUID? = null,
) {
    private val changes = MutableStateFlow(0)
    val updates: StateFlow<Int> = changes

    var skills: List<CraftSkillSummary> = emptyList()
        private set

    var totalPoints: Int = 0
        private set

    var nextCursor: String? = null
        private set

    var hasMore: Boolean = false
        private set

    var isLoading: Boolean = false
        private set

    var loadError: AppError? = null
        private set

    var listState: V3GatedListState = V3GatedListState.CONTENT
        private set

    var submitError: AppError? = null
        private set

    var highlightedField: CraftWriteInvalidField? = null
        private set

    var lastCreated: CraftSkillDetail? = null
        private set

    var isSubmitting: Boolean = false
        private set

    private var didRetryInvalidCursor: Boolean = false

    val treasury: CraftTreasury
        get() = CraftPresentationRules.treasury(totalPoints)

    suspend fun refresh() {
        didRetryInvalidCursor = false
        load(reset = true)
    }

    suspend fun loadMore() {
        if (!hasMore || nextCursor.isNullOrEmpty() || isLoading) return
        load(reset = false)
    }

    /**
     * POST /craft/skills. Success does not rewrite the list or the session.
     * Idempotency-in-progress retries the same client_id. Other failures keep it too.
     */
    suspend fun create(draft: CraftCreateDraft): CraftSkillDetail? {
        if (isSubmitting) return null
        submitError = null
        highlightedField = null
        notifyChanged()
        if (!V3SpiritGateRules.hasSpirit(session.snapshot)) {
            submitError = AppError.NotFound
            notifyChanged()
            return null
        }
        if (isOffline) {
            submitError = AppError.NetworkUnavailable
            notifyChanged()
            return null
        }
        val payload = try {
            CraftCreateRules.normalize(draft)
        } catch (error: CraftRequestException) {
            recordSubmit(error.error)
            return null
        }
        val account = accountUserId
        if (account == null || clientIds == null) {
            submitError = AppError.Unauthenticated
            notifyChanged()
            return null
        }
        val clientId = clientIds.clientId(V3ClientIdStore.CRAFT_CREATE, account)
        isSubmitting = true
        notifyChanged()
        try {
            var last: AppError = AppError.Unknown(requestId = "")
            for (attempt in 1..CREATE_ATTEMPTS) {
                try {
                    val detail = requireService().createSkill(
                        clientId = clientId,
                        title = payload.title,
                        keywords = payload.keywords,
                        description = payload.description,
                        referenceLinks = payload.referenceLinks,
                    )
                    clientIds.forget(V3ClientIdStore.CRAFT_CREATE, account)
                    lastCreated = detail
                    notifyChanged()
                    return detail
                } catch (error: CraftRequestException) {
                    last = error.error
                    if (error.error is AppError.IdempotencyInProgress && attempt < CREATE_ATTEMPTS) {
                        delay(IN_PROGRESS_DELAY_MS)
                        continue
                    }
                    recordSubmit(error.error)
                    return null
                } catch (error: ApiRequestException) {
                    last = error.error
                    if (error.error is AppError.IdempotencyInProgress && attempt < CREATE_ATTEMPTS) {
                        delay(IN_PROGRESS_DELAY_MS)
                        continue
                    }
                    recordSubmit(error.error)
                    return null
                }
            }
            recordSubmit(last)
            return null
        } finally {
            isSubmitting = false
            notifyChanged()
        }
    }

    private fun recordSubmit(error: AppError) {
        submitError = error
        highlightedField = (error as? AppError.InvalidInput)
            ?.field
            ?.let(CraftWriteInvalidField::fromApi)
        notifyChanged()
    }

    private suspend fun load(reset: Boolean) {
        if (!V3SpiritGateRules.hasSpirit(session.snapshot)) {
            skills = emptyList()
            totalPoints = 0
            nextCursor = null
            hasMore = false
            loadError = null
            listState = V3GatedListState.SPIRIT_REQUIRED
            notifyChanged()
            return
        }
        if (isOffline) {
            loadError = AppError.NetworkUnavailable
            listState = V3GatedListState.FAILED
            notifyChanged()
            return
        }
        isLoading = true
        notifyChanged()
        try {
            val page = requireService().listSkills(if (reset) null else nextCursor)
            skills = if (reset) page.skills else skills + page.skills
            totalPoints = page.totalPoints
            nextCursor = page.nextCursor
            hasMore = page.hasMore && !page.nextCursor.isNullOrEmpty()
            loadError = null
            listState = V3SpiritGateRules.listLoadState(
                hasSpirit = true,
                itemCount = skills.size,
                fetchError = null,
            )
        } catch (error: CraftRequestException) {
            handleLoadFailure(error.error, reset)
        } catch (error: ApiRequestException) {
            handleLoadFailure(error.error, reset)
        } finally {
            isLoading = false
            notifyChanged()
        }
    }

    private suspend fun handleLoadFailure(error: AppError, reset: Boolean) {
        if (error is AppError.InvalidCursor) {
            nextCursor = null
            hasMore = false
            if (!didRetryInvalidCursor) {
                didRetryInvalidCursor = true
                load(reset = true)
            } else {
                loadError = AppError.InvalidCursor
                listState = V3GatedListState.FAILED
            }
        } else {
            loadError = error
            listState = V3SpiritGateRules.listLoadState(
                hasSpirit = true,
                itemCount = null,
                fetchError = error,
            )
            if (reset) {
                skills = emptyList()
                totalPoints = 0
            }
        }
    }

    private fun notifyChanged() {
        changes.value += 1
    }

    private fun requireService(): CraftService = requireNotNull(craftService)

    private companion object {
        const val CREATE_ATTEMPTS: Int = 4
        const val IN_PROGRESS_DELAY_MS: Long = 450
    }
}
