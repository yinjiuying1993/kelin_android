package com.kelin.app.domain.rules

import com.kelin.app.domain.model.ChatSessionOverlay

/**
 * A7-T05: no invented spirit replies; overlay must not become memory rows.
 */
object ChatSettlementBan {
    fun inventSpiritReply(content: String): Nothing {
        error("client must not invent spirit reply locally (content=$content); wait for chat_turn")
    }

    fun writeOverlayToMemoryList(overlay: ChatSessionOverlay): Nothing {
        error(
            "client must not write session overlay into memory list" +
                " (address=${overlay.address}); overlay is request-scoped only",
        )
    }

    fun bumpChatQuotaLocally(): Nothing {
        error("client must not bump chat quota locally; apply server quotas only")
    }
}
