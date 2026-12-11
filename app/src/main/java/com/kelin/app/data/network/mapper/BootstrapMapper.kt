package com.kelin.app.data.network.mapper

import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.dto.PostcardSummaryDto
import com.kelin.app.domain.model.BootstrapSnapshot
import com.kelin.app.domain.model.PostcardSummary
import java.util.UUID

object BootstrapMapper {
    fun toDomain(envelope: ApiEnvelopeDto<BootstrapSnapshotDto>): BootstrapSnapshot {
        require(envelope.ok) { "bootstrap envelope ok must be true" }
        val data = requireNotNull(envelope.data) { "bootstrap data required when ok=true" }
        return toDomain(
            dto = data,
            serverTime = envelope.serverTime,
            requestId = envelope.requestId,
        )
    }

    fun toDomain(
        dto: BootstrapSnapshotDto,
        serverTime: String,
        requestId: String,
    ): BootstrapSnapshot {
        require(dto.schemaVersion == 2) { "schema_version must be 2" }
        require(dto.apiVersion == "v1") { "api_version must be v1" }
        require(dto.snapshotVersion >= 0) { "snapshot_version must be >= 0" }

        when {
            dto.spirit == null && dto.room != null ->
                error("room must be null when spirit is null")
            dto.spirit != null && dto.room == null ->
                error("room is required when spirit is present")
        }

        return BootstrapSnapshot(
            schemaVersion = dto.schemaVersion,
            snapshotVersion = dto.snapshotVersion,
            apiVersion = dto.apiVersion,
            spirit = dto.spirit?.let(RoomSpiritMapper::toDomain),
            room = dto.room?.let(RoomSpiritMapper::toDomain),
            latestMemories = dto.latestMemories.map(MemoryFeedSettingsMapper::toDomain),
            unreadPostcards = dto.unreadPostcards.map(::toDomain),
            quotas = dto.quotas.map(MemoryFeedSettingsMapper::toDomain),
            featureFlags = MemoryFeedSettingsMapper.toDomain(dto.featureFlags),
            serverTime = serverTime,
            requestId = requestId,
        )
    }

    private fun toDomain(dto: PostcardSummaryDto): PostcardSummary =
        PostcardSummary(
            id = UUID.fromString(dto.id),
            text = dto.text,
            createdAt = dto.createdAt,
        )
}
