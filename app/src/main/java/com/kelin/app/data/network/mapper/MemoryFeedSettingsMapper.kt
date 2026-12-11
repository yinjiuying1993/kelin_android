package com.kelin.app.data.network.mapper

import com.kelin.app.data.network.dto.FeatureFlagsDto
import com.kelin.app.data.network.dto.FeedKindDto
import com.kelin.app.data.network.dto.FeedResourceDto
import com.kelin.app.data.network.dto.FeedResourceStatusDto
import com.kelin.app.data.network.dto.MemoryFilterDto
import com.kelin.app.data.network.dto.MemoryPageDto
import com.kelin.app.data.network.dto.MemoryPublicDto
import com.kelin.app.data.network.dto.MemoryStatusDto
import com.kelin.app.data.network.dto.MemoryTombstoneDto
import com.kelin.app.data.network.dto.MemoryTypeDto
import com.kelin.app.data.network.dto.PromiseStatusDto
import com.kelin.app.data.network.dto.QuotaUsageDto
import com.kelin.app.data.network.dto.RecallMethodDto
import com.kelin.app.data.network.dto.RecallResourceDto
import com.kelin.app.data.network.dto.UserPreferencesPublicDto
import com.kelin.app.domain.model.FeatureFlags
import com.kelin.app.domain.model.FeedKind
import com.kelin.app.domain.model.FeedResource
import com.kelin.app.domain.model.FeedResourceStatus
import com.kelin.app.domain.model.MemoryFilter
import com.kelin.app.domain.model.MemoryPage
import com.kelin.app.domain.model.MemoryPublic
import com.kelin.app.domain.model.MemoryStatus
import com.kelin.app.domain.model.MemoryTombstone
import com.kelin.app.domain.model.MemoryType
import com.kelin.app.domain.model.PromiseStatus
import com.kelin.app.domain.model.QuotaUsage
import com.kelin.app.domain.model.RecallMethod
import com.kelin.app.domain.model.RecallResource
import com.kelin.app.domain.model.UserPreferences
import java.util.UUID

object MemoryFeedSettingsMapper {
    fun toDomain(dto: MemoryPublicDto): MemoryPublic {
        require(dto.summary.length in 1..500) { "memory summary length" }
        require(dto.salience in 0..100) { "memory salience" }
        require(dto.confidence in 0.0..1.0) { "memory confidence" }
        require(dto.version >= 1) { "memory version" }
        require(dto.status != MemoryStatusDto.DELETED) {
            "deleted memories must not appear in page items"
        }
        return MemoryPublic(
            id = UUID.fromString(dto.id),
            type = dto.type.toDomain(),
            summary = dto.summary,
            tags = dto.tags,
            salience = dto.salience,
            confidence = dto.confidence,
            status = dto.status.toDomain(),
            version = dto.version,
            createdAt = dto.createdAt,
        )
    }

    fun toDomain(dto: MemoryTombstoneDto): MemoryTombstone =
        MemoryTombstone(
            id = UUID.fromString(dto.id),
            deletedAt = dto.deletedAt,
        )

    fun toDomain(dto: MemoryPageDto): MemoryPage {
        if (dto.hasMore) {
            require(!dto.nextCursor.isNullOrBlank()) {
                "next_cursor required when has_more"
            }
        } else {
            require(dto.nextCursor == null) { "next_cursor must be null on last page" }
        }
        return MemoryPage(
            items = dto.items.map(::toDomain),
            tombstones = dto.tombstones.map(::toDomain),
            nextCursor = dto.nextCursor,
            hasMore = dto.hasMore,
            snapshotAt = dto.snapshotAt,
        )
    }

    fun toDomain(dto: FeedResourceDto): FeedResource {
        require(dto.type == "feed") { "feed resource type" }
        require(dto.version >= 1) { "feed version" }
        return FeedResource(
            id = UUID.fromString(dto.id),
            version = dto.version,
            kind = dto.kind.toDomain(),
            status = dto.status.toDomain(),
            promiseStatus = dto.promiseStatus?.toDomain(),
        )
    }

    fun toDomain(dto: RecallResourceDto): RecallResource {
        require(dto.type == "recall") { "recall resource type" }
        require(dto.version >= 1) { "recall version" }
        return RecallResource(
            id = UUID.fromString(dto.id),
            version = dto.version,
            method = dto.method.toDomain(),
        )
    }

    fun toDomain(dto: QuotaUsageDto): QuotaUsage {
        require(dto.used >= 0 && dto.limit >= 0) { "quota bounds" }
        return QuotaUsage(
            capability = dto.capability,
            used = dto.used,
            limit = dto.limit,
            resetAt = dto.resetAt,
        )
    }

    fun toDomain(dto: UserPreferencesPublicDto): UserPreferences =
        UserPreferences(
            ttsOn = dto.ttsOn,
            visitOn = dto.visitOn,
            timezone = dto.timezone,
            defaultCity = dto.defaultCity,
            locationWeatherOn = dto.locationWeatherOn,
            remoteSearchOn = dto.remoteSearchOn,
        )

    fun toDomain(dto: FeatureFlagsDto): FeatureFlags =
        FeatureFlags(remoteSearch = dto.remoteSearch)

    fun queryValue(filter: MemoryFilter): String = when (filter) {
        MemoryFilter.ALL -> "all"
        MemoryFilter.PREFERENCE -> "preference"
        MemoryFilter.KNOWLEDGE -> "knowledge"
        MemoryFilter.EMOTION -> "emotion"
        MemoryFilter.RELATIONSHIP -> "relationship"
    }

    fun toDomain(dto: MemoryFilterDto): MemoryFilter = when (dto) {
        MemoryFilterDto.ALL -> MemoryFilter.ALL
        MemoryFilterDto.PREFERENCE -> MemoryFilter.PREFERENCE
        MemoryFilterDto.KNOWLEDGE -> MemoryFilter.KNOWLEDGE
        MemoryFilterDto.EMOTION -> MemoryFilter.EMOTION
        MemoryFilterDto.RELATIONSHIP -> MemoryFilter.RELATIONSHIP
    }

    private fun MemoryTypeDto.toDomain(): MemoryType = when (this) {
        MemoryTypeDto.PREFERENCE -> MemoryType.PREFERENCE
        MemoryTypeDto.KNOWLEDGE -> MemoryType.KNOWLEDGE
        MemoryTypeDto.EMOTION -> MemoryType.EMOTION
        MemoryTypeDto.RELATIONSHIP -> MemoryType.RELATIONSHIP
    }

    private fun MemoryStatusDto.toDomain(): MemoryStatus = when (this) {
        MemoryStatusDto.ACTIVE -> MemoryStatus.ACTIVE
        MemoryStatusDto.SEALED -> MemoryStatus.SEALED
        MemoryStatusDto.DELETED -> MemoryStatus.DELETED
    }

    private fun FeedKindDto.toDomain(): FeedKind = when (this) {
        FeedKindDto.FOOD -> FeedKind.FOOD
        FeedKindDto.KNOWLEDGE -> FeedKind.KNOWLEDGE
        FeedKindDto.EMOTION -> FeedKind.EMOTION
        FeedKindDto.PROMISE -> FeedKind.PROMISE
    }

    private fun FeedResourceStatusDto.toDomain(): FeedResourceStatus = when (this) {
        FeedResourceStatusDto.ACCEPTED -> FeedResourceStatus.ACCEPTED
        FeedResourceStatusDto.CANCELLED -> FeedResourceStatus.CANCELLED
    }

    private fun PromiseStatusDto.toDomain(): PromiseStatus = when (this) {
        PromiseStatusDto.ACTIVE -> PromiseStatus.ACTIVE
        PromiseStatusDto.COMPLETED -> PromiseStatus.COMPLETED
        PromiseStatusDto.CANCELLED -> PromiseStatus.CANCELLED
    }

    private fun RecallMethodDto.toDomain(): RecallMethod = when (this) {
        RecallMethodDto.FOOD -> RecallMethod.FOOD
    }
}
