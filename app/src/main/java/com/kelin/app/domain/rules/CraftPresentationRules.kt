package com.kelin.app.domain.rules

import com.kelin.app.domain.model.CraftTreasury
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID

/**
 * Doll redeem gap from the account total (A3X-T04).
 * The line is 1000, matching the server redeem constant.
 * A skill's points_to_next is a rank step and is not used here.
 */
object CraftPresentationRules {
    const val REDEEM_THRESHOLD: Int = 1000

    private val timeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("HH:mm", Locale.CHINA)

    private val dateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy/M/d", Locale.CHINA)

    fun redeemGap(totalPoints: Int): Int = maxOf(0, REDEEM_THRESHOLD - totalPoints)

    fun parseCraftId(raw: String): UUID? = runCatching { UUID.fromString(raw) }.getOrNull()

    fun treasury(totalPoints: Int): CraftTreasury = CraftTreasury(
        points = totalPoints,
        redeemThreshold = REDEEM_THRESHOLD,
        redeemGap = redeemGap(totalPoints),
    )

    /**
     * Formats an ISO-8601 `updated_at` timestamp matching iOS `CraftPresentationRules.lastTaughtLabel`.
     * Non-ISO strings (such as fixtures or already-formatted labels) are returned unchanged.
     */
    fun lastTaughtLabel(
        updatedAt: String,
        now: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): String {
        val instant = runCatching { Instant.parse(updatedAt) }.getOrNull() ?: return updatedAt
        val seconds = Duration.between(instant, now).seconds
        if (seconds < 60) return "刚刚"
        if (seconds < 3600) {
            val minutes = maxOf(1L, seconds / 60)
            return "$minutes 分钟前"
        }
        val targetZoned = instant.atZone(zone)
        val nowZoned = now.atZone(zone)
        val targetDate: LocalDate = targetZoned.toLocalDate()
        val nowDate: LocalDate = nowZoned.toLocalDate()
        if (targetDate == nowDate) {
            return targetZoned.format(timeFormatter)
        }
        if (targetDate == nowDate.minusDays(1)) {
            return "昨天 ${targetZoned.format(timeFormatter)}"
        }
        val dayDelta = ChronoUnit.DAYS.between(targetDate, nowDate)
        if (dayDelta in 2..6) {
            return "$dayDelta 天前"
        }
        return targetZoned.format(dateFormatter)
    }
}
