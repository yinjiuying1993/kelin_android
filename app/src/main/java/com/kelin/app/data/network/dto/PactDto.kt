package com.kelin.app.data.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
enum class PactThemeDto {
    @SerialName("interview")
    INTERVIEW,

    @SerialName("notes")
    NOTES,
}

@Serializable
enum class PactStatusDto {
    @SerialName("active")
    ACTIVE,

    @SerialName("completed")
    COMPLETED,

    @SerialName("abandoned")
    ABANDONED,
}

@Serializable
enum class PactSessionStatusDto {
    @SerialName("ready")
    READY,

    @SerialName("answered")
    ANSWERED,

    @SerialName("skipped")
    SKIPPED,
}

@Serializable
data class PactPublicDto(
    val type: String,
    val id: String,
    val theme: PactThemeDto,
    val title: String,
    @SerialName("notes_memory_id") val notesMemoryId: String? = null,
    @SerialName("question_bank_version") val questionBankVersion: String,
    val status: PactStatusDto,
    @SerialName("completed_sessions") val completedSessions: Int,
    @SerialName("skipped_sessions") val skippedSessions: Int,
    val completeness: Int,
    @SerialName("scholar_mark") val scholarMark: String? = null,
    @SerialName("week_start") val weekStart: String,
    @SerialName("starts_at") val startsAt: String,
    @SerialName("ends_at") val endsAt: String,
    val version: Int,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class PactQuestionDto(
    @SerialName("question_id") val questionId: String,
    val text: String,
)

@Serializable
data class PactSessionResourceDto(
    val type: String,
    val id: String,
    @SerialName("pact_id") val pactId: String,
    val date: String,
    @SerialName("day_index") val dayIndex: Int? = null,
    val explain: String? = null,
    val questions: List<PactQuestionDto> = emptyList(),
    @SerialName("question_bank_version") val questionBankVersion: String? = null,
    val status: PactSessionStatusDto,
    @SerialName("row_version") val rowVersion: Int,
)

@Serializable
data class PactAnswerFeedbackDto(
    val summary: String,
    val improvements: List<String> = emptyList(),
)

@Serializable
data class PactMistakeDto(
    @SerialName("question_id") val questionId: String,
    val category: String,
    val summary: String,
    @SerialName("times_seen") val timesSeen: Int,
)

@Serializable
data class PactAnswerResourceDto(
    val type: String,
    @SerialName("session_id") val sessionId: String,
    @SerialName("question_id") val questionId: String,
    val feedback: PactAnswerFeedbackDto,
    @SerialName("answered_count") val answeredCount: Int,
    @SerialName("row_version") val rowVersion: Int,
    val finalized: Boolean,
    val score: Int? = null,
    @SerialName("pact_status") val pactStatus: PactStatusDto? = null,
    val mistakes: List<PactMistakeDto> = emptyList(),
)

@Serializable
data class PactCreateRequestDto(
    @SerialName("client_id") val clientId: String,
    val theme: PactThemeDto,
    val title: String,
    @SerialName("notes_memory_id") val notesMemoryId: String? = null,
)

@Serializable
data class PactSessionRequestDto(
    @SerialName("client_id") val clientId: String,
    @SerialName("pact_id") val pactId: String,
)

@Serializable
data class PactAnswerRequestDto(
    @SerialName("client_id") val clientId: String,
    @SerialName("session_id") val sessionId: String,
    @SerialName("expected_session_version") val expectedSessionVersion: Int,
    @SerialName("question_id") val questionId: String,
    val text: String,
)

@Serializable
data class PactSkipRequestDto(
    @SerialName("client_id") val clientId: String,
    @SerialName("pact_id") val pactId: String,
    @SerialName("session_date") val sessionDate: String,
)

/** Pact mutations use typed resources; decode via JsonObject then typed DTO. */
@Serializable
data class PactMutationResultDto(
    val resource: JsonObject,
    val patch: SessionPatchDto,
    val quotas: List<QuotaUsageDto> = emptyList(),
    val events: List<MutationEventDto> = emptyList(),
)
