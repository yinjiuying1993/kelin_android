package com.kelin.app.domain.rules

import com.kelin.app.domain.model.PactPhase
import com.kelin.app.domain.model.PactPublic
import com.kelin.app.domain.model.PactSessionResource
import com.kelin.app.domain.model.PactSessionStatus
import com.kelin.app.domain.model.PactStatus
import com.kelin.app.domain.model.PactTheme
import com.kelin.app.domain.model.SpiritStatus

/**
 * A7-T03 pact create / session / answer / skip.
 * No client complete route; no local score / completeness / bond math.
 */
object PactSubmissionRules {
    const val TITLE_MIN: Int = 1
    const val TITLE_MAX: Int = 80
    const val ANSWER_MIN: Int = 1
    const val ANSWER_MAX: Int = 4_000
    const val QUESTIONS_PER_SESSION: Int = 3

    fun allowsPactActions(status: SpiritStatus): Boolean =
        status != SpiritStatus.LOST

    fun validateTitle(raw: String): String {
        val title = raw.trim()
        require(title.length in TITLE_MIN..TITLE_MAX) {
            "pact title must be $TITLE_MIN–$TITLE_MAX chars"
        }
        return title
    }

    fun validateAnswerText(raw: String): String {
        val text = raw.trim()
        require(text.length in ANSWER_MIN..ANSWER_MAX) {
            "pact answer must be $ANSWER_MIN–$ANSWER_MAX chars"
        }
        return text
    }

    fun requireNotesMemoryId(
        theme: PactTheme,
        notesMemoryId: String?,
    ): String? = when (theme) {
        PactTheme.INTERVIEW -> {
            require(notesMemoryId.isNullOrBlank()) {
                "interview must not send notes_memory_id"
            }
            null
        }
        PactTheme.NOTES -> {
            val id = notesMemoryId?.trim().orEmpty()
            require(id.isNotEmpty()) { "notes theme requires notes_memory_id" }
            id
        }
    }

    fun nextQuestion(session: PactSessionResource): com.kelin.app.domain.model.PactQuestion? {
        require(session.questions.size <= QUESTIONS_PER_SESSION) {
            "session must have at most $QUESTIONS_PER_SESSION questions"
        }
        // answered_count is tracked on feature; here return by index externally.
        return session.questions.firstOrNull()
    }

    fun questionAt(
        session: PactSessionResource,
        answeredCount: Int,
    ): com.kelin.app.domain.model.PactQuestion? =
        session.questions.getOrNull(answeredCount)

    fun phase(
        pact: PactPublic?,
        todaySession: PactSessionResource?,
    ): PactPhase {
        if (pact == null) return PactPhase.UNSIGNED
        if (pact.status == PactStatus.COMPLETED) return PactPhase.COMPLETED
        if (pact.status != PactStatus.ACTIVE) return PactPhase.UNSIGNED
        val sessionStatus = todaySession?.status
        if (sessionStatus == PactSessionStatus.ANSWERED ||
            sessionStatus == PactSessionStatus.SKIPPED
        ) {
            return PactPhase.TODAY_COMPLETED
        }
        return PactPhase.ACTIVE
    }
}
