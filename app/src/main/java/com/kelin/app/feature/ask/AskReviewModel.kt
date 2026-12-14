package com.kelin.app.feature.ask

import com.kelin.app.core.error.AppError
import com.kelin.app.core.session.SessionSnapshotReader
import com.kelin.app.data.ask.AskMapper
import com.kelin.app.data.ask.AskService
import com.kelin.app.data.v3.V3ClientIdStore
import com.kelin.app.domain.model.AskQuestion
import com.kelin.app.domain.rules.AskRatingChoice
import com.kelin.app.domain.rules.V3SpiritGateCopy
import com.kelin.app.domain.rules.V3SpiritGateRules
import kotlinx.coroutines.delay
import java.util.UUID

/**
 * One ask rating (A3X-T14).
 * The body is client_id and a rating label. The locked label is the one returned,
 * which stays the first rating on a repeat. Points are not added here.
 */
class AskReviewModel(
    private val questionId: UUID,
    private val session: SessionSnapshotReader,
    private val askService: AskService? = null,
    var isOffline: Boolean = false,
    private val clientIds: V3ClientIdStore? = null,
    private val accountUserId: UUID? = null,
) {
    var question: AskQuestion? = null
        private set

    var selection: AskRatingChoice = AskRatingChoice.SATISFIED

    var lockedRating: String? = null
        private set

    var submitError: AppError? = null
        private set

    var statusMessage: String? = null
        private set

    val canSubmit: Boolean
        get() = question != null && lockedRating == null && !isOffline &&
            V3SpiritGateRules.hasSpirit(session.snapshot)

    suspend fun load() {
        if (!V3SpiritGateRules.hasSpirit(session.snapshot)) {
            statusMessage = V3SpiritGateCopy.askBlocked.title
            question = null
            return
        }
        if (isOffline) {
            submitError = AppError.NetworkUnavailable
            question = null
            return
        }
        try {
            val loaded = requireService().fetchQuestion(questionId)
            question = loaded
            val existing = loaded.rating
            if (loaded.rated && existing != null) {
                lock(existing)
            }
            statusMessage = null
            submitError = null
        } catch (error: Exception) {
            submitError = error.toAskAppErrorOrRethrow()
            question = null
        }
    }

    suspend fun submit(): Boolean {
        if (!canSubmit) return false
        submitError = null
        val account = accountUserId
        val ids = clientIds
        if (account == null || ids == null) {
            submitError = AppError.Unauthenticated
            return false
        }
        val clientId = ids.clientId(V3ClientIdStore.askRating(questionId), account)
        var last: AppError = AppError.Unknown(requestId = "")
        for (attempt in 1..ATTEMPTS) {
            try {
                val result = requireService().submitRating(
                    questionId,
                    AskMapper.ratingRequest(clientId, selection),
                )
                if (result.questionId != questionId) {
                    submitError = AppError.Decoding
                    return false
                }
                lock(result.rating)
                ids.forget(V3ClientIdStore.askRating(questionId), account)
                reload()
                return true
            } catch (error: Exception) {
                val appError = error.toAskAppErrorOrRethrow()
                last = appError
                if (appError is AppError.IdempotencyInProgress && attempt < ATTEMPTS) {
                    delay(IN_PROGRESS_DELAY_MS)
                    continue
                }
                submitError = appError
                return false
            }
        }
        submitError = last
        return false
    }

    private suspend fun reload() {
        val refreshed = try {
            requireService().fetchQuestion(questionId)
        } catch (error: Exception) {
            error.toAskAppErrorOrRethrow()
            return
        }
        question = refreshed
        val rating = refreshed.rating
        if (refreshed.rated && rating != null) {
            lock(rating)
        }
    }

    private fun lock(rating: String) {
        lockedRating = rating
        AskRatingChoice.fromWire(rating)?.let { selection = it }
    }

    private fun requireService(): AskService = requireNotNull(askService)

    private companion object {
        const val ATTEMPTS: Int = 4
        const val IN_PROGRESS_DELAY_MS: Long = 450
    }
}
