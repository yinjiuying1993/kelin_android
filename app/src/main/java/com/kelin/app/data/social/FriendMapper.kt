package com.kelin.app.data.social

import com.kelin.app.data.network.dto.AddFriendResultDto
import com.kelin.app.data.network.dto.FriendPageDto
import com.kelin.app.data.network.dto.FriendPublicDto
import com.kelin.app.data.network.dto.PublicSpiritProfileDto
import com.kelin.app.data.network.mapper.MemoryFeedSettingsMapper
import com.kelin.app.domain.model.Friend
import com.kelin.app.domain.model.FriendAddResult
import com.kelin.app.domain.model.FriendPage
import com.kelin.app.domain.model.PresenceStatus
import com.kelin.app.domain.model.PublicSpiritProfile
import com.kelin.app.domain.model.SessionPatch
import com.kelin.app.domain.model.SpiritStage
import kotlinx.serialization.json.JsonNull
import java.util.UUID

object FriendMapper {
    fun toDomain(dto: FriendPageDto): FriendPage {
        require(dto.hasMore == (dto.nextCursor != null)) {
            "friend page cursor must match has_more"
        }
        return FriendPage(
            items = dto.items.map(::toDomain),
            nextCursor = dto.nextCursor,
            hasMore = dto.hasMore,
            snapshotAt = dto.snapshotAt,
        )
    }

    fun toDomain(dto: FriendPublicDto): Friend =
        Friend(
            friendId = UUID.fromString(dto.friendId),
            spirit = toDomain(dto.spirit),
            createdAt = dto.createdAt,
        )

    fun toDomain(
        result: AddFriendResultDto,
        serverTime: String? = null,
    ): FriendAddResult {
        val patchDto = result.patch
        requireNull(patchDto.spirit, "spirit")
        requireNull(patchDto.preferences, "preferences")
        requireNull(patchDto.room, "room")
        requireNull(patchDto.report, "report")
        require(patchDto.memoriesUpsert.isEmpty()) { "add friend must not upsert memories" }
        require(patchDto.memoryTombstones.isEmpty()) { "add friend must not tombstone memories" }
        require(patchDto.postcardsUpsert.isEmpty()) { "add friend must not upsert postcards in A8-T01" }
        val social = requireNotNull(patchDto.social) { "add friend must patch social" }
        val friend = toDomain(result.resource)
        val upserted = social.friendsUpsert.map(::toDomain)
        require(upserted.any { it.friendId == friend.friendId }) {
            "add friend must upsert the created edge"
        }
        val patch = SessionPatch(
            snapshotVersion = patchDto.snapshotVersion,
            quotas = result.quotas.map(MemoryFeedSettingsMapper::toDomain),
            events = result.events.map { event ->
                com.kelin.app.domain.model.MutationEvent(
                    id = UUID.fromString(event.id),
                    type = event.type,
                    occurredAt = event.occurredAt,
                )
            },
            serverTime = serverTime,
        )
        require(patch.snapshotVersion >= 1)
        return FriendAddResult(friend = friend, patch = patch, upserted = upserted)
    }

    private fun toDomain(dto: PublicSpiritProfileDto): PublicSpiritProfile =
        PublicSpiritProfile(
            id = UUID.fromString(dto.id),
            title = dto.title,
            stage = stage(dto.stage),
            publicMarks = dto.publicMarks,
            status = status(dto.status),
        )

    private fun stage(raw: String): SpiritStage = when (raw) {
        "whelp" -> SpiritStage.WHELP
        "formed" -> SpiritStage.FORMED
        "awake" -> SpiritStage.AWAKE
        else -> error("unknown public stage: $raw")
    }

    private fun status(raw: String): PresenceStatus = when (raw) {
        "home" -> PresenceStatus.HOME
        "away" -> PresenceStatus.AWAY
        else -> error("unknown public status: $raw")
    }

    private fun requireNull(
        value: kotlinx.serialization.json.JsonElement?,
        field: String,
    ) {
        if (value != null && value !is JsonNull) {
            error("add friend patch.$field must stay null")
        }
    }
}
