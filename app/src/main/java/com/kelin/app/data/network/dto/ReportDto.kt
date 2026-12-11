package com.kelin.app.data.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ReportEligibilityDto(
    @SerialName("is_eligible") val isEligible: Boolean,
    @SerialName("eligible_at") val eligibleAt: String,
    @SerialName("days_remaining") val daysRemaining: Int,
    @SerialName("required_dialogue_rounds") val requiredDialogueRounds: Int,
    @SerialName("completed_dialogue_rounds") val completedDialogueRounds: Int,
    @SerialName("dialogue_rounds_remaining") val dialogueRoundsRemaining: Int,
)

@Serializable
data class ReportSpiritFaceDto(
    val id: String,
    val name: String,
    val stage: String,
    @SerialName("public_layers") val publicLayers: List<String> = emptyList(),
)

@Serializable
data class ReportTraitDto(
    val dimension: String,
    val value: Int,
)

@Serializable
data class ReportMemoryDto(
    val id: String,
    val unavailable: Boolean = false,
    val type: String? = null,
    val summary: String? = null,
)

@Serializable
data class ReportCardDto(
    val title: String,
    val spirit: ReportSpiritFaceDto,
    val weather: String,
    @SerialName("top_traits") val topTraits: List<ReportTraitDto> = emptyList(),
    @SerialName("top_memories") val topMemories: List<ReportMemoryDto> = emptyList(),
    val marks: List<String> = emptyList(),
    val invite: String,
    val rules: String,
    val version: Int,
    val line: String? = null,
)

@Serializable
data class ReportSnapshotDto(
    val status: String,
    @SerialName("report_id") val reportId: String? = null,
    val eligibility: ReportEligibilityDto,
    val card: ReportCardDto? = null,
)

@Serializable
data class ReportLineRequestDto(
    @SerialName("client_id") val clientId: String,
    @SerialName("expected_version") val expectedVersion: Int,
)
