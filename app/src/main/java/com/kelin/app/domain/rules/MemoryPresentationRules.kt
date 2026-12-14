package com.kelin.app.domain.rules

import com.kelin.app.domain.model.MemoryDayGroup
import com.kelin.app.domain.model.MemoryDaySection
import com.kelin.app.domain.model.MemoryDetailModel
import com.kelin.app.domain.model.MemoryFilter
import com.kelin.app.domain.model.MemoryPublic
import com.kelin.app.domain.model.MemoryStatus
import com.kelin.app.domain.model.MemorySymbol
import com.kelin.app.domain.model.MemoryTimelineItem
import com.kelin.app.domain.model.MemoryType
import com.kelin.app.domain.model.MemoryTypeTint
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** Pure presentation helpers for memory list/detail (A5-T02). */
object MemoryPresentationRules {
    private val timeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy年M月d日 HH:mm")
            .withLocale(Locale.CHINA)

    /** Capsule filters shown in the Memory screen, matching iOS `MemoryFilter.allCases`. */
    val uiFilters: List<MemoryFilter> = listOf(
        MemoryFilter.ALL,
        MemoryFilter.PREFERENCE,
        MemoryFilter.KNOWLEDGE,
        MemoryFilter.RELATIONSHIP,
    )

    /** Memory types surfaced in the timeline UI, matching iOS `MemoryPresentationRules.listTypes`. */
    val listableTypes: Set<MemoryType> = setOf(
        MemoryType.PREFERENCE,
        MemoryType.KNOWLEDGE,
        MemoryType.RELATIONSHIP,
    )

    fun filterTitle(filter: MemoryFilter): String =
        when (filter) {
            MemoryFilter.ALL -> "全部"
            MemoryFilter.PREFERENCE -> "偏好"
            MemoryFilter.KNOWLEDGE -> "知识"
            MemoryFilter.EMOTION -> "情绪"
            MemoryFilter.RELATIONSHIP -> "关系"
        }

    fun isListable(memory: MemoryPublic): Boolean =
        memory.status != MemoryStatus.SEALED && memory.status != MemoryStatus.DELETED

    fun matches(memory: MemoryPublic, filter: MemoryFilter): Boolean {
        if (!isListable(memory)) return false
        if (filter == MemoryFilter.EMOTION) return memory.type == MemoryType.EMOTION
        if (memory.type !in listableTypes) return false
        return when (filter) {
            MemoryFilter.ALL -> true
            MemoryFilter.PREFERENCE,
            MemoryFilter.KNOWLEDGE,
            MemoryFilter.RELATIONSHIP,
            -> memory.type.name == filter.name
            MemoryFilter.EMOTION -> false
        }
    }

    fun visibleItems(
        memories: List<MemoryPublic>,
        filter: MemoryFilter,
    ): List<MemoryPublic> =
        memories
            .filter { matches(it, filter) }
            .sortedWith(
                compareByDescending<MemoryPublic> { parseInstantOrNull(it.createdAt) ?: Instant.EPOCH }
                    .thenByDescending { it.createdAt }
                    .thenByDescending { it.id.toString() },
            )

    fun timelineItem(memory: MemoryPublic): MemoryTimelineItem {
        val style = typeStyle(memory.type)
        return MemoryTimelineItem(
            memory = memory,
            typeTitle = style.typeTitle,
            impactTitle = style.impactTitle,
            symbol = style.symbol,
            tint = style.tint,
        )
    }

    fun daySection(
        createdAt: String,
        now: Instant,
        zoneId: ZoneId = ZoneId.systemDefault(),
        firstDayOfWeek: DayOfWeek = DayOfWeek.SUNDAY,
    ): MemoryDaySection {
        val instant = parseInstantOrNull(createdAt) ?: return MemoryDaySection.EARLIER
        val itemDate = instant.atZone(zoneId).toLocalDate()
        val nowDate = now.atZone(zoneId).toLocalDate()
        if (itemDate == nowDate) {
            return MemoryDaySection.TODAY
        }
        if (itemDate == nowDate.minusDays(1)) {
            return MemoryDaySection.YESTERDAY
        }
        val weekStart = nowDate.with(TemporalAdjusters.previousOrSame(firstDayOfWeek))
        if (!itemDate.isBefore(weekStart)) {
            return MemoryDaySection.THIS_WEEK
        }
        return MemoryDaySection.EARLIER
    }

    fun groups(
        memories: List<MemoryPublic>,
        filter: MemoryFilter = MemoryFilter.ALL,
        now: Instant = Instant.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        firstDayOfWeek: DayOfWeek = DayOfWeek.SUNDAY,
    ): List<MemoryDayGroup> {
        val items = visibleItems(memories, filter).map(::timelineItem)
        val buckets = linkedMapOf<MemoryDaySection, MutableList<MemoryTimelineItem>>()
        for (item in items) {
            val section = daySection(
                createdAt = item.memory.createdAt,
                now = now,
                zoneId = zoneId,
                firstDayOfWeek = firstDayOfWeek,
            )
            buckets.getOrPut(section) { mutableListOf() }.add(item)
        }
        return MemoryDaySection.entries.mapNotNull { section ->
            val sectionItems = buckets[section]
            if (sectionItems.isNullOrEmpty()) null else MemoryDayGroup(section, sectionItems)
        }
    }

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
        val instant = parseInstantOrNull(createdAt)
            ?: return createdAt
        return timeFormatter.format(instant.atZone(zoneId))
    }

    private fun parseInstantOrNull(raw: String): Instant? =
        runCatching { Instant.parse(raw) }.getOrNull()

    private data class TypeStyle(
        val typeTitle: String,
        val impactTitle: String,
        val symbol: MemorySymbol,
        val tint: MemoryTypeTint,
    )

    private fun typeStyle(type: MemoryType): TypeStyle =
        when (type) {
            MemoryType.PREFERENCE -> TypeStyle("偏好", "称呼", MemorySymbol.DIAMOND, MemoryTypeTint.COLD)
            MemoryType.KNOWLEDGE -> TypeStyle("知识", "知识", MemorySymbol.SPARKLES, MemoryTypeTint.SUCCESS)
            MemoryType.EMOTION -> TypeStyle("情绪", "情绪", MemorySymbol.CIRCLE, MemoryTypeTint.ACCENT)
            MemoryType.RELATIONSHIP -> TypeStyle("关系", "关系", MemorySymbol.PEOPLE, MemoryTypeTint.WARM)
        }
}
