package com.kelin.app.feature.pact

import com.kelin.app.core.session.SessionPatchApplier
import com.kelin.app.core.session.SessionSnapshotReader
import com.kelin.app.data.pact.PactClientIdStore
import com.kelin.app.data.pact.PactService
import com.kelin.app.domain.model.PactAnswerResource
import com.kelin.app.domain.model.PactMutation
import com.kelin.app.domain.model.PactMutationError
import com.kelin.app.domain.model.PactPhase
import com.kelin.app.domain.model.PactPublic
import com.kelin.app.domain.model.PactQuestion
import com.kelin.app.domain.model.PactSessionResource
import com.kelin.app.domain.model.PactSessionStatus
import com.kelin.app.domain.model.PactTheme
import com.kelin.app.domain.model.SessionStoreError
import com.kelin.app.domain.model.SpiritStatus
import com.kelin.app.domain.model.toSpiritStatus
import com.kelin.app.domain.rules.PactPresentationRules
import com.kelin.app.domain.rules.PactSubmissionRules
import com.kelin.app.domain.rules.RoomPresenceRules
import java.util.UUID

/**
 * Pact create / session / answer / skip (A7-T03).
 * Never invents score / completeness / bond; never calls complete.
 */
class PactFeatureModel(
    private val session: SessionSnapshotReader,
    private val pactService: PactService? = null,
    private val patchApplier: SessionPatchApplier? = null,
    private val clientIds: PactClientIdStore? = null,
    private val accountUserId: UUID? = null,
    var isOffline: Boolean = false,
) {
    val snapshotVersion: Int
        get() = session.snapshotVersion

    val primaryStatus: SpiritStatus?
        get() {
            val spiritStatus = session.snapshot?.spirit?.status?.toSpiritStatus() ?: return null
            val roomStatus = session.snapshot?.room?.status?.toSpiritStatus()
            return RoomPresenceRules.displayedStatus(room = roomStatus, spirit = spiritStatus)
        }

    val activePact: PactPublic?
        get() = session.snapshot?.activePact

    var todaySession: PactSessionResource? = null
        private set

    var answeredCount: Int = 0
        private set

    var lastAnswer: PactAnswerResource? = null
        private set

    var themeDraft: PactTheme = PactTheme.INTERVIEW

    var titleDraft: String = ""

    var notesMemoryIdDraft: String = ""

    var answerDraft: String = ""

    var skipConfirmOpen: Boolean = false

    var isMutating: Boolean = false
        private set

    var mutationError: PactMutationError? = null
        private set

    var lastMutation: PactMutation? = null
        private set

    var lastUsedClientId: UUID? = null
        private set

    val phase: PactPhase
        get() = PactSubmissionRules.phase(activePact, todaySession)

    val phaseTitle: String
        get() = PactPresentationRules.phaseTitle(phase)

    val currentQuestion: PactQuestion?
        get() = todaySession?.let { PactSubmissionRules.questionAt(it, answeredCount) }

    val canCreate: Boolean
        get() = PactPresentationRules.canCreate(
            status = primaryStatus,
            pact = activePact,
            isOffline = isOffline,
            isMutating = isMutating,
        )

    val canOpenSession: Boolean
        get() = PactPresentationRules.canOpenSession(
            status = primaryStatus,
            pact = activePact,
            todaySession = todaySession,
            isOffline = isOffline,
            isMutating = isMutating,
        )

    val canAnswer: Boolean
        get() = PactPresentationRules.canAnswer(
            status = primaryStatus,
            pact = activePact,
            todaySession = todaySession,
            answeredCount = answeredCount,
            isOffline = isOffline,
            isMutating = isMutating,
        )

    val canSkip: Boolean
        get() = PactPresentationRules.canSkip(
            status = primaryStatus,
            pact = activePact,
            todaySession = todaySession,
            isOffline = isOffline,
            isMutating = isMutating,
        )

    fun bindTodaySession(session: PactSessionResource?) {
        todaySession = session
        answeredCount = when (session?.status) {
            PactSessionStatus.ANSWERED -> session.questions.size
            PactSessionStatus.SKIPPED -> session.questions.size
            else -> answeredCount.coerceAtMost(session?.questions?.size ?: 0)
        }
    }

    suspend fun submitCreate() {
        val title = try {
            PactSubmissionRules.validateTitle(titleDraft)
        } catch (_: IllegalArgumentException) {
            mutationError = PactMutationError.InvalidInput
            return
        }
        val notesId = try {
            PactSubmissionRules.requireNotesMemoryId(themeDraft, notesMemoryIdDraft.ifBlank { null })
        } catch (_: IllegalArgumentException) {
            mutationError = PactMutationError.InvalidInput
            return
        }
        if (!canCreate) {
            mutationError = gateError()
            return
        }
        val key = PactClientIdStore.createKey(themeDraft.name.lowercase())
        runMutation(key) { clientId ->
            requireService().create(
                theme = themeDraft,
                title = title,
                notesMemoryId = notesId,
                clientId = clientId,
            )
        }
        if (mutationError == null) {
            titleDraft = ""
            notesMemoryIdDraft = ""
        }
    }

    suspend fun submitOpenSession() {
        val pact = activePact ?: run {
            mutationError = PactMutationError.NotAllowed
            return
        }
        if (!canOpenSession) {
            mutationError = gateError()
            return
        }
        val key = PactClientIdStore.sessionKey(pact.id)
        runMutation(key) { clientId ->
            requireService().openSession(pactId = pact.id, clientId = clientId)
        }
        lastMutation?.session?.let { opened ->
            todaySession = opened
            answeredCount = 0
        }
    }

    suspend fun submitAnswer() {
        val session = todaySession ?: run {
            mutationError = PactMutationError.NotAllowed
            return
        }
        val question = currentQuestion ?: run {
            mutationError = PactMutationError.NotAllowed
            return
        }
        val text = try {
            PactSubmissionRules.validateAnswerText(answerDraft)
        } catch (_: IllegalArgumentException) {
            mutationError = PactMutationError.InvalidInput
            return
        }
        if (!canAnswer) {
            mutationError = gateError()
            return
        }
        val key = PactClientIdStore.answerKey(session.id, question.questionId)
        runMutation(key) { clientId ->
            requireService().answer(
                sessionId = session.id,
                expectedSessionVersion = session.rowVersion,
                questionId = question.questionId,
                text = text,
                clientId = clientId,
            )
        }
        val answer = lastMutation?.answer
        if (mutationError == null && answer != null) {
            lastAnswer = answer
            answeredCount = answer.answeredCount
            todaySession = session.copy(rowVersion = answer.rowVersion)
            if (answer.finalized) {
                todaySession = todaySession?.copy(status = PactSessionStatus.ANSWERED)
            }
            answerDraft = ""
        }
    }

    suspend fun submitSkip() {
        val pact = activePact ?: run {
            mutationError = PactMutationError.NotAllowed
            return
        }
        if (!canSkip) {
            mutationError = gateError()
            return
        }
        val sessionDate = todaySession?.date ?: run {
            mutationError = PactMutationError.InvalidInput
            return
        }
        val key = PactClientIdStore.skipKey(pact.id, sessionDate)
        runMutation(key) { clientId ->
            requireService().skip(
                pactId = pact.id,
                sessionDate = sessionDate,
                clientId = clientId,
            )
        }
        lastMutation?.session?.let { skipped ->
            todaySession = skipped
            answeredCount = skipped.questions.size
        }
        skipConfirmOpen = false
    }

    private suspend fun runMutation(
        key: String,
        work: suspend (UUID) -> PactMutation,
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
                mutationError = PactMutationError.Conflict
                return
            } catch (_: SessionStoreError.MissingSnapshot) {
                mutationError = PactMutationError.Conflict
                return
            }
            forgetClientId(key)
        } catch (error: PactMutationError) {
            mutationError = error
        } finally {
            isMutating = false
        }
    }

    private fun gateError(): PactMutationError = when {
        isOffline -> PactMutationError.OfflineBlocked
        else -> PactMutationError.NotAllowed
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

    private fun requireService(): PactService =
        pactService ?: error("PactService required for pact mutations")
}
