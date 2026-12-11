package com.kelin.app.data.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Bootstrap snapshot public DTO.
 * Source: `4_server/app/schemas/bootstrap.py` BootstrapSnapshot.
 * No onboarding object / five-round hatching state.
 */
@Serializable
data class BootstrapSnapshotDto(
    @SerialName("schema_version") val schemaVersion: Int,
    @SerialName("snapshot_version") val snapshotVersion: Int,
    @SerialName("api_version") val apiVersion: String,
    val spirit: SpiritPublicDto? = null,
    val room: RoomPublicDto? = null,
    @SerialName("latest_memories") val latestMemories: List<MemoryPublicDto> = emptyList(),
    @SerialName("unread_postcards") val unreadPostcards: List<PostcardSummaryDto> = emptyList(),
    val quotas: List<QuotaUsageDto> = emptyList(),
    @SerialName("feature_flags") val featureFlags: FeatureFlagsDto,
)

@Serializable
data class PostcardSummaryDto(
    val id: String,
    val text: String,
    @SerialName("created_at") val createdAt: String,
)
