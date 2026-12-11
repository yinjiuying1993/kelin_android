package com.kelin.app.domain.model

import com.kelin.app.core.error.AppError
import java.util.UUID

data class CraftSkillSummary(
    val id: UUID,
    val title: String,
    val isPublic: Boolean,
    val points: Int,
    /** Server rank name. The client does not derive it from points. */
    val rankName: String?,
    /** Stored from the wire. Not the doll redeem gap. */
    val pointsToNext: Int?,
    val atMaxRank: Boolean,
    val updatedAt: String,
)

data class CraftSkillPage(
    val totalPoints: Int,
    val skills: List<CraftSkillSummary>,
    val nextCursor: String?,
    val hasMore: Boolean,
)

data class CraftTreasury(
    val points: Int,
    val redeemThreshold: Int,
    val redeemGap: Int,
)

/** Raw teach form. Keywords and links are split on newlines before the request. */
data class CraftCreateDraft(
    val title: String,
    val keywords: String,
    val description: String,
    val referenceLinks: String,
)

/** Body fields for POST /craft/skills, after trim. `description` is the wire name. */
data class CraftCreatePayload(
    val title: String,
    val keywords: List<String>,
    val description: String,
    val referenceLinks: List<String>,
)

data class CraftSkillDetail(
    val skill: CraftSkillSummary,
    val keywords: List<String>,
    val description: String,
    val referenceLinks: List<String>,
)

data class CraftDeleted(
    val id: UUID,
    val deleted: Boolean,
)

data class CraftRedeemStatus(
    val eligible: Boolean,
    val totalPoints: Int,
    val redeemed: Boolean,
)

data class CraftSelfTestSession(
    val ticket: UUID,
    val expiresAt: String,
)

sealed class CraftSelfTestLine {
    data class User(val text: String) : CraftSelfTestLine()
    data class Reply(val text: String) : CraftSelfTestLine()
}

/** List failures. [AppError] itself is not throwable. */
class CraftRequestException(val error: AppError) : Exception()
