package com.kelin.app.domain.rules

/**
 * Memory control-action validation (A5-T03).
 * Correct summary is 1–500 trimmed chars; clear requires online + confirm token.
 */
object MemoryMutationRules {
    val summaryClosedRange: IntRange = 1..500
    const val CLEAR_CONFIRM: String = "CLEAR_ALL_MEMORIES"

    fun clearAllConfirmMessage(): String =
        "偏好、知识、情绪和关系都会消失。阶段外形还在。"

    fun validateSummary(raw: String): String {
        val summary = raw.trim()
        require(summary.length in summaryClosedRange) {
            "memory summary must be 1–500 characters"
        }
        return summary
    }

    fun isSubmittableSummary(raw: String): Boolean =
        runCatching { validateSummary(raw) }.isSuccess

    fun trimmedCount(raw: String): Int = raw.trim().length

    fun canClearAll(isOffline: Boolean): Boolean = !isOffline
}
