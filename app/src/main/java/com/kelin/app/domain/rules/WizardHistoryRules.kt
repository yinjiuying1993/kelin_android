package com.kelin.app.domain.rules

import java.time.Instant
import java.time.ZoneId

data class WizardHistoryLine(
    val primary: String,
    val dateLine: String,
)

/**
 * History rows (A5X-T11).
 * The primary line is the summary already in hand. The date is only the local month and day.
 */
object WizardHistoryRules {
    fun line(primary: String, createdAt: Instant, zone: ZoneId): WizardHistoryLine =
        WizardHistoryLine(primary, monthDay(createdAt, zone))

    fun monthDay(instant: Instant, zone: ZoneId): String {
        val date = instant.atZone(zone).toLocalDate()
        return "${date.monthValue}月${date.dayOfMonth}日"
    }
}
