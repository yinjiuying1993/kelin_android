package com.kelin.app.domain.rules

import com.kelin.app.domain.model.FeedKind
import com.kelin.app.domain.model.QuotaChipModel
import com.kelin.app.domain.model.QuotaUsage

/**
 * A7-T01: quotas are display-only from SessionStore.
 * Never bump used locally before/after a request.
 */
object QuotaPresentationRules {
    fun capabilityFor(kind: FeedKind): String? = when (kind) {
        FeedKind.FOOD -> "food"
        FeedKind.KNOWLEDGE -> "knowledge"
        FeedKind.EMOTION -> "emotion"
        FeedKind.PROMISE -> null
    }

    fun entry(
        capability: String,
        quotas: List<QuotaUsage>,
    ): QuotaUsage? = quotas.firstOrNull { it.capability == capability }

    fun text(entry: QuotaUsage): String = "今日 ${entry.used}/${entry.limit}"

    fun isExhausted(entry: QuotaUsage): Boolean = entry.used >= entry.limit

    fun remaining(entry: QuotaUsage): Int = (entry.limit - entry.used).coerceAtLeast(0)

    fun chip(
        kind: FeedKind,
        quotas: List<QuotaUsage>,
    ): QuotaChipModel? {
        val capability = capabilityFor(kind) ?: return null
        val entry = entry(capability, quotas) ?: return null
        return QuotaChipModel(
            capability = entry.capability,
            used = entry.used,
            limit = entry.limit,
            resetAt = entry.resetAt,
            text = text(entry),
            isExhausted = isExhausted(entry),
        )
    }

    fun chip(
        capability: String,
        quotas: List<QuotaUsage>,
    ): QuotaChipModel? {
        val entry = entry(capability, quotas) ?: return null
        return QuotaChipModel(
            capability = entry.capability,
            used = entry.used,
            limit = entry.limit,
            resetAt = entry.resetAt,
            text = text(entry),
            isExhausted = isExhausted(entry),
        )
    }
}
