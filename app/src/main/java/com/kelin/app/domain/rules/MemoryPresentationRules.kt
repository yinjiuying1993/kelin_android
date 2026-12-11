package com.kelin.app.domain.rules

import com.kelin.app.domain.model.MemoryDetailModel
import com.kelin.app.domain.model.MemoryPublic
import com.kelin.app.domain.model.MemoryStatus
import com.kelin.app.domain.model.MemoryType
import com.kelin.app.domain.model.MemoryTypeTint
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Pure presentation helpers for memory list/detail (A5-T02). */
object MemoryPresentationRules {
    private val timeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy年M月d日 HH:mm")
            .withLocale(Locale.CHINA)

    fun detail(
        memory: MemoryPublic,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): MemoryDetailModel {
        val style = typeStyle(memory.type)
        return MemoryDetailModel(
            id = memory.id,
            memory = memory,
            typeTitle = style.typeTitle,
            impactTitle = style.impactTitle,
            statusTitle = statusTitle(memory.status),
            timeText = formattedTime(memory.createdAt, zoneId),
            tint = style.tint,
        )
    }

    fun statusTitle(status: MemoryStatus): String =
        when (status) {
            MemoryStatus.SEALED -> "已封存"
            MemoryStatus.DELETED -> "已删除"
            MemoryStatus.ACTIVE -> "还在用"
        }

    fun typeTitle(type: MemoryType): String = typeStyle(type).typeTitle

    fun impactTitle(type: MemoryType): String = typeStyle(type).impactTitle

    fun formattedTime(
        createdAt: String,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        val instant = runCatching { Instant.parse(createdAt) }.getOrNull()
            ?: return createdAt
        return timeFormatter.format(instant.atZone(zoneId))
    }

    private data class TypeStyle(
        val typeTitle: String,
        val impactTitle: String,
        val tint: MemoryTypeTint,
    )

    private fun typeStyle(type: MemoryType): TypeStyle =
        when (type) {
            MemoryType.PREFERENCE -> TypeStyle("偏好", "称呼", MemoryTypeTint.COLD)
            MemoryType.KNOWLEDGE -> TypeStyle("知识", "知识", MemoryTypeTint.SUCCESS)
            MemoryType.EMOTION -> TypeStyle("情绪", "情绪", MemoryTypeTint.ACCENT)
            MemoryType.RELATIONSHIP -> TypeStyle("关系", "关系", MemoryTypeTint.WARM)
        }
}
