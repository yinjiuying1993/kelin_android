package com.kelin.app.data.social

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** Stable client_id per pending invite code (A8-T01). */
class FriendClientIdStore {
    private val byAccount = ConcurrentHashMap<UUID, ConcurrentHashMap<String, UUID>>()

    fun clientId(
        inviteCode: String,
        accountUserId: UUID,
    ): UUID {
        val map = byAccount.getOrPut(accountUserId) { ConcurrentHashMap() }
        return map.getOrPut(key(inviteCode)) { UUID.randomUUID() }
    }

    fun forget(
        inviteCode: String,
        accountUserId: UUID,
    ) {
        byAccount[accountUserId]?.remove(key(inviteCode))
    }

    fun peek(
        inviteCode: String,
        accountUserId: UUID,
    ): UUID? = byAccount[accountUserId]?.get(key(inviteCode))

    private fun key(inviteCode: String): String = "friend:add:$inviteCode"
}
