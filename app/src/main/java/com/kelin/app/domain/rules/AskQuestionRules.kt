package com.kelin.app.domain.rules

import com.kelin.app.core.error.AppError
import com.kelin.app.domain.model.CraftRequestException

/** Ask submit text is 1 to 500 characters after trim. */
object AskQuestionRules {
    const val MAX_TEXT_LENGTH: Int = 500

    fun normalizedQuestionText(raw: String): String = normalizedText(raw)

    fun normalizedTurnText(raw: String): String = normalizedText(raw)

    private fun normalizedText(raw: String): String {
        val trimmed = raw.trim()
        val length = trimmed.codePointCount(0, trimmed.length)
        if (length !in 1..MAX_TEXT_LENGTH) {
            throw CraftRequestException(AppError.InvalidInput(null))
        }
        return trimmed
    }
}
