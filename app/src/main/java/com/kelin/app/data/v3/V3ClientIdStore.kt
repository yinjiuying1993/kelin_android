package com.kelin.app.data.v3

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Stable client_id per craft/ask write (A3X-T02).
 * Forgotten after success so the next write gets a new id.
 * Process memory, same as the other client-id stores.
 */
class V3ClientIdStore {
    private val byAccount = ConcurrentHashMap<UUID, ConcurrentHashMap<String, UUID>>()

    fun clientId(key: String, accountUserId: UUID): UUID {
        val map = byAccount.getOrPut(accountUserId) { ConcurrentHashMap() }
        return map.getOrPut(key) { UUID.randomUUID() }
    }

    fun forget(key: String, accountUserId: UUID) {
        byAccount[accountUserId]?.remove(key)
    }

    fun peek(key: String, accountUserId: UUID): UUID? = byAccount[accountUserId]?.get(key)

    companion object {
        const val CRAFT_CREATE: String = "craft:skills:create"
        const val ASK_MATCH: String = "ask:questions:match"

        fun craftPatch(craftId: UUID): String =
            "craft:skills:patch:${craftId.toString().lowercase()}"

        fun craftVisibility(craftId: UUID): String =
            "craft:skills:visibility:${craftId.toString().lowercase()}"

        fun craftDelete(craftId: UUID): String =
            "craft:skills:delete:${craftId.toString().lowercase()}"

        fun askTurn(questionId: UUID): String =
            "ask:questions:turn:${questionId.toString().lowercase()}"

        fun askRating(questionId: UUID): String =
            "ask:questions:rating:${questionId.toString().lowercase()}"
    }
}
