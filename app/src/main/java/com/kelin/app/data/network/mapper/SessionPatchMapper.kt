package com.kelin.app.data.network.mapper

import com.kelin.app.data.network.dto.ChatMutationResultDto
import com.kelin.app.data.network.dto.MutationEventDto
import com.kelin.app.data.network.dto.MutationResourceDto
import com.kelin.app.data.network.dto.MutationResultDto
import com.kelin.app.data.network.dto.PactMutationResultDto
import com.kelin.app.data.network.dto.SessionPatchDto
import com.kelin.app.data.network.dto.SynthesizeMutationResultDto
import com.kelin.app.data.network.dto.TranscribeMutationResultDto
import com.kelin.app.domain.model.MutationEvent
import com.kelin.app.domain.model.MutationResource
import com.kelin.app.domain.model.SessionPatch
import kotlinx.serialization.json.JsonNull
import java.util.UUID

object SessionPatchMapper {
    fun toDomain(
        result: MutationResultDto,
        serverTime: String? = null,
    ): SessionPatch {
        requireNullPlaceholder(result.patch.report, "report")
        requireNullPlaceholder(result.patch.social, "social")
        val patch = toDomain(result.patch)
        val resource = toDomain(result.resource)
        return patch.copy(
            clearsAllMemories = resource.type == "memory_clear",
            quotas = result.quotas.map(MemoryFeedSettingsMapper::toDomain),
            events = result.events.map(::toDomain),
            resource = resource,
            serverTime = serverTime,
        )
    }

    fun toDomain(
        result: PactMutationResultDto,
        serverTime: String? = null,
    ): SessionPatch {
        requireNullPlaceholder(result.patch.report, "report")
        requireNullPlaceholder(result.patch.social, "social")
        val patch = toDomain(result.patch)
        return patch.copy(
            quotas = result.quotas.map(MemoryFeedSettingsMapper::toDomain),
            events = result.events.map(::toDomain),
            serverTime = serverTime,
        )
    }

    fun toDomain(
        result: ChatMutationResultDto,
        serverTime: String? = null,
    ): SessionPatch {
        requireNullPlaceholder(result.patch.report, "report")
        requireNullPlaceholder(result.patch.social, "social")
        val patch = toDomain(result.patch)
        return patch.copy(
            quotas = result.quotas.map(MemoryFeedSettingsMapper::toDomain),
            events = result.events.map(::toDomain),
            serverTime = serverTime,
        )
    }

    fun toDomain(
        result: TranscribeMutationResultDto,
        serverTime: String? = null,
    ): SessionPatch {
        requireNullPlaceholder(result.patch.report, "report")
        requireNullPlaceholder(result.patch.social, "social")
        val patch = toDomain(result.patch)
        return patch.copy(
            quotas = result.quotas.map(MemoryFeedSettingsMapper::toDomain),
            events = result.events.map(::toDomain),
            serverTime = serverTime,
        )
    }

    fun toDomain(
        result: SynthesizeMutationResultDto,
        serverTime: String? = null,
    ): SessionPatch {
        requireNullPlaceholder(result.patch.report, "report")
        requireNullPlaceholder(result.patch.social, "social")
        val patch = toDomain(result.patch)
        return patch.copy(
            quotas = result.quotas.map(MemoryFeedSettingsMapper::toDomain),
            events = result.events.map(::toDomain),
            serverTime = serverTime,
        )
    }

    fun toDomain(dto: SessionPatchDto): SessionPatch {
        require(dto.snapshotVersion >= 1) { "snapshot_version must be >= 1" }
        requireNullPlaceholder(dto.report, "report")
        requireNullPlaceholder(dto.social, "social")
        return SessionPatch(
            snapshotVersion = dto.snapshotVersion,
            spirit = dto.spirit?.let(RoomSpiritMapper::toDomain),
            preferences = dto.preferences?.let(MemoryFeedSettingsMapper::toDomain),
            room = dto.room?.let(RoomSpiritMapper::toDomain),
            memoriesUpsert = dto.memoriesUpsert.map(MemoryFeedSettingsMapper::toDomain),
            memoryTombstones = dto.memoryTombstones.map(MemoryFeedSettingsMapper::toDomain),
            postcardsUpsert = dto.postcardsUpsert.map {
                com.kelin.app.domain.model.PostcardSummary(
                    id = UUID.fromString(it.id),
                    text = it.text,
                    createdAt = it.createdAt,
                )
            },
            pact = dto.pact?.let(PactMapper::toDomain),
        )
    }

    private fun toDomain(dto: MutationResourceDto): MutationResource {
        require(dto.version >= 1) { "resource version" }
        return MutationResource(
            type = dto.type,
            id = UUID.fromString(dto.id),
            version = dto.version,
        )
    }

    private fun toDomain(dto: MutationEventDto): MutationEvent =
        MutationEvent(
            id = UUID.fromString(dto.id),
            type = dto.type,
            occurredAt = dto.occurredAt,
        )

    private fun requireNullPlaceholder(
        value: kotlinx.serialization.json.JsonElement?,
        field: String,
    ) {
        if (value != null && value !is JsonNull) {
            error("$field must be null in current V1 public patch")
        }
    }
}
