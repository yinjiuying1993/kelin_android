package com.kelin.app.domain.rules

import java.util.UUID

/**
 * Public profile presentation (A3X-T15).
 * Chat opens only for someone else's non-official spirit, and only from a real UUID.
 */
object AskPresentationRules {
    fun showsSpiritChatButton(
        hasSpirit: Boolean,
        viewerSpiritId: UUID?,
        profileSpiritId: UUID?,
        isOfficial: Boolean,
    ): Boolean {
        if (!hasSpirit || isOfficial || profileSpiritId == null || viewerSpiritId == null) return false
        return viewerSpiritId != profileSpiritId
    }

    fun parseSpiritId(raw: String?): UUID? =
        raw?.let { runCatching { UUID.fromString(it) }.getOrNull() }
}
