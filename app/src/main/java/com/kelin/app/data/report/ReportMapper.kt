package com.kelin.app.data.report

import com.kelin.app.data.network.dto.ReportCardDto
import com.kelin.app.data.network.dto.ReportEligibilityDto
import com.kelin.app.data.network.dto.ReportMemoryDto
import com.kelin.app.data.network.dto.ReportSnapshotDto
import com.kelin.app.data.network.dto.ReportSpiritFaceDto
import com.kelin.app.data.network.dto.ReportTraitDto
import com.kelin.app.domain.model.ReportCard
import com.kelin.app.domain.model.ReportEligibility
import com.kelin.app.domain.model.ReportMemory
import com.kelin.app.domain.model.ReportSnapshot
import com.kelin.app.domain.model.ReportSpiritFace
import com.kelin.app.domain.model.ReportStatus
import com.kelin.app.domain.model.ReportTrait
import com.kelin.app.domain.model.SpiritStage
import java.util.UUID

object ReportMapper {
    private val traitDimensions = setOf(
        "closeness",
        "curiosity",
        "sharpness",
        "nocturnal",
        "stubborn",
    )

    fun toDomain(dto: ReportSnapshotDto): ReportSnapshot {
        val status = status(dto.status)
        val card = dto.card?.let(::toDomain)
        if (status == ReportStatus.LOCKED) {
            require(dto.reportId == null && card == null) { "locked report has no card" }
        }
        return ReportSnapshot(
            status = status,
            reportId = dto.reportId?.let(UUID::fromString),
            eligibility = toDomain(dto.eligibility),
            card = card,
        )
    }

    private fun toDomain(dto: ReportEligibilityDto): ReportEligibility {
        require(dto.daysRemaining >= 0)
        require(dto.requiredDialogueRounds >= 0)
        require(dto.completedDialogueRounds >= 0)
        require(dto.dialogueRoundsRemaining >= 0)
        return ReportEligibility(
            isEligible = dto.isEligible,
            eligibleAt = dto.eligibleAt,
            daysRemaining = dto.daysRemaining,
            requiredDialogueRounds = dto.requiredDialogueRounds,
            completedDialogueRounds = dto.completedDialogueRounds,
            dialogueRoundsRemaining = dto.dialogueRoundsRemaining,
        )
    }

    private fun toDomain(dto: ReportCardDto): ReportCard =
        ReportCard(
            title = dto.title,
            spirit = toDomain(dto.spirit),
            weather = dto.weather,
            topTraits = dto.topTraits.map(::toDomain),
            topMemories = dto.topMemories.map(::toDomain),
            marks = dto.marks,
            invite = dto.invite,
            rules = dto.rules,
            version = dto.version,
            line = dto.line,
        )

    private fun toDomain(dto: ReportSpiritFaceDto): ReportSpiritFace =
        ReportSpiritFace(
            id = UUID.fromString(dto.id),
            name = dto.name,
            stage = stage(dto.stage),
            publicLayers = dto.publicLayers,
        )

    private fun toDomain(dto: ReportTraitDto): ReportTrait {
        require(dto.dimension in traitDimensions) { "unknown report trait" }
        require(dto.value in 0..100) { "report trait value" }
        return ReportTrait(dimension = dto.dimension, value = dto.value)
    }

    private fun toDomain(dto: ReportMemoryDto): ReportMemory {
        if (dto.unavailable) {
            require(dto.summary == null && dto.type == null) {
                "unavailable report memory must not echo a body"
            }
        }
        return ReportMemory(
            id = UUID.fromString(dto.id),
            unavailable = dto.unavailable,
            type = dto.type,
            summary = dto.summary,
        )
    }

    private fun stage(raw: String): SpiritStage = when (raw) {
        "whelp" -> SpiritStage.WHELP
        "formed" -> SpiritStage.FORMED
        "awake" -> SpiritStage.AWAKE
        else -> error("unknown report stage: $raw")
    }

    private fun status(raw: String): ReportStatus = when (raw) {
        "locked" -> ReportStatus.LOCKED
        "generating" -> ReportStatus.GENERATING
        "partial" -> ReportStatus.PARTIAL
        "ready" -> ReportStatus.READY
        "failed" -> ReportStatus.FAILED
        else -> error("unknown report status: $raw")
    }
}
