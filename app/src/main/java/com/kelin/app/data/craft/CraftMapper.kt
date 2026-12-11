package com.kelin.app.data.craft

import com.kelin.app.data.network.dto.CraftRedeemEligibilityDto
import com.kelin.app.data.network.dto.CraftDeleteRequestDto
import com.kelin.app.data.network.dto.CraftDeletedDto
import com.kelin.app.data.network.dto.CraftSelfTestTicketDto
import com.kelin.app.data.network.dto.CraftSelfTestTurnRequestDto
import com.kelin.app.data.network.dto.CraftRankNameDto
import com.kelin.app.data.network.dto.CraftSkillDetailDto
import com.kelin.app.data.network.dto.CraftSkillPageDto
import com.kelin.app.data.network.dto.CraftSkillSummaryDto
import com.kelin.app.data.network.dto.CraftSkillWriteRequestDto
import com.kelin.app.data.network.dto.CraftVisibilityDto
import com.kelin.app.data.network.dto.CraftVisibilityRequestDto
import com.kelin.app.domain.model.CraftCreatePayload
import com.kelin.app.domain.model.CraftRedeemStatus
import com.kelin.app.domain.model.CraftDeleted
import com.kelin.app.domain.model.CraftSelfTestSession
import com.kelin.app.domain.model.CraftSkillDetail
import com.kelin.app.domain.model.CraftSkillPage
import com.kelin.app.domain.model.CraftSkillSummary
import java.util.UUID

object CraftMapper {
    fun toDomain(dto: CraftSkillPageDto): CraftSkillPage = CraftSkillPage(
        totalPoints = dto.totalPoints,
        skills = dto.items.map(::toDomain),
        nextCursor = dto.nextCursor,
        hasMore = dto.hasMore,
    )

    fun toDomain(dto: CraftSkillDetailDto): CraftSkillDetail = CraftSkillDetail(
        skill = CraftSkillSummary(
            id = UUID.fromString(dto.id),
            title = dto.title,
            isPublic = dto.visibility == CraftVisibilityDto.PUBLIC,
            points = dto.points,
            rankName = dto.rankName?.wireName(),
            pointsToNext = dto.pointsToNext,
            atMaxRank = dto.atMaxRank,
            updatedAt = dto.updatedAt,
        ),
        keywords = dto.keywords,
        description = dto.description,
        referenceLinks = dto.referenceLinks,
    )

    fun visibilityRequest(clientId: UUID, isPublic: Boolean): CraftVisibilityRequestDto =
        CraftVisibilityRequestDto(
            clientId = clientId.toString(),
            visibility = if (isPublic) CraftVisibilityDto.PUBLIC else CraftVisibilityDto.PRIVATE,
        )

    fun toDomain(dto: CraftRedeemEligibilityDto): CraftRedeemStatus = CraftRedeemStatus(
        eligible = dto.eligible,
        totalPoints = dto.totalPoints,
        redeemed = dto.redeemed,
    )

    fun toDomain(dto: CraftSelfTestTicketDto): CraftSelfTestSession = CraftSelfTestSession(
        ticket = UUID.fromString(dto.ticket),
        expiresAt = dto.expiresAt,
    )

    fun selfTestTurn(ticket: UUID, text: String): CraftSelfTestTurnRequestDto =
        CraftSelfTestTurnRequestDto(ticket = ticket.toString(), text = text)

    fun deleteRequest(clientId: UUID): CraftDeleteRequestDto =
        CraftDeleteRequestDto(clientId = clientId.toString())

    fun toDomain(dto: CraftDeletedDto): CraftDeleted = CraftDeleted(
        id = UUID.fromString(dto.id),
        deleted = dto.deleted,
    )

    fun createRequest(clientId: UUID, payload: CraftCreatePayload): CraftSkillWriteRequestDto =
        CraftSkillWriteRequestDto(
            clientId = clientId.toString(),
            title = payload.title,
            keywords = payload.keywords,
            description = payload.description,
            referenceLinks = payload.referenceLinks,
        )

    fun toDomain(dto: CraftSkillSummaryDto): CraftSkillSummary = CraftSkillSummary(
        id = UUID.fromString(dto.id),
        title = dto.title,
        isPublic = dto.visibility == CraftVisibilityDto.PUBLIC,
        points = dto.points,
        rankName = dto.rankName?.wireName(),
        pointsToNext = dto.pointsToNext,
        atMaxRank = dto.atMaxRank,
        updatedAt = dto.updatedAt,
    )

    private fun CraftRankNameDto.wireName(): String = when (this) {
        CraftRankNameDto.APPRENTICE -> "门边学徒"
        CraftRankNameDto.HELPER -> "搭手帮工"
        CraftRankNameDto.CRAFTSMAN -> "上手匠人"
        CraftRankNameDto.MASTER -> "独当师傅"
        CraftRankNameDto.EXPERT -> "掌作名匠"
        CraftRankNameDto.GRANDMASTER -> "镇场宗师"
    }
}
