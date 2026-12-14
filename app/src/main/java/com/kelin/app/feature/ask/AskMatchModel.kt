package com.kelin.app.feature.ask

import com.kelin.app.core.error.AppError
import com.kelin.app.core.session.SessionSnapshotReader
import com.kelin.app.data.ask.AskMapper
import com.kelin.app.data.ask.AskService
import com.kelin.app.data.v3.V3ClientIdStore
import com.kelin.app.domain.model.AskMatchOutcome
import com.kelin.app.domain.model.CraftRequestException
import com.kelin.app.domain.rules.AskQuestionRules
import com.kelin.app.domain.rules.V3SpiritGateCopy
import com.kelin.app.domain.rules.V3SpiritGateRules
import kotlinx.coroutines.delay
import java.util.UUID

/**
 * One ask submit (A3X-T11).
 * A matched result shows the returned question. Unmatched is a finished empty result:
 * the call is not repeated and the client_id is not replaced for another try.
 */
class AskMatchModel(
    private val session: SessionSnapshotReader,
    private val askService: AskService? = null,
    var isOffline: Boolean = false,
    private val clientIds: V3ClientIdStore? = null,
    private val accountUserId: UUID? = null,
) {
    var outcome: AskMatchOutcome? = null
        private set

    var loadError: AppError? = null
        private set

    var statusMessage: String? = null
        private set

    suspend fun submit(rawText: String) {
        if (outcome != null) return
        loadError = null
        if (!V3SpiritGateRules.hasSpirit(session.snapshot)) {
            statusMessage = V3SpiritGateCopy.askBlocked.title
            return
        }
        if (isOffline) {
            loadError = AppError.NetworkUnavailable
            return
        }
        val text = try {
            AskQuestionRules.normalizedQuestionText(rawText)
        } catch (error: CraftRequestException) {
            loadError = error.error
            return
        }
        val account = accountUserId
        val ids = clientIds
        if (account == null || ids == null) {
            loadError = AppError.Unauthenticated
            return
        }
        val clientId = ids.clientId(V3ClientIdStore.ASK_MATCH, account)
        var last: AppError = AppError.Unknown(requestId = "")
        for (attempt in 1..ATTEMPTS) {
            try {
                val result = requireService().submitQuestion(AskMapper.submitRequest(clientId, text))
                ids.forget(V3ClientIdStore.ASK_MATCH, account)
                outcome = if (result.matched) {
                    AskMatchOutcome.Matched(requireNotNull(result.question))
                } else {
                    AskMatchOutcome.Unmatched(text)
                }
                return
            } catch (error: Exception) {
                val appError = error.toAskAppErrorOrRethrow()
                last = appError
                if (appError is AppError.IdempotencyInProgress && attempt < ATTEMPTS) {
                    delay(IN_PROGRESS_DELAY_MS)
                    continue
                }
                loadError = appError
                return
            }
        }
        loadError = last
    }

    private fun requireService(): AskService = requireNotNull(askService)

    private companion object {
        const val ATTEMPTS: Int = 4
        const val IN_PROGRESS_DELAY_MS: Long = 450
    }
}
