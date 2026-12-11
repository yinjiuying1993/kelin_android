package com.kelin.app.data.craft

import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.dto.CraftDeleteRequestDto
import com.kelin.app.data.network.dto.CraftSelfTestTurnRequestDto
import com.kelin.app.data.network.dto.CraftSkillWriteRequestDto
import com.kelin.app.data.network.dto.CraftVisibilityDto
import com.kelin.app.data.network.dto.CraftVisibilityRequestDto
import com.kelin.app.domain.model.CraftDeleted
import com.kelin.app.domain.model.CraftRedeemStatus
import com.kelin.app.domain.model.CraftRequestException
import com.kelin.app.domain.model.CraftSelfTestSession
import com.kelin.app.domain.model.CraftSkillDetail
import com.kelin.app.domain.model.CraftSkillPage
import com.kelin.app.domain.model.CraftSkillSummary
import java.util.UUID

class FakeCraftService(
    private val pages: MutableList<CraftSkillPage> = mutableListOf(),
) : CraftService {
    val cursors: MutableList<String?> = mutableListOf()
    val createClientIds: MutableList<UUID> = mutableListOf()
    val updateClientIds: MutableList<UUID> = mutableListOf()
    val visibilityClientIds: MutableList<UUID> = mutableListOf()
    val deleteClientIds: MutableList<UUID> = mutableListOf()

    var failWith: AppError? = null

    /** Create failures consumed in order. They are not stored as claims. */
    val createFailures: ArrayDeque<AppError> = ArrayDeque()

    var lastCreatePath: String? = null
        private set

    var lastTitle: String? = null
        private set

    var lastKeywords: List<String> = emptyList()
        private set

    var lastLinks: List<String> = emptyList()
        private set

    var fetchFailure: AppError? = null

    val mutationFailures: ArrayDeque<AppError> = ArrayDeque()

    var lastFetchPath: String? = null
        private set

    var lastUpdatePath: String? = null
        private set

    var lastVisibilityPath: String? = null
        private set

    var lastDeletePath: String? = null
        private set

    var lastUpdateBody: CraftSkillWriteRequestDto? = null
        private set

    var lastVisibilityBody: CraftVisibilityRequestDto? = null
        private set

    var lastDeleteBody: CraftDeleteRequestDto? = null
        private set

    private val storedSkills = mutableMapOf<UUID, CraftSkillDetail>()
    private val patchClaims = mutableMapOf<UUID, Pair<PatchClaim, CraftSkillDetail>>()
    private val visibilityClaims = mutableMapOf<UUID, Pair<VisibilityClaim, CraftSkillDetail>>()
    private val deleteClaims = mutableMapOf<UUID, UUID>()

    fun seed(detail: CraftSkillDetail) {
        storedSkills[detail.skill.id] = detail
    }

    fun enqueue(page: CraftSkillPage) {
        pages += page
    }

    override suspend fun listSkills(cursor: String?): CraftSkillPage {
        cursors += cursor
        failWith?.let { throw CraftRequestException(it) }
        if (pages.isEmpty()) {
            return CraftSkillPage(
                totalPoints = 0,
                skills = emptyList(),
                nextCursor = null,
                hasMore = false,
            )
        }
        return pages.removeAt(0)
    }

    override suspend fun createSkill(
        clientId: UUID,
        title: String,
        keywords: List<String>,
        description: String,
        referenceLinks: List<String>,
    ): CraftSkillDetail {
        createClientIds += clientId
        lastCreatePath = CraftPaths.SKILLS
        lastTitle = title
        lastKeywords = keywords
        lastLinks = referenceLinks
        val queued = createFailures.removeFirstOrNull()
        if (queued != null) {
            throw CraftRequestException(queued)
        }
        failWith?.let { throw CraftRequestException(it) }
        val claim = Claim(title, keywords, description, referenceLinks)
        val existing = claims[clientId]
        if (existing != null) {
            if (existing.claim != claim) {
                throw CraftRequestException(AppError.IdempotencyConflict)
            }
            return existing.detail
        }
        // New skill face from the server: 0 points, no rank, points_to_next 1. Not a client rank table.
        val detail = newSkill(title, keywords, description, referenceLinks)
        claims[clientId] = Stored(claim, detail)
        return detail
    }

    private data class Claim(
        val title: String,
        val keywords: List<String>,
        val description: String,
        val referenceLinks: List<String>,
    )

    private data class Stored(
        val claim: Claim,
        val detail: CraftSkillDetail,
    )

    private val claims = mutableMapOf<UUID, Stored>()

    private fun newSkill(
        title: String,
        keywords: List<String>,
        description: String,
        referenceLinks: List<String>,
    ): CraftSkillDetail = CraftSkillDetail(
        skill = CraftSkillSummary(
            id = UUID.randomUUID(),
            title = title,
            isPublic = true,
            points = 0,
            rankName = null,
            pointsToNext = 1,
            atMaxRank = false,
            updatedAt = "2026-11-03T02:00:00Z",
        ),
        keywords = keywords,
        description = description,
        referenceLinks = referenceLinks,
    )

    override suspend fun fetchSkill(craftId: UUID): CraftSkillDetail {
        lastFetchPath = CraftPaths.skill(craftId)
        fetchFailure?.let { throw CraftRequestException(it) }
        return storedSkills[craftId] ?: throw CraftRequestException(AppError.NotFound)
    }

    override suspend fun updateSkill(
        craftId: UUID,
        body: CraftSkillWriteRequestDto,
    ): CraftSkillDetail {
        lastUpdatePath = CraftPaths.skill(craftId)
        lastUpdateBody = body
        val clientId = UUID.fromString(body.clientId)
        updateClientIds += clientId
        consumeMutationFailure()?.let { throw CraftRequestException(it) }
        val claim = PatchClaim(
            craftId,
            body.title,
            body.keywords,
            body.description,
            body.referenceLinks,
        )
        val existing = patchClaims[clientId]
        if (existing != null) {
            if (existing.first != claim) throw CraftRequestException(AppError.IdempotencyConflict)
            return existing.second
        }
        val current = storedSkills[craftId] ?: throw CraftRequestException(AppError.NotFound)
        val updated = current.copy(
            skill = current.skill.copy(title = body.title),
            keywords = body.keywords,
            description = body.description,
            referenceLinks = body.referenceLinks,
        )
        storedSkills[craftId] = updated
        patchClaims[clientId] = claim to updated
        return updated
    }

    override suspend fun setVisibility(
        craftId: UUID,
        body: CraftVisibilityRequestDto,
    ): CraftSkillDetail {
        lastVisibilityPath = CraftPaths.visibility(craftId)
        lastVisibilityBody = body
        val clientId = UUID.fromString(body.clientId)
        visibilityClientIds += clientId
        consumeMutationFailure()?.let { throw CraftRequestException(it) }
        val isPublic = body.visibility == CraftVisibilityDto.PUBLIC
        val claim = VisibilityClaim(craftId, isPublic)
        val existing = visibilityClaims[clientId]
        if (existing != null) {
            if (existing.first != claim) throw CraftRequestException(AppError.IdempotencyConflict)
            return existing.second
        }
        val current = storedSkills[craftId] ?: throw CraftRequestException(AppError.NotFound)
        val updated = current.copy(skill = current.skill.copy(isPublic = isPublic))
        storedSkills[craftId] = updated
        visibilityClaims[clientId] = claim to updated
        return updated
    }

    override suspend fun deleteSkill(
        craftId: UUID,
        body: CraftDeleteRequestDto,
    ): CraftDeleted {
        lastDeletePath = CraftPaths.skill(craftId)
        lastDeleteBody = body
        val clientId = UUID.fromString(body.clientId)
        deleteClientIds += clientId
        consumeMutationFailure()?.let { throw CraftRequestException(it) }
        val existing = deleteClaims[clientId]
        if (existing != null) {
            if (existing != craftId) throw CraftRequestException(AppError.IdempotencyConflict)
            return CraftDeleted(id = craftId, deleted = true)
        }
        if (storedSkills.remove(craftId) == null) {
            throw CraftRequestException(AppError.NotFound)
        }
        deleteClaims[clientId] = craftId
        return CraftDeleted(id = craftId, deleted = true)
    }

    var startFailure: AppError? = null
    var turnFailure: AppError? = null
    val turnReplies: ArrayDeque<String> = ArrayDeque()

    var lastStartPath: String? = null
        private set

    val turnBodies: MutableList<CraftSelfTestTurnRequestDto> = mutableListOf()

    var selfTestTicket: UUID = UUID.fromString("40000000-0000-4000-8000-000000000099")
    var selfTestExpiresAt: String = "2026-11-04T01:00:00Z"

    override suspend fun startSelfTest(craftId: UUID): CraftSelfTestSession {
        lastStartPath = CraftPaths.selfTest(craftId)
        startFailure?.let { throw CraftRequestException(it) }
        return CraftSelfTestSession(ticket = selfTestTicket, expiresAt = selfTestExpiresAt)
    }

    override suspend fun sendSelfTestTurn(body: CraftSelfTestTurnRequestDto): String {
        turnBodies += body
        turnFailure?.let { throw CraftRequestException(it) }
        return turnReplies.removeFirstOrNull()
            ?: throw CraftRequestException(AppError.ModelUnavailable)
    }

    var redeemStatus: CraftRedeemStatus? = null
    var redeemFailure: AppError? = null

    var lastRedeemPath: String? = null
        private set

    var redeemHadBody: Boolean = false
        private set

    override suspend fun fetchRedeemStatus(): CraftRedeemStatus {
        lastRedeemPath = CraftPaths.REDEEM
        redeemHadBody = false
        redeemFailure?.let { throw CraftRequestException(it) }
        return redeemStatus ?: throw CraftRequestException(AppError.NotFound)
    }

    private fun consumeMutationFailure(): AppError? = mutationFailures.removeFirstOrNull()

    private data class PatchClaim(
        val craftId: UUID,
        val title: String,
        val keywords: List<String>,
        val description: String,
        val referenceLinks: List<String>,
    )

    private data class VisibilityClaim(
        val craftId: UUID,
        val isPublic: Boolean,
    )
}
