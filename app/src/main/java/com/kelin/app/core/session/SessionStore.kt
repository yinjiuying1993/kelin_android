package com.kelin.app.core.session

import com.kelin.app.domain.model.BootstrapSnapshot
import com.kelin.app.domain.model.MemoryPublic
import com.kelin.app.domain.model.MemoryStatus
import com.kelin.app.domain.model.MemoryTombstone
import com.kelin.app.domain.model.PostcardSummary
import com.kelin.app.domain.model.QuotaUsage
import com.kelin.app.domain.model.SessionPatch
import com.kelin.app.domain.model.SessionStoreError
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * In-memory authoritative snapshot. Feature layers must only read this store;
 * write responses merge via [apply] and never invent bond/hunger/stage values.
 */
class SessionStore {
    private val currentSnapshot = MutableStateFlow<BootstrapSnapshot?>(null)
    val snapshots = currentSnapshot.asStateFlow()
    val snapshot: BootstrapSnapshot? get() = currentSnapshot.value

    var needsBootstrapRefresh: Boolean = false
        private set

    val snapshotVersion: Int
        get() = snapshot?.snapshotVersion ?: 0

    fun replace(with: BootstrapSnapshot) {
        needsBootstrapRefresh = false
        currentSnapshot.value = with
    }

    fun clear() {
        needsBootstrapRefresh = false
        currentSnapshot.value = null
    }

    fun apply(patch: SessionPatch) {
        val current = snapshot ?: throw SessionStoreError.MissingSnapshot
        if (patch.snapshotVersion < current.snapshotVersion) {
            needsBootstrapRefresh = true
            throw SessionStoreError.StalePatch(
                currentVersion = current.snapshotVersion,
                patchVersion = patch.snapshotVersion,
            )
        }
        needsBootstrapRefresh = false
        currentSnapshot.value = merge(current, patch)
    }

    private fun merge(current: BootstrapSnapshot, patch: SessionPatch): BootstrapSnapshot {
        val nextSpirit = patch.spirit ?: current.spirit
        val nextPreferences = patch.preferences ?: current.preferences
        val nextRoom = patch.room ?: current.room
        val nextMemories = if (patch.clearsAllMemories) {
            emptyList()
        } else {
            mergeMemories(
                current = current.latestMemories,
                upsert = patch.memoriesUpsert,
                tombstones = patch.memoryTombstones,
            )
        }
        return current.copy(
            snapshotVersion = patch.snapshotVersion,
            spirit = nextSpirit,
            preferences = nextPreferences,
            room = nextRoom,
            latestMemories = nextMemories,
            unreadPostcards = mergePostcards(
                current = current.unreadPostcards,
                upsert = patch.postcardsUpsert,
            ),
            quotas = patch.quotas ?: current.quotas,
            serverTime = patch.serverTime ?: current.serverTime,
            activePact = patch.pact ?: current.activePact,
        )
    }

    private fun mergeMemories(
        current: List<MemoryPublic>,
        upsert: List<MemoryPublic>,
        tombstones: List<MemoryTombstone>,
    ): List<MemoryPublic> {
        if (upsert.isEmpty() && tombstones.isEmpty()) {
            return current
        }
        val byId = current.associateBy { it.id }.toMutableMap()
        for (memory in upsert) {
            if (memory.status == MemoryStatus.DELETED || memory.status == MemoryStatus.SEALED) {
                byId.remove(memory.id)
            } else {
                byId[memory.id] = memory
            }
        }
        for (tombstone in tombstones) {
            byId.remove(tombstone.id)
        }
        return byId.values.sortedWith(
            compareByDescending<MemoryPublic> { it.createdAt }
                .thenBy { it.id.toString() },
        )
    }

    private fun mergePostcards(
        current: List<PostcardSummary>,
        upsert: List<PostcardSummary>,
    ): List<PostcardSummary> {
        if (upsert.isEmpty()) return current
        val byId = current.associateBy { it.id }.toMutableMap()
        for (card in upsert) {
            byId[card.id] = card
        }
        return byId.values.sortedByDescending { it.createdAt }
    }
}
