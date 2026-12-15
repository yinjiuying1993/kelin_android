package com.kelin.app.domain.rules

import com.kelin.app.domain.model.SpiritStage
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Pure domain rules matching iOS `OwnSpiritRules`.
 */
object OwnSpiritRules {
    const val NICKNAME_LIMIT: Int = 12
    const val MAX_AVATAR_UPLOAD_BYTES: Int = 5_000_000

    fun displayName(original: String, nickname: String): String {
        val trimmed = nickname.trim()
        return trimmed.ifEmpty { original }
    }

    fun limitedNickname(raw: String): String =
        if (raw.length <= NICKNAME_LIMIT) raw else raw.take(NICKNAME_LIMIT)

    fun canSave(
        nickname: String,
        savedNickname: String,
        avatarJpeg: ByteArray?,
        savedAvatarJpeg: ByteArray?,
    ): Boolean {
        val trimmed = nickname.trim()
        if (trimmed.length > NICKNAME_LIMIT) {
            return false
        }
        val avatarChanged = when {
            avatarJpeg == null && savedAvatarJpeg == null -> false
            avatarJpeg == null || savedAvatarJpeg == null -> true
            else -> !avatarJpeg.contentEquals(savedAvatarJpeg)
        }
        return trimmed != savedNickname || avatarChanged
    }

    fun stageTitle(stage: SpiritStage): String = when (stage) {
        SpiritStage.WHELP -> "幼灵"
        SpiritStage.FORMED -> "成形期"
        SpiritStage.AWAKE -> "觉醒"
    }

    fun stageFromWire(raw: String): SpiritStage? = when (raw.trim().lowercase()) {
        "whelp" -> SpiritStage.WHELP
        "formed" -> SpiritStage.FORMED
        "awake" -> SpiritStage.AWAKE
        else -> null
    }

    fun companionDayText(
        createdAt: String,
        nowEpochMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        return try {
            val created = Instant.parse(createdAt).atZone(zoneId).toLocalDate()
            val now = Instant.ofEpochMilli(nowEpochMillis).atZone(zoneId).toLocalDate()
            val days = ChronoUnit.DAYS.between(created, now).coerceAtLeast(0) + 1
            "相伴第 $days 天"
        } catch (_: Exception) {
            "相伴中"
        }
    }

    fun companionDayText(companionDays: Int): String = "相伴第 $companionDays 天"

    fun helpText(count: Int): String =
        if (count == 0) "还没帮过" else "帮过 $count 次"

    fun skillCountText(count: Int): String = "共 $count 项"
}
