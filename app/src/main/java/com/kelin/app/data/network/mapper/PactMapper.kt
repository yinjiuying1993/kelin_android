package com.kelin.app.data.network.mapper

import com.kelin.app.data.network.dto.PactAnswerFeedbackDto
import com.kelin.app.data.network.dto.PactAnswerResourceDto
import com.kelin.app.data.network.dto.PactMistakeDto
import com.kelin.app.data.network.dto.PactMutationResultDto
import com.kelin.app.data.network.dto.PactPublicDto
import com.kelin.app.data.network.dto.PactQuestionDto
import com.kelin.app.data.network.dto.PactSessionResourceDto
import com.kelin.app.data.network.dto.PactSessionStatusDto
import com.kelin.app.data.network.dto.PactStatusDto
import com.kelin.app.data.network.dto.PactThemeDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.domain.model.PactAnswerFeedback
import com.kelin.app.domain.model.PactAnswerResource
import com.kelin.app.domain.model.PactMistake
import com.kelin.app.domain.model.PactMutation
import com.kelin.app.domain.model.PactPublic
import com.kelin.app.domain.model.PactQuestion
import com.kelin.app.domain.model.PactSessionResource
import com.kelin.app.domain.model.PactSessionStatus
import com.kelin.app.domain.model.PactStatus
import com.kelin.app.domain.model.PactTheme
import kotlinx.serialization.json.jsonPrimitive
import java.util.UUID

object PactMapper {
    fun toDomain(dto: PactPublicDto): PactPublic {
        require(dto.type == "pact") { "pact type" }
        require(dto.version >= 1) { "pact version" }
        require(dto.completedSessions >= 0) { "completed_sessions" }
        require(dto.skippedSessions >= 0) { "skipped_sessions" }
        require(dto.completeness in 0..100) { "completeness" }
        return PactPublic(
            id = UUID.fromString(dto.id),
            theme = dto.theme.toDomain(),
            title = dto.title,
            notesMemoryId = dto.notesMemoryId?.let(UUID::fromString),
            questionBankVersion = dto.questionBankVersion,
            status = dto.status.toDomain(),
            completedSessions = dto.completedSessions,
            skippedSessions = dto.skippedSessions,
            completeness = dto.completeness,
            scholarMark = dto.scholarMark,
            weekStart = dto.weekStart,
            startsAt = dto.startsAt,
            endsAt = dto.endsAt,
            version = dto.version,
            createdAt = dto.createdAt,
        )
    }

    fun toDomain(dto: PactSessionResourceDto): PactSessionResource {
        require(dto.type == "pact_session") { "pact_session type" }
        require(dto.rowVersion >= 1) { "row_version" }
        return PactSessionResource(
            id = UUID.fromString(dto.id),
            pactId = UUID.fromString(dto.pactId),
            date = dto.date,
            dayIndex = dto.dayIndex,
            explain = dto.explain,
            questions = dto.questions.map(::toDomain),
            questionBankVersion = dto.questionBankVersion,
            status = dto.status.toDomain(),
            rowVersion = dto.rowVersion,
        )
    }

    fun toDomain(dto: PactAnswerResourceDto): PactAnswerResource {
        require(dto.type == "pact_answer") { "pact_answer type" }
        require(dto.answeredCount >= 0) { "answered_count" }
        require(dto.rowVersion >= 1) { "row_version" }
        if (!dto.finalized) {
            require(dto.score == null) { "score only when finalized" }
        }
        return PactAnswerResource(
            sessionId = UUID.fromString(dto.sessionId),
            questionId = dto.questionId,
            feedback = toDomain(dto.feedback),
            answeredCount = dto.answeredCount,
            rowVersion = dto.rowVersion,
            finalized = dto.finalized,
            score = dto.score,
            pactStatus = dto.pactStatus?.toDomain(),
            mistakes = dto.mistakes.map(::toDomain),
        )
    }

    fun toDomain(
        result: PactMutationResultDto,
        serverTime: String? = null,
    ): PactMutation {
        val patch = SessionPatchMapper.toDomain(result, serverTime)
        val type = result.resource.getValue("type").jsonPrimitive.content
        return when (type) {
            "pact" -> {
                val resource = KelinJson.api.decodeFromJsonElement(
                    PactPublicDto.serializer(),
                    result.resource,
                )
                PactMutation(
                    resourceType = type,
                    pact = toDomain(resource),
                    session = null,
                    answer = null,
                    patch = patch,
                )
            }
            "pact_session" -> {
                val resource = KelinJson.api.decodeFromJsonElement(
                    PactSessionResourceDto.serializer(),
                    result.resource,
                )
                PactMutation(
                    resourceType = type,
                    pact = patch.pact,
                    session = toDomain(resource),
                    answer = null,
                    patch = patch,
                )
            }
            "pact_answer" -> {
                val resource = KelinJson.api.decodeFromJsonElement(
                    PactAnswerResourceDto.serializer(),
                    result.resource,
                )
                PactMutation(
                    resourceType = type,
                    pact = patch.pact,
                    session = null,
                    answer = toDomain(resource),
                    patch = patch,
                )
            }
            else -> error("unknown pact resource type: $type")
        }
    }

    private fun toDomain(dto: PactQuestionDto): PactQuestion {
        require(dto.questionId.isNotBlank()) { "question_id" }
        require(dto.text.isNotBlank()) { "question text" }
        require(!dto.questionId.contains("prompt", ignoreCase = true)) {
            "public question field is text, not prompt"
        }
        return PactQuestion(questionId = dto.questionId, text = dto.text)
    }

    private fun toDomain(dto: PactAnswerFeedbackDto): PactAnswerFeedback =
        PactAnswerFeedback(summary = dto.summary, improvements = dto.improvements)

    private fun toDomain(dto: PactMistakeDto): PactMistake =
        PactMistake(
            questionId = dto.questionId,
            category = dto.category,
            summary = dto.summary,
            timesSeen = dto.timesSeen,
        )

    private fun PactThemeDto.toDomain(): PactTheme = when (this) {
        PactThemeDto.INTERVIEW -> PactTheme.INTERVIEW
        PactThemeDto.NOTES -> PactTheme.NOTES
    }

    private fun PactStatusDto.toDomain(): PactStatus = when (this) {
        PactStatusDto.ACTIVE -> PactStatus.ACTIVE
        PactStatusDto.COMPLETED -> PactStatus.COMPLETED
        PactStatusDto.ABANDONED -> PactStatus.ABANDONED
    }

    private fun PactSessionStatusDto.toDomain(): PactSessionStatus = when (this) {
        PactSessionStatusDto.READY -> PactSessionStatus.READY
        PactSessionStatusDto.ANSWERED -> PactSessionStatus.ANSWERED
        PactSessionStatusDto.SKIPPED -> PactSessionStatus.SKIPPED
    }
}
