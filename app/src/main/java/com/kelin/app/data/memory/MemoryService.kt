package com.kelin.app.data.memory

import com.kelin.app.domain.model.MemoryFilter
import com.kelin.app.domain.model.MemoryMutation
import com.kelin.app.domain.model.MemoryMutationError
import com.kelin.app.domain.model.MemoryPage
import com.kelin.app.domain.model.MemoryPublic
import com.kelin.app.domain.model.MemoryStatus
import com.kelin.app.domain.model.MemoryTombstone
import com.kelin.app.domain.model.MutationResource
import com.kelin.app.domain.model.SessionPatch
import java.util.UUID

/** List + control mutations (A5-T01 / A5-T03). */
interface MemoryService {
    suspend fun list(
        filter: MemoryFilter,
        cursor: String? = null,
        limit: Int = MemoryListQuery.DEFAULT_LIMIT,
    ): MemoryPage

    suspend fun correct(
        id: UUID,
        expectedVersion: Int,
        summary: String,
        clientId: UUID,
    ): MemoryMutation

    suspend fun seal(
        id: UUID,
        expectedVersion: Int,
        clientId: UUID,
    ): MemoryMutation

    suspend fun delete(
        id: UUID,
        expectedVersion: Int,
        clientId: UUID,
    ): MemoryMutation

    suspend fun clearAll(clientId: UUID): MemoryMutation
}

/**
 * In-memory gateway for JVM tests.
 * List can use seeded pages; mutations are idempotent for the same client_id + body.
 */
class FakeMemoryService(
    private val pages: Map<Key, MemoryPage> = emptyMap(),
    private val listHandler: (suspend (MemoryFilter, String?, Int) -> MemoryPage)? = null,
    initialItems: List<MemoryPublic> = emptyList(),
) : MemoryService {
    data class Key(
        val filter: MemoryFilter,
        val cursor: String?,
    )

    private val items = initialItems.toMutableList()
    private val tombstones = mutableListOf<MemoryTombstone>()
    private val seenClientIds = mutableMapOf<UUID, String>()
    private val results = mutableMapOf<UUID, MemoryMutation>()

    var lastPath: String? = null
        private set

    var lastClientId: UUID? = null
        private set

    var callCount: Int = 0
        private set

    var mutationCount: Int = 0
        private set

    /** Bumped snapshot_version returned on each successful mutation. */
    var nextSnapshotVersion: Int = 2

    val correctSummaries: MutableList<String> = mutableListOf()

    override suspend fun list(
        filter: MemoryFilter,
        cursor: String?,
        limit: Int,
    ): MemoryPage {
        callCount += 1
        val clamped = MemoryListQuery.clampLimit(limit)
        lastPath = MemoryListQuery.buildPath(filter = filter, cursor = cursor, limit = clamped)
        if (listHandler != null) {
            return listHandler.invoke(filter, cursor, clamped)
        }
        if (pages.isNotEmpty()) {
            val key = Key(filter = filter, cursor = cursor?.takeIf { it.isNotBlank() })
            return pages[key]
                ?: error("no fake memory page for filter=$filter cursor=$cursor")
        }
        return MemoryPage(
            items = items.toList(),
            tombstones = tombstones.toList(),
            nextCursor = null,
            hasMore = false,
            snapshotAt = "2026-09-08T00:00:00Z",
        )
    }

    override suspend fun correct(
        id: UUID,
        expectedVersion: Int,
        summary: String,
        clientId: UUID,
    ): MemoryMutation {
        mutationCount += 1
        lastClientId = clientId
        lastPath = MemoryMutationPaths.patchPath(id)
        val bodyKey = "correct:$id:$expectedVersion:$summary"
        replay(clientId, bodyKey)?.let { return it }

        val index = items.indexOfFirst { it.id == id }
        if (index < 0) throw MemoryMutationError.NotFound
        val memory = items[index]
        if (memory.status != MemoryStatus.ACTIVE) throw MemoryMutationError.Conflict
        if (memory.version != expectedVersion) throw MemoryMutationError.Conflict

        val updated = memory.copy(summary = summary, version = memory.version + 1)
        items[index] = updated
        correctSummaries += summary
        val result = mutation(updated, status = "active")
        remember(clientId, bodyKey, result)
        return result
    }

    override suspend fun seal(
        id: UUID,
        expectedVersion: Int,
        clientId: UUID,
    ): MemoryMutation {
        mutationCount += 1
        lastClientId = clientId
        lastPath = MemoryMutationPaths.patchPath(id)
        val bodyKey = "seal:$id:$expectedVersion"
        replay(clientId, bodyKey)?.let { return it }

        val index = items.indexOfFirst { it.id == id }
        if (index < 0) throw MemoryMutationError.NotFound
        val memory = items[index]
        if (memory.status != MemoryStatus.ACTIVE) throw MemoryMutationError.Conflict
        if (memory.version != expectedVersion) throw MemoryMutationError.Conflict

        val sealed = memory.copy(status = MemoryStatus.SEALED, version = memory.version + 1)
        items.removeAt(index)
        val result = mutation(sealed, status = "sealed")
        remember(clientId, bodyKey, result)
        return result
    }

    override suspend fun delete(
        id: UUID,
        expectedVersion: Int,
        clientId: UUID,
    ): MemoryMutation {
        mutationCount += 1
        lastClientId = clientId
        lastPath = MemoryMutationPaths.deletePath(id)
        val bodyKey = "delete:$id:$expectedVersion"
        replay(clientId, bodyKey)?.let { return it }

        items.removeAll { it.id == id }
        val tombstone = MemoryTombstone(id = id, deletedAt = "2026-09-08T01:00:00Z")
        if (tombstones.none { it.id == id }) {
            tombstones += tombstone
        }
        val result = MemoryMutation(
            resourceType = "memory",
            resourceId = id,
            resourceStatus = "deleted",
            patch = SessionPatch(
                snapshotVersion = takeSnapshotVersion(),
                memoryTombstones = listOf(tombstone),
                resource = MutationResource(
                    type = "memory",
                    id = id,
                    version = expectedVersion + 1,
                ),
            ),
        )
        remember(clientId, bodyKey, result)
        return result
    }

    override suspend fun clearAll(clientId: UUID): MemoryMutation {
        mutationCount += 1
        lastClientId = clientId
        lastPath = MemoryMutationPaths.CLEAR_PATH
        val bodyKey = "clear:${com.kelin.app.domain.rules.MemoryMutationRules.CLEAR_CONFIRM}"
        replay(clientId, bodyKey)?.let { return it }

        items.clear()
        tombstones.clear()
        val result = MemoryMutation(
            resourceType = "memory_clear",
            resourceId = clientId,
            resourceStatus = null,
            patch = SessionPatch(
                snapshotVersion = takeSnapshotVersion(),
                memoriesUpsert = emptyList(),
                memoryTombstones = emptyList(),
                clearsAllMemories = true,
                resource = MutationResource(
                    type = "memory_clear",
                    id = clientId,
                    version = 1,
                ),
            ),
        )
        remember(clientId, bodyKey, result)
        return result
    }

    private fun takeSnapshotVersion(): Int {
        val version = nextSnapshotVersion
        nextSnapshotVersion = version + 1
        return version
    }

    private fun replay(
        clientId: UUID,
        bodyKey: String,
    ): MemoryMutation? {
        val existing = seenClientIds[clientId] ?: return null
        if (existing != bodyKey) throw MemoryMutationError.Conflict
        return results[clientId]
    }

    private fun remember(
        clientId: UUID,
        bodyKey: String,
        result: MemoryMutation,
    ) {
        seenClientIds[clientId] = bodyKey
        results[clientId] = result
    }

    private fun mutation(
        memory: MemoryPublic,
        status: String,
    ): MemoryMutation =
        MemoryMutation(
            resourceType = "memory",
            resourceId = memory.id,
            resourceStatus = status,
            patch = SessionPatch(
                snapshotVersion = takeSnapshotVersion(),
                memoriesUpsert = listOf(memory),
                resource = MutationResource(
                    type = "memory",
                    id = memory.id,
                    version = memory.version,
                ),
            ),
        )
}
