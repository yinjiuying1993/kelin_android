package com.kelin.app.data.local

import com.kelin.app.domain.model.BootstrapSnapshot
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class CachedBootstrapRecord(
    val accountUserId: UUID,
    val snapshot: BootstrapSnapshot,
)

interface BootstrapLocalStore {
    suspend fun upsert(accountUserId: UUID, snapshot: BootstrapSnapshot)

    suspend fun fetch(accountUserId: UUID): BootstrapSnapshot?

    suspend fun clear(accountUserId: UUID)

    suspend fun clearAll()
}

/** Process-memory cache. Room persistence can replace this later without changing callers. */
class InMemoryBootstrapLocalStore : BootstrapLocalStore {
    private val byAccount = ConcurrentHashMap<UUID, CachedBootstrapRecord>()

    override suspend fun upsert(accountUserId: UUID, snapshot: BootstrapSnapshot) {
        byAccount[accountUserId] = CachedBootstrapRecord(accountUserId, snapshot)
    }

    override suspend fun fetch(accountUserId: UUID): BootstrapSnapshot? =
        byAccount[accountUserId]?.snapshot

    override suspend fun clear(accountUserId: UUID) {
        byAccount.remove(accountUserId)
    }

    override suspend fun clearAll() {
        byAccount.clear()
    }
}
