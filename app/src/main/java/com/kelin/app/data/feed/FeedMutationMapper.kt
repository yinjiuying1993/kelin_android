package com.kelin.app.data.feed

import com.kelin.app.data.network.dto.FeedKindDto
import com.kelin.app.data.network.dto.FeedResourceDto
import com.kelin.app.data.network.dto.FeedResourceStatusDto
import com.kelin.app.data.network.dto.MutationResourceDto
import com.kelin.app.data.network.dto.MutationResultDto
import com.kelin.app.data.network.dto.PromiseStatusDto
import com.kelin.app.data.network.mapper.MemoryFeedSettingsMapper
import com.kelin.app.data.network.mapper.SessionPatchMapper
import com.kelin.app.domain.model.FeedMutation
import com.kelin.app.domain.model.FeedResource

object FeedMutationMapper {
    fun toDomain(
        result: MutationResultDto,
        serverTime: String? = null,
    ): FeedMutation {
        val patch = SessionPatchMapper.toDomain(result, serverTime)
        val resource = MemoryFeedSettingsMapper.toDomain(asFeedResourceDto(result.resource))
        return FeedMutation(resource = resource, patch = patch)
    }

    fun toDomain(dto: FeedResourceDto): FeedResource =
        MemoryFeedSettingsMapper.toDomain(dto)

    private fun asFeedResourceDto(dto: MutationResourceDto): FeedResourceDto {
        require(dto.type == "feed") { "feed resource type" }
        val kind = when (dto.kind) {
            "food" -> FeedKindDto.FOOD
            "knowledge" -> FeedKindDto.KNOWLEDGE
            "emotion" -> FeedKindDto.EMOTION
            "promise" -> FeedKindDto.PROMISE
            else -> error("feed kind required: ${dto.kind}")
        }
        val status = when (dto.status) {
            "accepted" -> FeedResourceStatusDto.ACCEPTED
            "cancelled" -> FeedResourceStatusDto.CANCELLED
            else -> error("feed status required: ${dto.status}")
        }
        val promiseStatus = when (dto.promiseStatus) {
            null -> null
            "active" -> PromiseStatusDto.ACTIVE
            "completed" -> PromiseStatusDto.COMPLETED
            "cancelled" -> PromiseStatusDto.CANCELLED
            else -> error("unknown promise_status: ${dto.promiseStatus}")
        }
        return FeedResourceDto(
            type = dto.type,
            id = dto.id,
            version = dto.version,
            kind = kind,
            status = status,
            promiseStatus = promiseStatus,
        )
    }
}
