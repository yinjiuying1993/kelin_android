package com.kelin.app.data.craft

import com.kelin.app.data.network.dto.CraftDeleteRequestDto
import com.kelin.app.data.network.dto.CraftSelfTestTurnRequestDto
import com.kelin.app.data.network.dto.CraftSkillWriteRequestDto
import com.kelin.app.data.network.dto.CraftVisibilityRequestDto
import com.kelin.app.domain.model.CraftDeleted
import com.kelin.app.domain.model.CraftRedeemStatus
import com.kelin.app.domain.model.CraftSelfTestSession
import com.kelin.app.domain.model.CraftSkillDetail
import com.kelin.app.domain.model.CraftSkillPage
import java.util.UUID

/** Owner skill list, create, detail, save, visibility, and delete. Redeem stays later. */
interface CraftService {
    suspend fun listSkills(cursor: String?): CraftSkillPage

    suspend fun createSkill(
        clientId: UUID,
        title: String,
        keywords: List<String>,
        description: String,
        referenceLinks: List<String>,
    ): CraftSkillDetail

    suspend fun fetchSkill(craftId: UUID): CraftSkillDetail

    suspend fun updateSkill(craftId: UUID, body: CraftSkillWriteRequestDto): CraftSkillDetail

    suspend fun setVisibility(craftId: UUID, body: CraftVisibilityRequestDto): CraftSkillDetail

    /** DELETE with a JSON body. The body is required and is only client_id. */
    suspend fun deleteSkill(craftId: UUID, body: CraftDeleteRequestDto): CraftDeleted

    /** POST with no body. */
    suspend fun startSelfTest(craftId: UUID): CraftSelfTestSession

    /** POST ticket and text only. History is not part of the body. */
    suspend fun sendSelfTestTurn(body: CraftSelfTestTurnRequestDto): String

    /** GET with no body. There is no client redeem-mark route. */
    suspend fun fetchRedeemStatus(): CraftRedeemStatus
}
