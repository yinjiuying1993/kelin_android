package com.kelin.app.data.pact

import com.kelin.app.data.network.dto.PactAnswerRequestDto
import com.kelin.app.data.network.dto.PactCreateRequestDto
import com.kelin.app.data.network.dto.PactSessionRequestDto
import com.kelin.app.data.network.dto.PactSkipRequestDto
import com.kelin.app.data.network.dto.PactThemeDto
import com.kelin.app.domain.model.PactTheme
import java.util.UUID

object PactPaths {
    const val CREATE_PATH: String = "/pacts"
    const val SESSION_PATH: String = "/pact-session"
    const val ANSWER_PATH: String = "/pact-answer"
    const val SKIP_PATH: String = "/pact-skip"

    /** Public complete route must never be called (A7-T03). */
    fun forbiddenCompletePath(pactId: UUID): String = "/pacts/$pactId/complete"

    fun createBody(
        clientId: UUID,
        theme: PactTheme,
        title: String,
        notesMemoryId: String?,
    ): PactCreateRequestDto =
        PactCreateRequestDto(
            clientId = clientId.toString(),
            theme = themeDto(theme),
            title = title,
            notesMemoryId = notesMemoryId,
        )

    fun sessionBody(
        clientId: UUID,
        pactId: UUID,
    ): PactSessionRequestDto =
        PactSessionRequestDto(
            clientId = clientId.toString(),
            pactId = pactId.toString(),
        )

    fun answerBody(
        clientId: UUID,
        sessionId: UUID,
        expectedSessionVersion: Int,
        questionId: String,
        text: String,
    ): PactAnswerRequestDto =
        PactAnswerRequestDto(
            clientId = clientId.toString(),
            sessionId = sessionId.toString(),
            expectedSessionVersion = expectedSessionVersion,
            questionId = questionId,
            text = text,
        )

    fun skipBody(
        clientId: UUID,
        pactId: UUID,
        sessionDate: String,
    ): PactSkipRequestDto =
        PactSkipRequestDto(
            clientId = clientId.toString(),
            pactId = pactId.toString(),
            sessionDate = sessionDate,
        )

    fun themeDto(theme: PactTheme): PactThemeDto = when (theme) {
        PactTheme.INTERVIEW -> PactThemeDto.INTERVIEW
        PactTheme.NOTES -> PactThemeDto.NOTES
    }
}
