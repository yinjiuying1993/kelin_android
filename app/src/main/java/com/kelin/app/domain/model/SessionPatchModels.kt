package com.kelin.app.domain.model

import java.util.UUID

data class MutationEvent(
    val id: UUID,
    val type: String,
    val occurredAt: String,
)

data class MutationResource(
    val type: String,
    val id: UUID,
    val version: Int,
)

/**
 * Authoritative server patch. Null nested aggregates mean "unchanged"
 * and must not wipe the current snapshot with fake defaults.
 */
data class SessionPatch(
    val snapshotVersion: Int,
    val spirit: Spirit? = null,
    val preferences: UserPreferences? = null,
    val room: RoomSnapshot? = null,
    val memoriesUpsert: List<MemoryPublic> = emptyList(),
    val memoryTombstones: List<MemoryTombstone> = emptyList(),
    /** Set when mutation resource is memory_clear (A5-T04). Not a wire field. */
    val clearsAllMemories: Boolean = false,
    val postcardsUpsert: List<PostcardSummary> = emptyList(),
    /** Non-null = full replace of active pact (A7-T03). Null = unchanged. */
    val pact: PactPublic? = null,
    val quotas: List<QuotaUsage>? = null,
    val events: List<MutationEvent> = emptyList(),
    val resource: MutationResource? = null,
    val serverTime: String? = null,
)

sealed class SessionStoreError : Exception() {
    data object MissingSnapshot : SessionStoreError()
    data class StalePatch(
        val currentVersion: Int,
        val patchVersion: Int,
    ) : SessionStoreError()
}
