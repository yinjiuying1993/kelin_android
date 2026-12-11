package com.kelin.app.data.ask

import com.kelin.app.data.network.dto.AskViewDto
import java.net.URLEncoder
import java.util.UUID

/** Paths under `/api/v1`. */
object AskPaths {
    const val QUESTIONS: String = "/ask/questions"
    const val RECENT: String = "/ask/questions/recent"
    const val HELPED: String = "/ask/helped"

    fun questions(view: AskViewDto, cursor: String? = null): String {
        val base = "$QUESTIONS?view=${view.wire}"
        return if (cursor.isNullOrEmpty()) base else "$base&cursor=${URLEncoder.encode(cursor, Charsets.UTF_8.name())}"
    }

    fun question(questionId: UUID): String = "$QUESTIONS/$questionId"

    fun turns(questionId: UUID): String = "${question(questionId)}/turns"

    fun rating(questionId: UUID): String = "${question(questionId)}/rating"

    fun spiritPublic(spiritId: UUID): String = "/spirits/$spiritId/public"

    private val AskViewDto.wire: String
        get() = when (this) {
            AskViewDto.ALL -> "all"
            AskViewDto.RATED -> "rated"
            AskViewDto.UNRATED -> "unrated"
        }
}
