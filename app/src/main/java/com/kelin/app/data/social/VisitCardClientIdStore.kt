package com.kelin.app.data.social

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** Stable client_id per pending visit-card reply (A8-T02). */
class VisitCardClientIdStore {
    private val byAccount = ConcurrentHashMap<UUID, ConcurrentHashMap<String, UUID>>()

    fun clientId(
        cardId: UUID,
        accountUserId: UUID,
    ): UUID = clientIdForKey(cardId.toString(), accountUserId)

    fun forget(
        cardId: UUID,
        accountUserId: UUID,
    ) {
        forgetKey(cardId.toString(), accountUserId)
    }

    fun peek(
        cardId: UUID,
        accountUserId: UUID,
    ): UUID? = peekKey(cardId.toString(), accountUserId)

    fun clientIdForKey(
        key: String,
        accountUserId: UUID,
    ): UUID {
        val map = byAccount.getOrPut(accountUserId) { ConcurrentHashMap() }
        return map.getOrPut(key) { UUID.randomUUID() }
    }

    fun forgetKey(
        key: String,
        accountUserId: UUID,
    ) {
        byAccount[accountUserId]?.remove(key)
    }

    fun peekKey(
        key: String,
        accountUserId: UUID,
    ): UUID? = byAccount[accountUserId]?.get(key)

    companion object {
        const val KEY_SAVE: String = "visit-card.save"
        const val KEY_CLEAR: String = "visit-card.clear"

        fun uploadKey(kind: String): String = "visit-card.upload.$kind"
        fun replyKey(cardId: UUID): String = "visit-card.reply.${cardId.toString().lowercase()}"
        fun readKey(cardId: UUID): String = "visit-card.read.${cardId.toString().lowercase()}"
        fun postcardReadKey(postcardId: UUID): String = "postcard.read.${postcardId.toString().lowercase()}"
    }
}
