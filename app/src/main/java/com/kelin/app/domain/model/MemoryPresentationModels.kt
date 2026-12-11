package com.kelin.app.domain.model

import java.util.UUID

enum class MemoryTypeTint {
    ACCENT,
    COLD,
    WARM,
    SUCCESS,
    SECONDARY,
}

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
