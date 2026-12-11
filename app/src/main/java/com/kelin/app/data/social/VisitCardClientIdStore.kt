package com.kelin.app.data.social

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** Stable client_id per pending visit-card reply (A8-T02). */
class VisitCardClientIdStore {
    private val byAccount = ConcurrentHashMap<UUID, ConcurrentHashMap<String, UUID>>()

    fun clientId(
        cardId: UUID,
        accountUserId: UUID,
    ): UUID {
        val map = byAccount.getOrPut(accountUserId) { ConcurrentHashMap() }
        return map.getOrPut(cardId.toString()) { UUID.randomUUID() }
    }

    fun forget(
        cardId: UUID,
        accountUserId: UUID,
    ) {
        byAccount[accountUserId]?.remove(cardId.toString())
    }

    fun peek(
        cardId: UUID,
        accountUserId: UUID,
    ): UUID? = byAccount[accountUserId]?.get(cardId.toString())
}
