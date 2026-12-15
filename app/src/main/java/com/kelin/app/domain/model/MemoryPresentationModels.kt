package com.kelin.app.domain.model

import java.util.UUID

enum class MemoryTypeTint {
    ACCENT,
    COLD,
    WARM,
    SUCCESS,
    SECONDARY,
}

enum class MemoryDaySection(val title: String) {
    TODAY("今天"),
    YESTERDAY("昨天"),
    THIS_WEEK("本周"),
    EARLIER("更早"),
}

enum class MemorySymbol {
    DIAMOND,
    SPARKLES,
    PEOPLE,
    CIRCLE,
}

data class MemoryTimelineItem(
    val memory: MemoryPublic,
    val typeTitle: String,
    val impactTitle: String,
    val symbol: MemorySymbol,
    val tint: MemoryTypeTint,
) {
    val id: UUID
        get() = memory.id
}

data class MemoryDayGroup(
    val section: MemoryDaySection,
    val items: List<MemoryTimelineItem>,
)

/** Display-ready detail for the memory sheet (A5-T02). */
data class MemoryDetailModel(
    val id: UUID,
    val memory: MemoryPublic,
    val typeTitle: String,
    val impactTitle: String,
    val statusTitle: String,
    val timeText: String,
    val tint: MemoryTypeTint,
) {
    val quotedSummary: String
        get() = "“${memory.summary}”"
}
