package com.kelin.app.data.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Draft craft wire types from `4_server/app/schemas/craft.py`.
 * No reviewed V3 OpenAPI SHA. Unknown keys fail. Rank is stored, not computed.
 */
@Serializable
enum class CraftVisibilityDto {
    @SerialName("public") PUBLIC,
    @SerialName("private") PRIVATE,
}

@Serializable
enum class CraftRankNameDto {
    @SerialName("门边学徒") APPRENTICE,
    @SerialName("搭手帮工") HELPER,
    @SerialName("上手匠人") CRAFTSMAN,
    @SerialName("独当师傅") MASTER,
    @SerialName("掌作名匠") EXPERT,
    @SerialName("镇场宗师") GRANDMASTER,
}

@Serializable
data class CraftSkillSummaryDto(
    val id: String,
    val title: String,
    val visibility: CraftVisibilityDto,
    val points: Int,
    @SerialName("rank_name") val rankName: CraftRankNameDto? = null,
    @SerialName("points_to_next") val pointsToNext: Int? = null,
    @SerialName("at_max_rank") val atMaxRank: Boolean,
    @SerialName("updated_at") val updatedAt: String,
)

@Serializable
data class CraftSkillDetailDto(
    val id: String,
    val title: String,
    val visibility: CraftVisibilityDto,
    val points: Int,
    @SerialName("rank_name") val rankName: CraftRankNameDto? = null,
    @SerialName("points_to_next") val pointsToNext: Int? = null,
    @SerialName("at_max_rank") val atMaxRank: Boolean,
    @SerialName("updated_at") val updatedAt: String,
    val keywords: List<String>,
    val description: String,
    @SerialName("reference_links") val referenceLinks: List<String> = emptyList(),
)

@Serializable
data class CraftSkillPageDto(
    @SerialName("total_points") val totalPoints: Int,
    val items: List<CraftSkillSummaryDto>,
    @SerialName("next_cursor") val nextCursor: String? = null,
    @SerialName("has_more") val hasMore: Boolean,
)

@Serializable
data class CraftSkillWriteRequestDto(
    @SerialName("client_id") val clientId: String,
    val title: String,
    val keywords: List<String>,
    val description: String,
    @SerialName("reference_links") val referenceLinks: List<String> = emptyList(),
)

@Serializable
data class CraftVisibilityRequestDto(
    @SerialName("client_id") val clientId: String,
    val visibility: CraftVisibilityDto,
)

@Serializable
data class CraftDeleteRequestDto(
    @SerialName("client_id") val clientId: String,
)

@Serializable
data class CraftDeletedDto(
    val id: String,
    val deleted: Boolean,
)

@Serializable
data class CraftSelfTestTicketDto(
    val ticket: String,
    @SerialName("expires_at") val expiresAt: String,
)

@Serializable
data class CraftSelfTestTurnRequestDto(
    val ticket: String,
    val text: String,
)

@Serializable
data class CraftSelfTestTurnDto(
    val reply: String,
)

@Serializable
data class CraftRedeemEligibilityDto(
    val eligible: Boolean,
    @SerialName("total_points") val totalPoints: Int,
    val redeemed: Boolean,
)
