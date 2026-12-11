package com.kelin.app.domain.rules

import com.kelin.app.domain.model.FeedKind
import com.kelin.app.domain.model.QuotaChipModel
import com.kelin.app.domain.model.QuotaUsage
import com.kelin.app.domain.model.SpiritStatus

/** A7-T01 feed surface copy + enablement (display only). */
object FeedPresentationRules {
    fun title(kind: FeedKind): String = when (kind) {
        FeedKind.FOOD -> "口粮"
        FeedKind.KNOWLEDGE -> "知识"
        FeedKind.EMOTION -> "情绪"
        FeedKind.PROMISE -> "约定"
    }

    fun submitLabel(kind: FeedKind): String = when (kind) {
        FeedKind.FOOD -> "投喂口粮"
        FeedKind.KNOWLEDGE -> "投喂知识"
        FeedKind.EMOTION -> "投喂情绪"
        FeedKind.PROMISE -> "立约定"
    }

    fun quotaChip(
        kind: FeedKind,
        quotas: List<QuotaUsage>,
    ): QuotaChipModel? = QuotaPresentationRules.chip(kind, quotas)

    fun canSubmit(
        kind: FeedKind,
        status: SpiritStatus?,
        quotas: List<QuotaUsage>,
        isOffline: Boolean,
        isMutating: Boolean,
    ): Boolean {
        if (isOffline || isMutating) return false
        if (status == null) return false
        if (!FeedSubmissionRules.allows(kind, status)) return false
        val chip = QuotaPresentationRules.chip(kind, quotas)
        if (chip != null && chip.isExhausted) return false
        return true
    }
}
