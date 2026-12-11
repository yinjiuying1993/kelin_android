package com.kelin.app.data.recall

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** Stable client_id for pending food recall (A7-T04). */
class RecallClientIdStore {
    private val byAccount = ConcurrentHashMap<UUID, ConcurrentHashMap<String, UUID>>()

    fun clientId(
        key: String,
        accountUserId: UUID,
    ): UUID {
        val map = byAccount.getOrPut(accountUserId) { ConcurrentHashMap() }
        return map.getOrPut(key) { UUID.randomUUID() }
    }

    fun forget(
        key: String,
        accountUserId: UUID,
    ) {
        byAccount[accountUserId]?.remove(key)
    }

    fun peek(
        key: String,
        accountUserId: UUID,
    ): UUID? = byAccount[accountUserId]?.get(key)

    companion object {
        const val FOOD_KEY: String = "recall:food"
    }
}
