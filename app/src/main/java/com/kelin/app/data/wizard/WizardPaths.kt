package com.kelin.app.data.wizard

import com.kelin.app.data.network.dto.WizardReadingKindDto
import java.net.URLEncoder
import java.util.UUID

/** Paths under `/api/v1`. */
object WizardPaths {
    const val PEACH: String = "/wizard/peach-blossom"
    const val ZIWEI: String = "/wizard/ziwei"
    const val DIVINATION: String = "/wizard/divination"
    const val TAROT: String = "/wizard/tarot"
    const val READINGS: String = "/wizard/readings"

    const val DEFAULT_PAGE_LIMIT: Int = 30

    const val MAX_PAGE_LIMIT: Int = 50

    /** A missing limit is 30. Anything outside 1..50 is pulled back inside that range. */
    fun pageLimit(requested: Int?): Int {
        val value = requested ?: DEFAULT_PAGE_LIMIT
        return value.coerceIn(1, MAX_PAGE_LIMIT)
    }

    fun readings(
        kind: WizardReadingKindDto,
        cursor: String? = null,
        limit: Int? = null,
    ): String {
        val parts = mutableListOf("kind=${kind.wire}")
        if (!cursor.isNullOrEmpty()) parts += "cursor=${URLEncoder.encode(cursor, Charsets.UTF_8.name())}"
        if (limit != null) parts += "limit=${pageLimit(limit)}"
        return "$READINGS?" + parts.joinToString("&")
    }

    fun reading(id: UUID): String = "$READINGS/$id"

    private val WizardReadingKindDto.wire: String
        get() = when (this) {
            WizardReadingKindDto.PEACH_BLOSSOM -> "peach_blossom"
            WizardReadingKindDto.ZIWEI -> "ziwei"
            WizardReadingKindDto.DIVINATION -> "divination"
            WizardReadingKindDto.TAROT -> "tarot"
        }
}
