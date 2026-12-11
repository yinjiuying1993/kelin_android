package com.kelin.app.data.recall

import com.kelin.app.data.network.dto.MutationResourceDto
import com.kelin.app.data.network.dto.MutationResultDto
import com.kelin.app.data.network.dto.RecallMethodDto
import com.kelin.app.data.network.dto.RecallResourceDto
import com.kelin.app.data.network.mapper.MemoryFeedSettingsMapper
import com.kelin.app.data.network.mapper.SessionPatchMapper
import com.kelin.app.domain.model.RecallMutation
import com.kelin.app.domain.rules.RecallSubmissionRules

object RecallMutationMapper {
    fun toDomain(
        result: MutationResultDto,
        serverTime: String? = null,
    ): RecallMutation {
        val patch = SessionPatchMapper.toDomain(result, serverTime)
        val resource = MemoryFeedSettingsMapper.toDomain(asRecallResourceDto(result.resource))
        RecallSubmissionRules.requireFoodOnly(resource.method)
        return RecallMutation(resource = resource, patch = patch)
    }

    private fun asRecallResourceDto(dto: MutationResourceDto): RecallResourceDto {
        require(dto.type == "recall") { "recall resource type" }
        val method = when (dto.method) {
            "food" -> RecallMethodDto.FOOD
            "sight", "sight_memory" -> error("recall must not use sight_memory")
            else -> error("recall method required: ${dto.method}")
        }
        return RecallResourceDto(
            type = dto.type,
            id = dto.id,
            version = dto.version,
            method = method,
        )
    }
}
