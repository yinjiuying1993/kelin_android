package com.kelin.app.data.sync

import java.util.UUID

interface PendingOperationStore {
    suspend fun upsert(record: PendingOperation)

    suspend fun fetch(accountUserId: UUID): List<PendingOperation>

    suspend fun delete(id: UUID, accountUserId: UUID)
}

/**
 * Process-memory queue for tests and previews.
 */
class InMemoryPendingOperationStore : PendingOperationStore {
    private val rows = linkedMapOf<Key, PendingOperation>()

    override suspend fun upsert(record: PendingOperation) {
        synchronized(rows) {
            val key = Key(record.id, record.accountUserId)
            rows[key] = record.withOriginalRequest(rows[key])
        }
    }

    override suspend fun fetch(accountUserId: UUID): List<PendingOperation> =
        synchronized(rows) {
            rows.values.filter { it.accountUserId == accountUserId }
                .map { it.copy(payload = it.payload.copyOf()) }
        }

    override suspend fun delete(id: UUID, accountUserId: UUID) {
        synchronized(rows) {
            rows.remove(Key(id, accountUserId))
        }
    }

    private data class Key(val id: UUID, val accountUserId: UUID)
}

internal fun PendingOperation.withOriginalRequest(existing: PendingOperation?): PendingOperation =
    if (existing != null && existing.replaysAutomatically) {
        copy(
            clientId = existing.clientId,
            kind = existing.kind,
            payload = existing.payload.copyOf(),
            createdAt = existing.createdAt,
        )
    } else {
        copy(payload = payload.copyOf())
    }
