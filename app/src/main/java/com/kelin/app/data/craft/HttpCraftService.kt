package com.kelin.app.data.craft

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.KelinApiClient
import com.kelin.app.data.network.dto.CraftDeleteRequestDto
import com.kelin.app.data.network.dto.CraftDeletedDto
import com.kelin.app.data.network.dto.CraftRedeemEligibilityDto
import com.kelin.app.data.network.dto.CraftSelfTestTicketDto
import com.kelin.app.data.network.dto.CraftSelfTestTurnDto
import com.kelin.app.data.network.dto.CraftSelfTestTurnRequestDto
import com.kelin.app.data.network.dto.CraftSkillDetailDto
import com.kelin.app.data.network.dto.CraftSkillPageDto
import com.kelin.app.data.network.dto.CraftSkillWriteRequestDto
import com.kelin.app.data.network.dto.CraftVisibilityRequestDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.domain.model.CraftDeleted
import com.kelin.app.domain.model.CraftRedeemStatus
import com.kelin.app.domain.model.CraftSelfTestSession
import com.kelin.app.domain.model.CraftSkillDetail
import com.kelin.app.domain.model.CraftSkillPage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.KSerializer
import java.util.UUID

/** Authenticated craft transport. It never substitutes a local or fake skill. */
internal class HttpCraftService(
    private val api: KelinApiClient,
    private val isCurrentSession: () -> Boolean = { true },
) : CraftService {
    override suspend fun listSkills(cursor: String?): CraftSkillPage = call {
        CraftMapper.toDomain(api.get(CraftPaths.skills(cursor), CraftSkillPageDto.serializer(), READ))
    }

    override suspend fun createSkill(
        clientId: UUID,
        title: String,
        keywords: List<String>,
        description: String,
        referenceLinks: List<String>,
    ): CraftSkillDetail = write(CraftPaths.SKILLS, CraftSkillWriteRequestDto(
        clientId.toString(), title, keywords, description, referenceLinks,
    ), null)

    override suspend fun fetchSkill(craftId: UUID): CraftSkillDetail = call {
        skill(craftId, api.get(CraftPaths.skill(craftId), CraftSkillDetailDto.serializer(), READ))
    }

    override suspend fun updateSkill(craftId: UUID, body: CraftSkillWriteRequestDto): CraftSkillDetail = call {
        skill(craftId, api.patch(
            CraftPaths.skill(craftId), json(CraftSkillWriteRequestDto.serializer(), body),
            CraftSkillDetailDto.serializer(), WRITE,
        ))
    }

    override suspend fun setVisibility(craftId: UUID, body: CraftVisibilityRequestDto): CraftSkillDetail = call {
        skill(craftId, api.post(
            CraftPaths.visibility(craftId), json(CraftVisibilityRequestDto.serializer(), body),
            CraftSkillDetailDto.serializer(), WRITE,
        ))
    }

    override suspend fun deleteSkill(craftId: UUID, body: CraftDeleteRequestDto): CraftDeleted = call {
        val dto = api.delete(
            CraftPaths.skill(craftId), json(CraftDeleteRequestDto.serializer(), body),
            CraftDeletedDto.serializer(), WRITE,
        )
        CraftMapper.toDomain(dto).also { require(it.deleted && it.id == craftId) }
    }

    override suspend fun startSelfTest(craftId: UUID): CraftSelfTestSession = call {
        CraftMapper.toDomain(api.post(
            CraftPaths.selfTest(craftId), jsonBody = null, CraftSelfTestTicketDto.serializer(), WRITE,
        ))
    }

    override suspend fun sendSelfTestTurn(body: CraftSelfTestTurnRequestDto): String = call {
        api.post(
            CraftPaths.SELF_TEST_TURNS, json(CraftSelfTestTurnRequestDto.serializer(), body),
            CraftSelfTestTurnDto.serializer(), WRITE,
        ).reply
    }

    override suspend fun fetchRedeemStatus(): CraftRedeemStatus = call {
        CraftMapper.toDomain(api.get(CraftPaths.REDEEM, CraftRedeemEligibilityDto.serializer(), READ))
    }

    private suspend fun write(path: String, body: CraftSkillWriteRequestDto, expected: UUID?): CraftSkillDetail = call {
        val dto = api.post(path, json(CraftSkillWriteRequestDto.serializer(), body), CraftSkillDetailDto.serializer(), WRITE)
        skill(expected, dto)
    }

    private fun skill(expected: UUID?, dto: CraftSkillDetailDto): CraftSkillDetail {
        val skill = CraftMapper.toDomain(dto)
        if (expected != null) require(skill.skill.id == expected)
        return skill
    }

    private fun <T> json(serializer: KSerializer<T>, value: T): String = KelinJson.api.encodeToString(serializer, value)

    private suspend fun <T> call(request: suspend () -> T): T {
        currentCoroutineContext().ensureActive()
        if (!isCurrentSession()) throw ApiRequestException(AppError.NotFound)
        return try {
            request()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: ApiRequestException) {
            throw error
        } catch (_: IllegalArgumentException) {
            throw ApiRequestException(AppError.Decoding)
        } finally {
            currentCoroutineContext().ensureActive()
            if (!isCurrentSession()) throw CancellationException("Craft room changed")
        }
    }

    private companion object {
        const val READ = 15L
        const val WRITE = 30L
    }
}
