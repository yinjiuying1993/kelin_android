package com.kelin.app.feature.ask

import com.kelin.app.core.error.AppError
import com.kelin.app.core.session.SessionSnapshotReader
import com.kelin.app.data.ask.AskMapper
import com.kelin.app.data.ask.AskService
import com.kelin.app.data.v3.V3ClientIdStore
import com.kelin.app.domain.model.AskQuestion
import com.kelin.app.domain.model.AskTurn
import com.kelin.app.domain.model.AskTurnRole
import com.kelin.app.domain.model.CraftRequestException
import com.kelin.app.domain.rules.AskQuestionRules
import com.kelin.app.domain.rules.V3SpiritGateCopy
import com.kelin.app.domain.rules.V3SpiritGateRules
import kotlinx.coroutines.delay
import java.util.UUID

/**
 * Question detail and one follow-up (A3X-T13).
 * The follow-up body is client_id and text. A successful reply is kept,
 * then the detail is reloaded when the server already has that sentence.
 * ASK_CLOSED stops further follow-ups and does not invent a rating score.
 */
class AskQuestionDetailModel(
    private val questionId: UUID,
    private val session: SessionSnapshotReader,
    private val askService: AskService? = null,
    var isOffline: Boolean = false,
    private val clientIds: V3ClientIdStore? = null,
    private val accountUserId: UUID? = null,
    initialQuestion: AskQuestion? = null,
) {
    var question: AskQuestion? = initialQuestion
        private set

    var followError: AppError? = null
        private set

    var followClosed: Boolean = initialQuestion?.rated == true
        private set

    var statusMessage: String? = null
        private set

    val canSendFollowUp: Boolean
        get() = question != null && question?.rated != true && !followClosed && !isOffline

    /** The spirit UUID on this question. A display name is not an id. */
    fun profileSpiritId(): UUID? = question?.spiritId

    suspend fun load() {
        if (!V3SpiritGateRules.hasSpirit(session.snapshot)) {
            statusMessage = V3SpiritGateCopy.askBlocked.title
            question = null
            return
        }
        if (isOffline) {
            followError = AppError.NetworkUnavailable
            return
        }
        try {
            question = requireService().fetchQuestion(questionId)
            followClosed = question?.rated == true
            statusMessage = null
            followError = null
        } catch (error: Exception) {
            followError = error.toAskAppErrorOrRethrow()
        }
    }

    suspend fun sendFollowUp(rawText: String) {
        if (!canSendFollowUp) return
        followError = null
        val text = try {
            AskQuestionRules.normalizedTurnText(rawText)
        } catch (error: CraftRequestException) {
            followError = error.error
            return
        }
        val account = accountUserId
        val ids = clientIds
        if (account == null || ids == null) {
            followError = AppError.Unauthenticated
            return
        }
        append(AskTurn(AskTurnRole.USER, text))
        val clientId = ids.clientId(V3ClientIdStore.askTurn(questionId), account)
        var last: AppError = AppError.Unknown(requestId = "")
        for (attempt in 1..ATTEMPTS) {
            try {
                val result = requireService().sendFollowUp(
                    questionId,
                    AskMapper.followRequest(clientId, text),
                )
                if (result.questionId != questionId) {
                    removeOptimistic(text)
                    followError = AppError.Decoding
                    return
                }
                append(AskTurn(AskTurnRole.SPIRIT, result.reply))
                ids.forget(V3ClientIdStore.askTurn(questionId), account)
                reload(text)
                return
            } catch (error: Exception) {
                val appError = error.toAskAppErrorOrRethrow()
                last = appError
                if (appError is AppError.IdempotencyInProgress && attempt < ATTEMPTS) {
                    delay(IN_PROGRESS_DELAY_MS)
                    continue
                }
                removeOptimistic(text)
                if (appError is AppError.AskClosed) {
                    followClosed = true
                }
                followError = appError
                return
            }
        }
        removeOptimistic(text)
        followError = last
    }

    private suspend fun reload(sentText: String) {
        val refreshed = try {
            requireService().fetchQuestion(questionId)
        } catch (error: Exception) {
            error.toAskAppErrorOrRethrow()
            return
        }
        val serverHasSentText = refreshed.turns.any { it.role == AskTurnRole.USER && it.text == sentText }
        if (serverHasSentText) {
            question = refreshed
            followClosed = refreshed.rated
        }
    }

    private fun append(turn: AskTurn) {
        val current = question ?: return
        question = current.copy(turns = current.turns + turn)
    }

    private fun removeOptimistic(text: String) {
        val current = question ?: return
        val last = current.turns.lastOrNull() ?: return
        if (last.role == AskTurnRole.USER && last.text == text) {
            question = current.copy(turns = current.turns.dropLast(1))
        }
    }

    private fun requireService(): AskService = requireNotNull(askService)

    private companion object {
        const val ATTEMPTS: Int = 4
        const val IN_PROGRESS_DELAY_MS: Long = 450
    }
}
