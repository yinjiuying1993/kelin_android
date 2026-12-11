package com.kelin.app.data.memory

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Stable client_id per mutation key (A5-T03).
 * First call creates UUID; retries / process restart (when persisted later) reuse it.
 */
class MemoryClientIdStore {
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
        fun correctKey(id: UUID): String = "correct:${id.toString().lowercase()}"

        fun sealKey(id: UUID): String = "seal:${id.toString().lowercase()}"

        fun deleteKey(id: UUID): String = "delete:${id.toString().lowercase()}"

        const val CLEAR_KEY: String = "clear:all"
    }
}
