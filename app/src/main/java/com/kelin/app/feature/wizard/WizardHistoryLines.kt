package com.kelin.app.feature.wizard

import com.kelin.app.core.error.AppError
import com.kelin.app.domain.model.WizardReadingListItem
import com.kelin.app.domain.rules.WizardFormRules
import com.kelin.app.domain.rules.WizardHistoryLine
import com.kelin.app.domain.rules.WizardHistoryRules
import java.time.DateTimeException
import java.time.Instant
import java.time.ZoneId

/**
 * History rows for one loaded page (A5X-T24).
 * The primary line is the server summary. The date is only the local month and day.
 */
object WizardHistoryLines {
    fun rows(items: List<WizardReadingListItem>, zone: ZoneId): List<WizardHistoryLine> =
        items.map { item -> row(item, zone) }

    fun placeholder(items: List<WizardReadingListItem>, loadError: AppError?): String? {
        if (loadError != null || items.isNotEmpty()) return null
        return WizardFormRules.EMPTY_HISTORY
    }

    private fun row(item: WizardReadingListItem, zone: ZoneId): WizardHistoryLine {
        val instant = parsed(item.createdAt) ?: return WizardHistoryLine(item.summary, "")
        return WizardHistoryRules.line(item.summary, instant, zone)
    }

    private fun parsed(createdAt: String): Instant? = try {
        Instant.parse(createdAt)
    } catch (_: DateTimeException) {
        null
    }
}
