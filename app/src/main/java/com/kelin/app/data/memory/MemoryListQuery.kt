package com.kelin.app.data.memory

import com.kelin.app.data.network.mapper.MemoryFeedSettingsMapper
import com.kelin.app.domain.model.MemoryFilter
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * GET /api/v1/memories query builder (A5-T01).
 * filter is V1 four types + all only — never speech/sight.
 */
object MemoryListQuery {
    const val PATH: String = "/memories"
    const val DEFAULT_LIMIT: Int = 30
    const val MIN_LIMIT: Int = 1
    const val MAX_LIMIT: Int = 50

    val allowedFilters: Set<MemoryFilter> = MemoryFilter.entries.toSet()

    val forbiddenLegacyFilters: Set<String> = setOf("speech", "sight")

    fun clampLimit(limit: Int): Int = limit.coerceIn(MIN_LIMIT, MAX_LIMIT)

    fun queryValue(filter: MemoryFilter): String = MemoryFeedSettingsMapper.queryValue(filter)

    fun buildPath(
        filter: MemoryFilter,
        cursor: String? = null,
        limit: Int = DEFAULT_LIMIT,
    ): String {
        require(filter in allowedFilters) { "unsupported memory filter: $filter" }
        val clamped = clampLimit(limit)
        val parts = mutableListOf(
            "filter=${encode(queryValue(filter))}",
            "limit=$clamped",
        )
        if (!cursor.isNullOrBlank()) {
            parts += "cursor=${encode(cursor)}"
        }
        return "$PATH?${parts.joinToString("&")}"
    }

    fun assertNoLegacyFilterTokens(rawFilter: String) {
        val lower = rawFilter.lowercase()
        require(lower !in forbiddenLegacyFilters) {
            "memory filter must not use legacy token: $rawFilter"
        }
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name())
}
