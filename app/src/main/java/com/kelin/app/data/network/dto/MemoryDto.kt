package com.kelin.app.data.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class MemoryTypeDto {
    @SerialName("preference")
    PREFERENCE,

    @SerialName("knowledge")
    KNOWLEDGE,

    @SerialName("emotion")
    EMOTION,

    @SerialName("relationship")
    RELATIONSHIP,
}

@Serializable
enum class MemoryStatusDto {
    @SerialName("active")
    ACTIVE,

    @SerialName("sealed")
    SEALED,

    @SerialName("deleted")
    DELETED,
}

@Serializable
enum class MemoryFilterDto {
    @SerialName("all")
    ALL,

    @SerialName("preference")
    PREFERENCE,

    @SerialName("knowledge")
    KNOWLEDGE,

    @SerialName("emotion")
    EMOTION,

    @SerialName("relationship")
    RELATIONSHIP,
}

@Serializable
enum class MemoryPatchActionDto {
    @SerialName("correct")
    CORRECT,

    @SerialName("seal")
    SEAL,
}

@Serializable
data class MemoryPublicDto(
    val id: String,
    val type: MemoryTypeDto,
    val summary: String,
    val tags: List<String> = emptyList(),
    val salience: Int,
    val confidence: Double,
    val status: MemoryStatusDto,
    val version: Int,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class MemoryTombstoneDto(
    val id: String,
    @SerialName("deleted_at") val deletedAt: String,
)

@Serializable
data class MemoryPageDto(
    val items: List<MemoryPublicDto>,
    val tombstones: List<MemoryTombstoneDto> = emptyList(),
    @SerialName("next_cursor") val nextCursor: String? = null,
    @SerialName("has_more") val hasMore: Boolean,
    @SerialName("snapshot_at") val snapshotAt: String,
)

@Serializable
data class MemoryPatchRequestDto(
    @SerialName("client_id") val clientId: String,
    @SerialName("expected_version") val expectedVersion: Int,
    val action: MemoryPatchActionDto,
    val summary: String? = null,
)

@Serializable
data class MemoryDeleteRequestDto(
    @SerialName("client_id") val clientId: String,
    @SerialName("expected_version") val expectedVersion: Int,
)

@Serializable
data class MemoryClearRequestDto(
    @SerialName("client_id") val clientId: String,
    val confirm: String,
)
