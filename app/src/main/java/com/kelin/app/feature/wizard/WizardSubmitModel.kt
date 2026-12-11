package com.kelin.app.feature.wizard

import com.kelin.app.core.error.AppError
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.model.WizardPhase
import com.kelin.app.domain.model.WizardRequestException
import com.kelin.app.domain.model.WizardSubmitter
import com.kelin.app.domain.rules.WizardSubmitRules
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import java.util.UUID

/**
 * Shared submit machine for the four wizard entries (A5X-T01).
 * Waiting and result are different phases. This does not call the network.
 */
class WizardSubmitModel(
    val kind: WizardKind,
    private val submitter: WizardSubmitter,
) {
    var phase: WizardPhase = WizardPhase.FORM
        private set

    var clientId: UUID? = null
        private set

    var readingId: UUID? = null
        private set

    var failure: AppError? = null
        private set

    val showsRetry: Boolean
        get() = phase == WizardPhase.FAILED && (recovered || failure?.let(WizardSubmitRules::showsRetry) == true)

    internal var recovered = false
        private set

    private var abandoned: Boolean = false

    private var draftKey: String? = null

    internal fun restore(id: UUID, rejected: Boolean, rejectedDraftKey: String?) {
        if (phase == WizardPhase.WAITING ||
            (clientId == id && (!rejected || failure == AppError.ModerationRejected))
        ) return
        clientId = id
        readingId = null
        failure = AppError.ModerationRejected.takeIf { rejected }
        draftKey = rejectedDraftKey
        recovered = !rejected
        phase = WizardPhase.FAILED
    }

    internal fun clearCancelledAttemptWithoutRecord() {
        if (!recovered) return
        recovered = false
        clientId = null
        draftKey = null
        phase = WizardPhase.FORM
    }

    /**
     * Sends one ready draft. A null key is not ready and does not call the submitter.
     * After moderation, the same key keeps the client id. A changed key starts a new one.
     */
    suspend fun submitDraft(draftKey: String?) {
        if (draftKey == null || phase == WizardPhase.WAITING) return
        if (phase == WizardPhase.FAILED && clientId != null && showsRetry) return
        val sameRejectedDraft = phase == WizardPhase.FAILED &&
            failure is AppError.ModerationRejected &&
            clientId != null &&
            this.draftKey == draftKey
        if (!sameRejectedDraft) {
            clientId = UUID.randomUUID()
            this.draftKey = draftKey
        }
        abandoned = false
        recovered = false
        runAttempt()
    }

    suspend fun submit() {
        if (phase == WizardPhase.WAITING) return
        if (phase == WizardPhase.FAILED && clientId != null) return
        clientId = UUID.randomUUID()
        abandoned = false
        runAttempt()
    }

    suspend fun retry() {
        if (phase != WizardPhase.FAILED || clientId == null || !showsRetry) return
        abandoned = false
        runAttempt()
    }

    fun abandon() {
        if (phase != WizardPhase.WAITING && phase != WizardPhase.FAILED) return
        abandoned = true
        if (phase == WizardPhase.FAILED) {
            recovered = false
            clientId = null
            draftKey = null
            failure = null
            phase = WizardPhase.FORM
        }
    }

    private suspend fun runAttempt() {
        val id = requireNotNull(clientId)
        phase = WizardPhase.WAITING
        readingId = null
        failure = null
        var last: AppError = AppError.Unknown(requestId = "")
        recovered = false
        try {
            for (attempt in 1..ATTEMPTS) {
                try {
                    val reading = submitter.submit(kind, id)
                    currentCoroutineContext().ensureActive()
                    finish(reading)
                    return
                } catch (error: WizardRequestException) {
                    currentCoroutineContext().ensureActive()
                    last = error.error
                    if (error.error == AppError.IdempotencyInProgress && !abandoned && attempt < ATTEMPTS) {
                        delay(error.retryAfterMillis ?: WizardSubmitRules.RETRY_AFTER_MS)
                        continue
                    }
                    finishFailure(error.error)
                    return
                }
            }
            finishFailure(last)
        } catch (cancelled: CancellationException) {
            // Returning to the form or leaving the tab is not permission to start a new POST.
            if (clientId == id) {
                phase = WizardPhase.FAILED
                failure = null
                recovered = true
            }
            throw cancelled
        }
    }

    private fun finish(reading: UUID) {
        if (abandoned) {
            clientId = null
            draftKey = null
            readingId = null
            failure = null
            phase = WizardPhase.FORM
            return
        }
        readingId = reading
        clientId = null
        draftKey = null
        failure = null
        phase = WizardPhase.RESULT
    }

    private fun finishFailure(error: AppError) {
        if (abandoned) {
            clientId = null
            draftKey = null
            readingId = null
            failure = null
            phase = WizardPhase.FORM
            return
        }
        readingId = null
        failure = error
        if (WizardSubmitRules.clearsClientId(error)) {
            clientId = null
            draftKey = null
            phase = WizardPhase.FORM
        } else {
            phase = WizardPhase.FAILED
        }
    }

    private companion object {
        const val ATTEMPTS: Int = 3
    }
}
