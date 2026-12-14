package com.kelin.app.domain.rules

import com.kelin.app.domain.model.SpiritChatMessage
import com.kelin.app.domain.model.SpiritChatThreadSummary
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID

/**
 * Date/time formatting rules mirroring iOS `SpiritChatListTime`.
 */
object SpiritChatTimeRules {
    private val timeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("HH:mm", Locale.CHINA)
    private val monthDayFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("M月d日", Locale.CHINA)
    private val yearMonthDayFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy年M月d日", Locale.CHINA)

    fun parseInstant(raw: String?): Instant? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        return runCatching { Instant.parse(trimmed) }.getOrNull()
            ?: runCatching { OffsetDateTime.parse(trimmed).toInstant() }.getOrNull()
    }

    fun listTimeLabel(
        createdAt: String?,
        now: Instant = Instant.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        val instant = parseInstant(createdAt) ?: return ""
        return listTimeLabel(instant = instant, now = now, zoneId = zoneId)
    }

    fun listTimeLabel(
        instant: Instant,
        now: Instant = Instant.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        val target = instant.atZone(zoneId)
        val current = now.atZone(zoneId)
        val targetDate = target.toLocalDate()
        val currentDate = current.toLocalDate()
        return when {
            targetDate == currentDate -> target.format(timeFormatter)
            targetDate == currentDate.minusDays(1) -> "昨天"
            targetDate.year == currentDate.year -> target.format(monthDayFormatter)
            else -> target.format(yearMonthDayFormatter)
        }
    }

    fun dayLabel(
        instant: Instant,
        now: Instant = Instant.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        val target = instant.atZone(zoneId)
        val current = now.atZone(zoneId)
        val targetDate = target.toLocalDate()
        val currentDate = current.toLocalDate()
        return when {
            targetDate == currentDate -> "今天"
            targetDate == currentDate.minusDays(1) -> "昨天"
            targetDate.year == currentDate.year -> target.format(monthDayFormatter)
            else -> target.format(yearMonthDayFormatter)
        }
    }
}

/**
 * Transcript items with day and minute dividers mirroring iOS `SpiritChatTranscriptItem`.
 */
sealed interface SpiritChatTranscriptItem {
    val key: String

    data class Day(val label: String) : SpiritChatTranscriptItem {
        override val key: String = "day-$label"
    }

    data class Time(val label: String, val anchorKey: String) : SpiritChatTranscriptItem {
        override val key: String = "time-$anchorKey"
    }

    data class Message(val message: SpiritChatMessage) : SpiritChatTranscriptItem {
        override val key: String = messageKey(message)
    }

    companion object {
        fun messageKey(message: SpiritChatMessage): String =
            message.id?.toString()
                ?: message.pendingClientId?.toString()
                ?: "${message.seq}_${message.text}"
    }
}

/**
 * Transcript ordering and day/minute grouping mirroring iOS `SpiritChatTranscript`.
 */
object SpiritChatTranscriptRules {
    fun items(
        messages: List<SpiritChatMessage>,
        now: Instant = Instant.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<SpiritChatTranscriptItem> {
        if (messages.isEmpty()) return emptyList()

        val confirmed = messages
            .filterNot { it.isPending }
            .sortedBy { it.seq ?: Int.MAX_VALUE }
        val pending = messages.filter { it.isPending }
        val ordered = confirmed + pending

        val rows = mutableListOf<SpiritChatTranscriptItem>()
        var lastDay: LocalDate? = null
        var lastMinute: Instant? = null

        for (message in ordered) {
            val serverInstant = if (message.isPending) {
                null
            } else {
                SpiritChatTimeRules.parseInstant(message.createdAt)
            }
            val stamp = serverInstant ?: now
            val day = stamp.atZone(zoneId).toLocalDate()
            if (lastDay != day) {
                rows += SpiritChatTranscriptItem.Day(
                    SpiritChatTimeRules.dayLabel(instant = stamp, now = now, zoneId = zoneId),
                )
                lastDay = day
                lastMinute = null
            }
            if (serverInstant != null) {
                val minuteBucket = serverInstant.truncatedTo(ChronoUnit.MINUTES)
                if (lastMinute == null || minuteBucket != lastMinute) {
                    rows += SpiritChatTranscriptItem.Time(
                        label = SpiritChatTimeRules.listTimeLabel(
                            instant = serverInstant,
                            now = now,
                            zoneId = zoneId,
                        ),
                        anchorKey = SpiritChatTranscriptItem.messageKey(message),
                    )
                    lastMinute = minuteBucket
                }
            }
            rows += SpiritChatTranscriptItem.Message(message)
        }
        return rows
    }
}

/**
 * Unread badge and total calculation rules mirroring iOS `SpiritChatListView`.
 */
object SpiritChatUnreadRules {
    const val BADGE_CAP: Int = 99

    fun hasUnread(unread: Int): Boolean = unread > 0

    fun badgeText(unread: Int): String? = when {
        unread <= 0 -> null
        unread > BADGE_CAP -> "99+"
        else -> unread.toString()
    }

    fun totalUnread(items: List<SpiritChatThreadSummary>): Int =
        items.sumOf { it.unread.coerceAtLeast(0) }
}

/**
 * Confirmation gate for thread deletion mirroring iOS `SpiritChatClearRules`.
 */
object SpiritChatClearRules {
    fun canClear(threadId: UUID?, confirmed: Boolean): Boolean =
        threadId != null && confirmed
}
