@file:UseSerializers(LocalUuidSerializer::class)

package com.kelin.app.domain.model

import com.kelin.app.core.serialization.LocalUuidSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.util.UUID

enum class PactTheme {
    INTERVIEW,
    NOTES,
}

enum class PactStatus {
    ACTIVE,
    COMPLETED,
    ABANDONED,
}

enum class PactSessionStatus {
    READY,
    ANSWERED,
    SKIPPED,
}

@Serializable
data class PactPublic(
    val id: UUID,
    val theme: PactTheme,
    val title: String,
    val notesMemoryId: UUID?,
    val questionBankVersion: String,
    val status: PactStatus,
    val completedSessions: Int,
    val skippedSessions: Int,
    val completeness: Int,
    val scholarMark: String?,
    val weekStart: String,
    val startsAt: String,
    val endsAt: String,
    val version: Int,
    val createdAt: String,
)

data class PactQuestion(
    val questionId: String,
    val text: String,
)

data class PactSessionResource(
    val id: UUID,
    val pactId: UUID,
    val date: String,
    val dayIndex: Int?,
    val explain: String?,
    val questions: List<PactQuestion>,
    val questionBankVersion: String?,
    val status: PactSessionStatus,
    val rowVersion: Int,
)

data class PactAnswerFeedback(
    val summary: String,
    val improvements: List<String>,
)

data class PactMistake(
    val questionId: String,
    val category: String,
    val summary: String,
    val timesSeen: Int,
)

data class PactAnswerResource(
    val sessionId: UUID,
    val questionId: String,
    val feedback: PactAnswerFeedback,
    val answeredCount: Int,
    val rowVersion: Int,
    val finalized: Boolean,
    val score: Int?,
    val pactStatus: PactStatus?,
    val mistakes: List<PactMistake>,
)

data class PactMutation(
    val resourceType: String,
    val pact: PactPublic?,
    val session: PactSessionResource?,
    val answer: PactAnswerResource?,
    val patch: SessionPatch,
)

sealed class PactMutationError : Exception() {
    data object InvalidInput : PactMutationError()
    data object NotAllowed : PactMutationError()
    data object Conflict : PactMutationError()
    data object OfflineBlocked : PactMutationError()
    data object NetworkUnavailable : PactMutationError()
    data object DayClosed : PactMutationError()
    data object AlreadyActive : PactMutationError()
    data object Unknown : PactMutationError()
}

/** S08 display phase from server pact + today session (A7-T03). */
enum class PactPhase {
    UNSIGNED,
    ACTIVE,
    TODAY_COMPLETED,
    COMPLETED,
}
