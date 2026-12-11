package com.kelin.app.domain.rules

import com.kelin.app.core.error.AppError
import com.kelin.app.domain.model.CraftRequestException

/**
 * One self-test sentence is 1 to 500 characters after trim (A3X-T07).
 * The turn request carries only the ticket and this text.
 */
object CraftSelfTestRules {
    const val MAX_TEXT_LENGTH: Int = 500

    const val NEED_SKILL: String = "请先把本事生成为技能，再来自测。"
    const val TICKET_EXPIRED: String = "自测凭证已过期，请清空重测或返回后重新开始。"
    const val TICKET_MISSING: String = "自测凭证无效，请清空重测或返回后重新开始。"

    fun normalizedTurnText(raw: String): String {
        val trimmed = raw.trim()
        val length = trimmed.codePointCount(0, trimmed.length)
        if (length !in 1..MAX_TEXT_LENGTH) {
            throw CraftRequestException(AppError.InvalidInput(null))
        }
        return trimmed
    }
}
