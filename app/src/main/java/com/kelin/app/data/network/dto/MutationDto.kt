package com.kelin.app.data.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * Mutation write envelope.
 * Source: `4_server/app/schemas/spirit.py` MutationResult / MutationPatch.
 * Public shape: resource + patch + events + quotas. No notification_actions.
 */
@Serializable
data class MutationResultDto(
    val resource: MutationResourceDto,
    val patch: SessionPatchDto,
    val quotas: List<QuotaUsageDto> = emptyList(),
    val events: List<MutationEventDto> = emptyList(),
)

@Serializable
data class MutationResourceDto(
    val type: String,
    val id: String,
    val version: Int,
    val status: String? = null,
    val kind: String? = null,
    val method: String? = null,
    @SerialName("promise_status") val promiseStatus: String? = null,
)

@Serializable
data class MutationEventDto(
    val id: String,
    val type: String,
    @SerialName("occurred_at") val occurredAt: String,
)

@Serializable
data class SessionPatchDto(
    @SerialName("snapshot_version") val snapshotVersion: Int,
    val spirit: SpiritPublicDto? = null,
    val preferences: UserPreferencesPublicDto? = null,
    val room: RoomPublicDto? = null,
    /** Present in fixtures as null; non-null body is not accepted in A2. */
    val report: JsonElement? = null,
    val social: JsonElement? = null,
    @SerialName("memories_upsert") val memoriesUpsert: List<MemoryPublicDto> = emptyList(),
    @SerialName("memory_tombstones") val memoryTombstones: List<MemoryTombstoneDto> = emptyList(),
    @SerialName("postcards_upsert") val postcardsUpsert: List<PostcardSummaryDto> = emptyList(),
    /** Null on non-pact mutations; full replace when present (A7-T03). */
    val pact: PactPublicDto? = null,
)
