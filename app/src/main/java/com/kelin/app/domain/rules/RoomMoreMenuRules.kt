package com.kelin.app.domain.rules

import com.kelin.app.domain.model.MemoryPublic
import com.kelin.app.domain.model.MemoryStatus
import com.kelin.app.domain.model.RoomMoreMenuDestination
import com.kelin.app.domain.model.RoomMoreMenuModel
import com.kelin.app.domain.model.RoomMoreMenuRow
import com.kelin.app.domain.model.RoomMoreMenuTint
import com.kelin.app.domain.model.RoomUserIntent
import com.kelin.app.domain.model.Spirit
import com.kelin.app.domain.model.SpiritStage
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

object RoomMoreMenuRules {
    fun make(
        spirit: Spirit,
        latestMemories: List<MemoryPublic>,
        nowEpochMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.of("UTC"),
    ): RoomMoreMenuModel {
        return RoomMoreMenuModel(
            spiritName = spirit.name,
            stageTitle = stageTitle(spirit.stage),
            inviteCode = spirit.inviteCode,
            companionDayText = companionDayText(spirit.createdAt, nowEpochMillis, zoneId),
            rows = listOf(
                memoryRow(latestMemories),
                messagesRow,
                footprintsRow,
                settingsRow,
            ),
        )
    }

    fun destinations(model: RoomMoreMenuModel): List<RoomMoreMenuDestination> =
        model.rows.map { it.destination }

    fun intentFor(destination: RoomMoreMenuDestination): RoomUserIntent = when (destination) {
        RoomMoreMenuDestination.MEMORY -> RoomUserIntent.OpenMemory
        RoomMoreMenuDestination.MESSAGES -> RoomUserIntent.OpenMessages
        RoomMoreMenuDestination.SOCIAL -> RoomUserIntent.OpenSocial
        RoomMoreMenuDestination.SETTINGS -> RoomUserIntent.OpenSettings
    }

    private fun stageTitle(stage: SpiritStage): String = when (stage) {
        SpiritStage.WHELP -> "幼灵"
        SpiritStage.FORMED -> "成形期"
        SpiritStage.AWAKE -> "觉醒"
    }

    private fun companionDayText(
        createdAt: String,
        nowEpochMillis: Long,
        zoneId: ZoneId,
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

    private fun memoryRow(memories: List<MemoryPublic>): RoomMoreMenuRow {
        val summaries = memories
            .asSequence()
            .filter { it.status != MemoryStatus.SEALED && it.status != MemoryStatus.DELETED }
            .map { it.summary.trim() }
            .filter { it.isNotEmpty() }
            .take(3)
            .toList()
        return RoomMoreMenuRow(
            destination = RoomMoreMenuDestination.MEMORY,
            title = "记忆",
            subtitle = if (summaries.isEmpty()) "还没有刻痕" else summaries.joinToString(" · "),
            tint = RoomMoreMenuTint.ACCENT,
            showsIndicator = summaries.isNotEmpty(),
        )
    }

    private val messagesRow = RoomMoreMenuRow(
        destination = RoomMoreMenuDestination.MESSAGES,
        title = "消息",
        subtitle = "和别的精灵说话",
        tint = RoomMoreMenuTint.WARM,
        showsIndicator = false,
    )

    private val footprintsRow = RoomMoreMenuRow(
        destination = RoomMoreMenuDestination.SOCIAL,
        title = "足迹",
        subtitle = "来访与留言",
        tint = RoomMoreMenuTint.COLD,
        showsIndicator = false,
    )

    private val settingsRow = RoomMoreMenuRow(
        destination = RoomMoreMenuDestination.SETTINGS,
        title = "设置",
        subtitle = "播报 · 数据管理",
        tint = RoomMoreMenuTint.SECONDARY,
        showsIndicator = false,
    )
}
