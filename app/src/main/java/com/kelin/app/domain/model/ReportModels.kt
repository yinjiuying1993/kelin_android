package com.kelin.app.domain.model

import java.util.UUID

enum class ReportStatus {
    LOCKED,
    GENERATING,
    PARTIAL,
    READY,
    FAILED,
}

data class ReportEligibility(
    val isEligible: Boolean,
    val eligibleAt: String,
    val daysRemaining: Int,
    val requiredDialogueRounds: Int,
    val completedDialogueRounds: Int,
    val dialogueRoundsRemaining: Int,
)

data class ReportSpiritFace(
    val id: UUID,
    val name: String,
    val stage: SpiritStage,
    val publicLayers: List<String>,
)

data class ReportTrait(
    val dimension: String,
    val value: Int,
)

data class ReportMemory(
    val id: UUID,
    val unavailable: Boolean,
    val type: String?,
    val summary: String?,
)

data class ReportCard(
    val title: String,
    val spirit: ReportSpiritFace,
    val weather: String,
    val topTraits: List<ReportTrait>,
    val topMemories: List<ReportMemory>,
    val marks: List<String>,
    val invite: String,
    val rules: String,
    val version: Int,
    val line: String?,
)

/** Draft GET /report body. S8 SHA is not locked. */
data class ReportSnapshot(
    val status: ReportStatus,
    val reportId: UUID?,
    val eligibility: ReportEligibility,
    val card: ReportCard?,
)
