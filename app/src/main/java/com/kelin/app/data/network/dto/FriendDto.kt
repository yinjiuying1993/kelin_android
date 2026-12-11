package com.kelin.app.data.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class PublicSpiritProfileDto(
    val id: String,
    val title: String,
    val stage: String,
    @SerialName("public_marks") val publicMarks: List<String> = emptyList(),
    val status: String,
)

@Serializable
data class FriendPublicDto(
    @SerialName("friend_id") val friendId: String,
    val spirit: PublicSpiritProfileDto,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class FriendPageDto(
    val items: List<FriendPublicDto>,
    @SerialName("next_cursor") val nextCursor: String? = null,
    @SerialName("has_more") val hasMore: Boolean,
    @SerialName("snapshot_at") val snapshotAt: String,
)

@Serializable
data class AddFriendRequestDto(
    @SerialName("client_id") val clientId: String,
    @SerialName("invite_code") val inviteCode: String,
)

@Serializable
data class SocialPatchDto(
    @SerialName("friends_upsert") val friendsUpsert: List<FriendPublicDto> = emptyList(),
    @SerialName("friends_removed") val friendsRemoved: List<String> = emptyList(),
)

@Serializable
data class FriendMutationPatchDto(
    @SerialName("snapshot_version") val snapshotVersion: Int,
    val spirit: JsonElement? = null,
    val preferences: JsonElement? = null,
    val room: JsonElement? = null,
    val report: JsonElement? = null,
    val social: SocialPatchDto? = null,
    @SerialName("memories_upsert") val memoriesUpsert: List<JsonElement> = emptyList(),
    @SerialName("memory_tombstones") val memoryTombstones: List<JsonElement> = emptyList(),
    @SerialName("postcards_upsert") val postcardsUpsert: List<JsonElement> = emptyList(),
)

@Serializable
data class AddFriendResultDto(
    val resource: FriendPublicDto,
    val patch: FriendMutationPatchDto,
    val quotas: List<QuotaUsageDto> = emptyList(),
    val events: List<MutationEventDto> = emptyList(),
)
