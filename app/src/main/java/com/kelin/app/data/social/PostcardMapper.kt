package com.kelin.app.data.social

import com.kelin.app.data.network.dto.NpcProfileDto
import com.kelin.app.data.network.dto.PostcardPageDto
import com.kelin.app.data.network.dto.PostcardPublicDto
import com.kelin.app.data.network.dto.PostcardReadResultDto
import com.kelin.app.data.network.dto.PublicSpiritProfileDto
import com.kelin.app.data.network.dto.VisitContextDto
import com.kelin.app.data.network.dto.VisitPublicDto
import com.kelin.app.data.network.mapper.MemoryFeedSettingsMapper
import com.kelin.app.domain.model.MutationEvent
import com.kelin.app.domain.model.NpcProfile
import com.kelin.app.domain.model.Postcard
import com.kelin.app.domain.model.PostcardPage
import com.kelin.app.domain.model.PostcardReadResult
import com.kelin.app.domain.model.PostcardSummary
import com.kelin.app.domain.model.PresenceStatus
import com.kelin.app.domain.model.PublicSpiritProfile
import com.kelin.app.domain.model.SessionPatch
import com.kelin.app.domain.model.SpiritStage
import com.kelin.app.domain.model.VisitContext
import com.kelin.app.domain.model.VisitPublic
import java.util.UUID

object PostcardMapper {
    fun toDomain(dto: PostcardPageDto): PostcardPage {
        require(dto.hasMore == (dto.nextCursor != null)) {
            "postcard page cursor must match has_more"
        }
        return PostcardPage(
            items = dto.items.map(::toDomain),
            nextCursor = dto.nextCursor,
            hasMore = dto.hasMore,
            snapshotAt = dto.snapshotAt,
        )
    }

    fun toDomain(dto: PostcardPublicDto): Postcard {
        require((dto.sender == null) != (dto.npc == null)) {
            "PostcardPublic must have exactly one of sender or npc"
        }
        return Postcard(
            id = UUID.fromString(dto.id),
            visitId = UUID.fromString(dto.visitId),
            sender = dto.sender?.let(::toDomain),
            npc = dto.npc?.let(::toDomain),
            text = dto.text,
            readAt = dto.readAt,
            createdAt = dto.createdAt,
            visit = toDomain(dto.visit),
        )
    }

    fun toDomain(
        dto: PostcardReadResultDto,
        serverTime: String? = null,
    ): PostcardReadResult {
        require(dto.patch.snapshotVersion >= 1) { "snapshot_version must be >= 1" }
        val upserted = dto.patch.postcardsUpsert.map(::toDomain)
        val patch = SessionPatch(
            snapshotVersion = dto.patch.snapshotVersion,
            postcardsUpsert = upserted.map {
                PostcardSummary(
                    id = it.id,
                    text = it.text,
                    createdAt = it.createdAt,
                )
            },
            quotas = dto.quotas.map(MemoryFeedSettingsMapper::toDomain),
            events = dto.events.map { event ->
                MutationEvent(
                    id = UUID.fromString(event.id),
                    type = event.type,
                    occurredAt = event.occurredAt,
                )
            },
            serverTime = serverTime,
        )
        return PostcardReadResult(
            postcardId = UUID.fromString(dto.resource.id),
            readAt = dto.resource.readAt,
            patch = patch,
            upsertedPostcards = upserted,
        )
    }

    private fun toDomain(dto: VisitPublicDto): VisitPublic {
        require((dto.host == null) != (dto.npc == null)) {
            "VisitPublic must have exactly one of host or npc"
        }
        return VisitPublic(
            id = UUID.fromString(dto.id),
            planId = UUID.fromString(dto.planId),
            destinationIndex = dto.destinationIndex,
            status = dto.status,
            host = dto.host?.let(::toDomain),
            npc = dto.npc?.let(::toDomain),
            publicContext = toDomain(dto.publicContext),
        )
    }

    private fun toDomain(dto: VisitContextDto): VisitContext =
        VisitContext(
            title = dto.title,
            stage = stage(dto.stage),
            weather = dto.weather,
            publicMarks = dto.publicMarks,
        )

    private fun toDomain(dto: PublicSpiritProfileDto): PublicSpiritProfile =
        PublicSpiritProfile(
            id = UUID.fromString(dto.id),
            title = dto.title,
            stage = stage(dto.stage),
            publicMarks = dto.publicMarks,
            status = status(dto.status),
        )

    private fun toDomain(dto: NpcProfileDto): NpcProfile =
        NpcProfile(
            npcId = dto.npcId,
            title = dto.title,
            publicMarks = dto.publicMarks,
        )

    private fun stage(raw: String): SpiritStage = when (raw) {
        "whelp" -> SpiritStage.WHELP
        "formed" -> SpiritStage.FORMED
        "awake" -> SpiritStage.AWAKE
        else -> error("unknown postcard stage: $raw")
    }

    private fun status(raw: String): PresenceStatus = when (raw) {
        "home" -> PresenceStatus.HOME
        "away" -> PresenceStatus.AWAY
        else -> error("unknown postcard status: $raw")
    }
}
