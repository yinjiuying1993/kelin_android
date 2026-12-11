package com.kelin.app.domain.rules

/**
 * A7-T04: recall success must not invent local home / bond / memory.
 * Only SessionStore authoritative patch may change presence.
 */
object RecallSettlementBan {
    fun setStatusHomeLocally(): Nothing {
        ClientSettlementBan.setStatusLocally("home")
    }

    fun inventLeftMemory(): Nothing {
        error("client must not invent「你离开过」memory; apply server memories_upsert only")
    }

    fun treatFeedFoodAsRecall(): Nothing {
        error("client must not treat POST /feed food as recall; use POST /recall")
    }

    fun submitSightMemoryRecall(): Nothing {
        error("client must not submit sight_memory recall; method is food only")
    }
}
