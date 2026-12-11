package com.kelin.app.feature.room

import com.kelin.app.domain.model.RoomUserIntent
import com.kelin.app.domain.rules.ClientSettlementBan

/**
 * Collects room UI intents. Must never mutate vitality / presence numbers.
 */
class RoomIntentBus {
    private val _emitted = mutableListOf<RoomUserIntent>()
    val emitted: List<RoomUserIntent>
        get() = _emitted.toList()

    fun emit(intent: RoomUserIntent) {
        // Hard lock: intent path refuses local settlement APIs.
        assertNoSettlementSideChannel(intent)
        _emitted += intent
    }

    fun clear() {
        _emitted.clear()
    }

    private fun assertNoSettlementSideChannel(intent: RoomUserIntent) {
        val name = intent::class.simpleName.orEmpty().lowercase()
        for (field in ClientSettlementBan.forbiddenLocalMutations) {
            require(!name.contains(field)) {
                "room intent must not settle $field: $intent"
            }
        }
    }
}
