package com.kelin.app.data.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Draft ask wire types from `4_server/app/schemas/ask.py`.
 * No reviewed V3 OpenAPI SHA. Rating points are not computed here.
 */
@Serializable
enum class AskRatingDto {
    @SerialName("不满意") UNSATISFIED,
    @SerialName("满意") SATISFIED,
    @SerialName("非常满意") VERY_SATISFIED,
}

@Serializable
enum class AskViewDto {
    @SerialName("all") ALL,
    @SerialName("rated") RATED,
    @SerialName("unrated") UNRATED,
}

@Serializable
enum class AskTurnRoleDto {
    @SerialName("user") USER,
    @SerialName("spirit") SPIRIT,
}

@Serializable
data class AskQuestionSummaryDto(
    val id: String,
    val question: String,
    @SerialName("spirit_name") val spiritName: String,
    @SerialName("spirit_id") val spiritId: String? = null,
    val official: Boolean,
    @SerialName("rank_name") val rankName: CraftRankNameDto? = null,
    @SerialName("skill_title") val skillTitle: String? = null,
    val rated: Boolean,
    val rating: AskRatingDto? = null,
)

@Serializable
data class AskTurnDto(
    val role: AskTurnRoleDto,
    val text: String,
)

@Serializable
data class AskQuestionDetailDto(
    val id: String,
    val question: String,
    @SerialName("spirit_name") val spiritName: String,
    @SerialName("spirit_id") val spiritId: String? = null,
    val official: Boolean,
    @SerialName("rank_name") val rankName: CraftRankNameDto? = null,
    @SerialName("skill_title") val skillTitle: String? = null,
    val rated: Boolean,
    val rating: AskRatingDto? = null,
    val turns: List<AskTurnDto>,
)

@Serializable
data class AskQuestionPageDto(
    val items: List<AskQuestionSummaryDto>,
    @SerialName("next_cursor") val nextCursor: String? = null,
    @SerialName("has_more") val hasMore: Boolean,
)

@Serializable
data class AskRecentDto(
    val items: List<AskQuestionSummaryDto>,
)

@Serializable
data class AskSubmitRequestDto(
    @SerialName("client_id") val clientId: String,
    val text: String,
)

@Serializable
data class AskSubmitResultDto(
    val matched: Boolean,
    val question: AskQuestionDetailDto? = null,
)

@Serializable
data class AskTurnRequestDto(
    @SerialName("client_id") val clientId: String,
    val text: String,
)

@Serializable
data class AskTurnResultDto(
    @SerialName("question_id") val questionId: String,
    val reply: String,
)

@Serializable
data class AskRateRequestDto(
    @SerialName("client_id") val clientId: String,
    val rating: AskRatingDto,
)

@Serializable
data class AskRateResultDto(
    @SerialName("question_id") val questionId: String,
    val rating: AskRatingDto,
)

@Serializable
data class HelpedRowDto(
    @SerialName("spirit_name") val spiritName: String,
    @SerialName("help_count") val helpCount: Int,
)

@Serializable
data class HelpedResultDto(
    val item: HelpedRowDto? = null,
)

@Serializable
data class PublicSkillDto(
    val title: String,
    @SerialName("rank_name") val rankName: CraftRankNameDto? = null,
)

@Serializable
data class AskSpiritPublicProfileDto(
    val id: String,
    val name: String,
    @SerialName("display_name") val displayName: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("help_count") val helpCount: Int,
    val skills: List<PublicSkillDto>,
)
