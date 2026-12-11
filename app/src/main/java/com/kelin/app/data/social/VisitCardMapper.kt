package com.kelin.app.data.social

import com.kelin.app.data.network.dto.VisitCardPeerDto
import com.kelin.app.data.network.dto.VisitCardReadResultDto
import com.kelin.app.data.network.dto.VisitCardReplyDto
import com.kelin.app.data.network.dto.VisitCardReplyResultDto
import com.kelin.app.data.network.dto.VisitCardSealedDto
import com.kelin.app.data.network.dto.VisitFootprintDto
import com.kelin.app.data.network.dto.VisitFootprintPageDto
import com.kelin.app.domain.model.SpiritStage
import com.kelin.app.domain.model.VisitCardDetail
import com.kelin.app.domain.model.VisitCardKind
import com.kelin.app.domain.model.VisitCardPage
import com.kelin.app.domain.model.VisitCardPeer
import com.kelin.app.domain.model.VisitCardReply
import com.kelin.app.domain.model.VisitCardReplyStatus
import com.kelin.app.domain.model.VisitCardRow
import java.util.UUID

object VisitCardMapper {
    fun toDomain(dto: VisitFootprintPageDto): VisitCardPage {
        require(dto.hasMore == (dto.nextCursor != null)) {
            "visit card page cursor must match has_more"
        }
        return VisitCardPage(
            items = dto.items.map(::toDomain),
            nextCursor = dto.nextCursor,
            hasMore = dto.hasMore,
        )
    }

    fun toDomain(dto: VisitFootprintDto): VisitCardRow =
        VisitCardRow(
            id = UUID.fromString(dto.id),
            kind = kind(dto.kind),
            official = dto.official,
            unread = dto.unread,
            occurredAt = dto.occurredAt,
            peer = peer(dto.peer),
            isDefault = dto.isDefault,
            body = dto.body,
            voiceSeconds = dto.voiceSeconds,
            voiceTitle = dto.voiceTitle,
            voiceUrl = dto.voiceUrl,
            imageTitle = dto.imageTitle,
            imageCaption = dto.imageCaption,
            imageUrl = dto.imageUrl,
            replyTitle = dto.replyTitle,
            replyStatus = dto.replyStatus?.let(::replyStatus),
        )

    fun toDomain(dto: VisitCardSealedDto): VisitCardDetail {
        require(dto.status == "sealed" || dto.status == "delivered") {
            "visit card status"
        }
        val row = VisitCardRow(
            id = UUID.fromString(dto.id),
            kind = kind(dto.kind),
            official = dto.official,
            unread = dto.unread,
            occurredAt = dto.occurredAt,
            peer = peer(dto.peer),
            isDefault = dto.isDefault,
            body = dto.body,
            voiceSeconds = dto.voiceSeconds,
            voiceTitle = dto.voiceTitle,
            voiceUrl = dto.voiceUrl,
            imageTitle = dto.imageTitle,
            imageCaption = dto.imageCaption,
            imageUrl = dto.imageUrl,
            replyTitle = dto.replyTitle,
            replyStatus = dto.replyStatus?.let(::replyStatus),
        )
        return VisitCardDetail(row = row, reply = dto.reply?.let(::toDomain))
    }

    fun toDomain(dto: VisitCardReplyDto): VisitCardReply =
        VisitCardReply(
            id = UUID.fromString(dto.id),
            status = replyStatus(dto.status),
            body = dto.body,
            replyTitle = dto.replyTitle,
            clientId = UUID.fromString(dto.clientId),
        )

    fun toDomain(dto: VisitCardReplyResultDto): VisitCardReply {
        require(dto.replyStatus == dto.status) { "reply_status must match status" }
        return toDomain(
            VisitCardReplyDto(
                id = dto.id,
                status = dto.status,
                body = dto.body,
                voiceSeconds = dto.voiceSeconds,
                voiceTitle = dto.voiceTitle,
                voiceUrl = dto.voiceUrl,
                imageTitle = dto.imageTitle,
                imageCaption = dto.imageCaption,
                imageUrl = dto.imageUrl,
                replyTitle = dto.replyTitle,
                clientId = dto.clientId,
            ),
        )
    }

    fun isRead(dto: VisitCardReadResultDto): Boolean {
        require(!dto.unread) { "mark read must return unread=false" }
        return false
    }

    private fun peer(dto: VisitCardPeerDto): VisitCardPeer =
        VisitCardPeer(title = dto.title, stage = stage(dto.stage))

    private fun stage(raw: String): SpiritStage = when (raw) {
        "whelp" -> SpiritStage.WHELP
        "formed" -> SpiritStage.FORMED
        "awake" -> SpiritStage.AWAKE
        else -> error("unknown visit card stage: $raw")
    }

    private fun kind(raw: String): VisitCardKind = when (raw) {
        "visit" -> VisitCardKind.VISIT
        "late" -> VisitCardKind.LATE
        else -> error("unknown visit card kind: $raw")
    }

    private fun replyStatus(raw: String): VisitCardReplyStatus = when (raw) {
        "open" -> VisitCardReplyStatus.OPEN
        "returned" -> VisitCardReplyStatus.RETURNED
        "late" -> VisitCardReplyStatus.LATE
        else -> error("unknown reply status: $raw")
    }
}
