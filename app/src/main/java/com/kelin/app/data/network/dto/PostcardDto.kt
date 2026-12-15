package com.kelin.app.data.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class NpcProfileDto(
    @SerialName("npc_id") val npcId: String,
    val title: String,
    @SerialName("public_marks") val publicMarks: List<String> = emptyList(),
)

@Serializable
data class VisitContextDto(
    val title: String,
    val stage: String,
    val weather: String,
    @SerialName("public_marks") val publicMarks: List<String> = emptyList(),
)

@Serializable
data class VisitPublicDto(
    val type: String? = null,
    val id: String,
    @SerialName("plan_id") val planId: String,
    @SerialName("destination_index") val destinationIndex: Int,
    val status: String,
    val host: PublicSpiritProfileDto? = null,
    val npc: NpcProfileDto? = null,
    @SerialName("public_context") val publicContext: VisitContextDto,
)

@Serializable
data class PostcardPublicDto(
    val id: String,
    @SerialName("visit_id") val visitId: String,
    val sender: PublicSpiritProfileDto? = null,
    val npc: NpcProfileDto? = null,
    val text: String,
    @SerialName("read_at") val readAt: String? = null,
    @SerialName("created_at") val createdAt: String,
    val visit: VisitPublicDto,
)

@Serializable
data class PostcardPageDto(
    val items: List<PostcardPublicDto>,
    @SerialName("next_cursor") val nextCursor: String? = null,
    @SerialName("has_more") val hasMore: Boolean,
    @SerialName("snapshot_at") val snapshotAt: String,
)

@Serializable
data class PostcardReadRequestDto(
    @SerialName("client_id") val clientId: String,
)

@Serializable
data class PostcardReadResourceDto(
    val id: String,
    @SerialName("read_at") val readAt: String,
)

@Serializable
data class PostcardMutationPatchDto(
    @SerialName("snapshot_version") val snapshotVersion: Int,
    val spirit: JsonElement? = null,
    val preferences: JsonElement? = null,
    val room: JsonElement? = null,
    val report: JsonElement? = null,
    val social: JsonElement? = null,
    @SerialName("memories_upsert") val memoriesUpsert: List<JsonElement> = emptyList(),
    @SerialName("memory_tombstones") val memoryTombstones: List<JsonElement> = emptyList(),
    @SerialName("postcards_upsert") val postcardsUpsert: List<PostcardPublicDto> = emptyList(),
    val pact: JsonElement? = null,
)

@Serializable
data class PostcardReadResultDto(
    val resource: PostcardReadResourceDto,
    val patch: PostcardMutationPatchDto,
    val quotas: List<QuotaUsageDto> = emptyList(),
    val events: List<MutationEventDto> = emptyList(),
)
