package com.kelin.app.data.ask

import com.kelin.app.data.network.dto.AskSpiritPublicProfileDto
import com.kelin.app.data.network.dto.AskQuestionDetailDto
import com.kelin.app.data.network.dto.AskQuestionPageDto
import com.kelin.app.data.network.dto.AskQuestionSummaryDto
import com.kelin.app.data.network.dto.AskRecentDto
import com.kelin.app.data.network.dto.AskRatingDto
import com.kelin.app.data.network.dto.AskRateRequestDto
import com.kelin.app.data.network.dto.AskRateResultDto
import com.kelin.app.data.network.dto.AskSubmitRequestDto
import com.kelin.app.data.network.dto.AskTurnRequestDto
import com.kelin.app.data.network.dto.AskTurnResultDto
import com.kelin.app.data.network.dto.AskSubmitResultDto
import com.kelin.app.data.network.dto.AskTurnDto
import com.kelin.app.data.network.dto.AskTurnRoleDto
import com.kelin.app.data.network.dto.CraftRankNameDto
import com.kelin.app.domain.model.AskFollowReply
import com.kelin.app.domain.model.AskPublicProfile
import com.kelin.app.domain.model.AskPublicSkill
import com.kelin.app.domain.model.AskRatingResult
import com.kelin.app.domain.rules.AskRatingChoice
import com.kelin.app.domain.model.AskQuestion
import com.kelin.app.domain.model.AskQuestionPage
import com.kelin.app.domain.model.AskQuestionSummary
import com.kelin.app.domain.model.AskSubmitResult
import com.kelin.app.domain.model.AskTurn
import com.kelin.app.domain.model.AskTurnRole
import java.util.UUID

object AskMapper {
    fun toDomain(dto: AskSpiritPublicProfileDto): AskPublicProfile {
        val displayName = dto.displayName?.trim().orEmpty()
        return AskPublicProfile(
            id = UUID.fromString(dto.id),
            name = if (displayName.isEmpty()) dto.name else displayName,
            helpCount = dto.helpCount,
            avatarUrl = dto.avatarUrl.orEmpty(),
            skills = dto.skills.map { skill ->
                AskPublicSkill(title = skill.title, rankName = skill.rankName?.wireName())
            },
        )
    }

    fun ratingRequest(clientId: UUID, choice: AskRatingChoice): AskRateRequestDto =
        AskRateRequestDto(clientId = clientId.toString(), rating = choice.toDto())

    fun toDomain(dto: AskRateResultDto): AskRatingResult = AskRatingResult(
        questionId = UUID.fromString(dto.questionId),
        rating = dto.rating.wireName(),
    )

    fun followRequest(clientId: UUID, text: String): AskTurnRequestDto =
        AskTurnRequestDto(clientId = clientId.toString(), text = text)

    fun toDomain(dto: AskTurnResultDto): AskFollowReply = AskFollowReply(
        questionId = UUID.fromString(dto.questionId),
        reply = dto.reply,
    )

    fun submitRequest(clientId: UUID, text: String): AskSubmitRequestDto =
        AskSubmitRequestDto(clientId = clientId.toString(), text = text)

    fun toDomain(dto: AskSubmitResultDto): AskSubmitResult {
        require(dto.matched == (dto.question != null)) {
            "matched submit includes the dialogue, unmatched submit does not"
        }
        return AskSubmitResult(
            matched = dto.matched,
            question = dto.question?.let(::toDomain),
        )
    }

    fun toDomain(dto: AskQuestionPageDto): AskQuestionPage = AskQuestionPage(
        items = dto.items.map(::toDomain),
        nextCursor = dto.nextCursor,
        hasMore = dto.hasMore,
    )

    fun toDomain(dto: AskRecentDto): List<AskQuestionSummary> =
        dto.items.take(3).map(::toDomain)

    fun toDomain(dto: AskQuestionSummaryDto): AskQuestionSummary {
        require(dto.rated == (dto.rating != null)) {
            "rated question needs a rating, unrated question has none"
        }
        return AskQuestionSummary(
            id = UUID.fromString(dto.id),
            question = dto.question,
            spiritName = dto.spiritName,
            spiritId = dto.spiritId?.let(UUID::fromString),
            official = dto.official,
            rankName = dto.rankName?.wireName(),
            skillTitle = dto.skillTitle,
            rated = dto.rated,
            rating = dto.rating?.wireName(),
        )
    }

    fun toDomain(dto: AskQuestionDetailDto): AskQuestion = AskQuestion(
        id = UUID.fromString(dto.id),
        question = dto.question,
        spiritName = dto.spiritName,
        spiritId = dto.spiritId?.let(UUID::fromString),
        official = dto.official,
        rankName = dto.rankName?.wireName(),
        skillTitle = dto.skillTitle,
        rated = dto.rated,
        rating = dto.rating?.wireName(),
        turns = dto.turns.map(::toDomain),
    )

    private fun toDomain(dto: AskTurnDto): AskTurn = AskTurn(
        role = when (dto.role) {
            AskTurnRoleDto.USER -> AskTurnRole.USER
            AskTurnRoleDto.SPIRIT -> AskTurnRole.SPIRIT
        },
        text = dto.text,
    )

    private fun CraftRankNameDto.wireName(): String = when (this) {
        CraftRankNameDto.APPRENTICE -> "门边学徒"
        CraftRankNameDto.HELPER -> "搭手帮工"
        CraftRankNameDto.CRAFTSMAN -> "上手匠人"
        CraftRankNameDto.MASTER -> "独当师傅"
        CraftRankNameDto.EXPERT -> "掌作名匠"
        CraftRankNameDto.GRANDMASTER -> "镇场宗师"
    }

    private fun AskRatingChoice.toDto(): AskRatingDto = when (this) {
        AskRatingChoice.UNSATISFIED -> AskRatingDto.UNSATISFIED
        AskRatingChoice.SATISFIED -> AskRatingDto.SATISFIED
        AskRatingChoice.VERY_SATISFIED -> AskRatingDto.VERY_SATISFIED
    }

    private fun AskRatingDto.wireName(): String = when (this) {
        AskRatingDto.UNSATISFIED -> "不满意"
        AskRatingDto.SATISFIED -> "满意"
        AskRatingDto.VERY_SATISFIED -> "非常满意"
    }
}
