package com.kelin.app.data.feed

import com.kelin.app.domain.model.FeedKind
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Stable client_id per pending feed create (A7-T01).
 * Forgotten after successful apply so the next feed gets a new id.
 */
class FeedClientIdStore {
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
        fun keyFor(kind: FeedKind): String = when (kind) {
            FeedKind.FOOD -> "feed:food"
            FeedKind.KNOWLEDGE -> "feed:knowledge"
            FeedKind.EMOTION -> "feed:emotion"
            FeedKind.PROMISE -> "feed:promise:create"
        }

        fun promisePatchKey(feedId: UUID): String =
            "feed:promise:patch:${feedId.toString().lowercase()}"

        fun promiseCompleteKey(feedId: UUID): String =
            "feed:promise:complete:${feedId.toString().lowercase()}"

        fun promiseCancelKey(feedId: UUID): String =
            "feed:promise:cancel:${feedId.toString().lowercase()}"
    }
}
