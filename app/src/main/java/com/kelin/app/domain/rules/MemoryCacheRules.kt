package com.kelin.app.domain.rules

import com.kelin.app.domain.model.MemoryMutation
import com.kelin.app.domain.model.MemoryPublic
import com.kelin.app.domain.model.MemoryStatus
import com.kelin.app.domain.model.MemoryTombstone
import java.util.UUID

/** Merge list rows from authoritative server patch only (A5-T04). */
object MemoryCacheRules {
    fun merge(
        existing: List<MemoryPublic>,
        incoming: List<MemoryPublic>,
        tombstones: List<MemoryTombstone>,
        previouslyHidden: Set<UUID> = emptySet(),
    ): List<MemoryPublic> {
        val byId = existing.associateBy { it.id }.toMutableMap()
        val hidden = previouslyHidden + tombstones.map { it.id }
        for (memory in incoming) {
            if (memory.id in hidden) {
                byId.remove(memory.id)
                continue
            }
            if (memory.status == MemoryStatus.SEALED || memory.status == MemoryStatus.DELETED) {
                byId.remove(memory.id)
                continue
            }
            val current = byId[memory.id]
            if (current != null && current.version > memory.version) {
                continue
            }
            byId[memory.id] = memory
        }
        for (id in hidden) {
            byId.remove(id)
        }
        return byId.values
            .filter { it.status == MemoryStatus.ACTIVE }
            .sortedWith(
                compareByDescending<MemoryPublic> { it.createdAt }
                    .thenByDescending { it.id.toString() },
            )
    }

    fun applyMutation(
        existing: List<MemoryPublic>,
        mutation: MemoryMutation,
    ): List<MemoryPublic> {
        if (mutation.patch.clearsAllMemories || mutation.resourceType == "memory_clear") {
            return emptyList()
        }
        return merge(
            existing = existing,
            incoming = mutation.patch.memoriesUpsert,
            tombstones = mutation.patch.memoryTombstones,
        )
    }
}
