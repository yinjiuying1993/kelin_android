package com.kelin.app.data.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Wizard wire types from `4_server/app/schemas/wizard.py` and the current success fixtures.
 * Unknown keys fail. The phone does not invent pillars, hexagrams, or cards.
 */
@Serializable
enum class WizardCalendarDto {
    @SerialName("solar") SOLAR,
    @SerialName("lunar") LUNAR,
}

@Serializable
enum class WizardGenderDto {
    @SerialName("male") MALE,
    @SerialName("female") FEMALE,
}

@Serializable
enum class WizardReadingKindDto {
    @SerialName("peach_blossom") PEACH_BLOSSOM,
    @SerialName("ziwei") ZIWEI,
    @SerialName("divination") DIVINATION,
    @SerialName("tarot") TAROT,
}

@Serializable
enum class WizardGradeDto {
    @SerialName("上上签") TOP,
    @SerialName("上吉签") HIGH,
    @SerialName("中吉签") MIDDLE_HIGH,
    @SerialName("中平签") MIDDLE,
    @SerialName("中下签") MIDDLE_LOW,
    @SerialName("下下签") LOW,
}

@Serializable
enum class WizardTarotPositionDto {
    @SerialName("past") PAST,
    @SerialName("present") PRESENT,
    @SerialName("future") FUTURE,
}

@Serializable
data class WizardBirthRequestDto(
    @SerialName("client_id") val clientId: String,
    val calendar: WizardCalendarDto,
    val year: Int,
    val month: Int,
    val day: Int,
    val hour: Int,
    @SerialName("leap_month") val leapMonth: Boolean,
    val gender: WizardGenderDto,
)

@Serializable
data class WizardDivinationRequestDto(
    @SerialName("client_id") val clientId: String,
    val numbers: List<Int>,
    val question: String,
)

@Serializable
data class WizardTarotRequestDto(
    @SerialName("client_id") val clientId: String,
    val question: String,
)

@Serializable
data class WizardPillarsDto(
    val year: String,
    val month: String,
    val day: String,
    val hour: String,
)

@Serializable
data class WizardPeachDto(
    val id: String,
    val pillars: WizardPillarsDto,
    val gender: WizardGenderDto,
    val calendar: WizardCalendarDto,
    @SerialName("leap_month") val leapMonth: Boolean,
    val pattern: String,
    @SerialName("day_master") val dayMaster: String,
    val marriage: String,
    val wealth: String,
    val career: String,
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class WizardZiweiDto(
    val id: String,
    val pillars: WizardPillarsDto,
    val gender: WizardGenderDto,
    val calendar: WizardCalendarDto,
    @SerialName("leap_month") val leapMonth: Boolean,
    val marriage: String,
    val career: String,
    val wealth: String,
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class WizardDivinationDto(
    val id: String,
    val upper: Int,
    val lower: Int,
    @SerialName("moving_line") val movingLine: Int,
    @SerialName("primary_name") val primaryName: String,
    @SerialName("changed_name") val changedName: String,
    val question: String,
    val grade: WizardGradeDto,
    val verse: String,
    val answer: String,
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class WizardTarotCardDto(
    val position: WizardTarotPositionDto,
    val name: String,
    val reversed: Boolean,
)

@Serializable
data class WizardTarotDto(
    val id: String,
    val question: String,
    val cards: List<WizardTarotCardDto>,
    val past: String,
    val present: String,
    val future: String,
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class WizardPeachDetailDto(
    val id: String,
    val pillars: WizardPillarsDto,
    val gender: WizardGenderDto,
    val calendar: WizardCalendarDto,
    @SerialName("leap_month") val leapMonth: Boolean,
    val pattern: String,
    @SerialName("day_master") val dayMaster: String,
    val marriage: String,
    val wealth: String,
    val career: String,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class WizardReadingSummaryDto(
    val id: String,
    val kind: WizardReadingKindDto,
    @SerialName("created_at") val createdAt: String,
    val summary: String,
)

@Serializable
data class WizardReadingPageDto(
    val items: List<WizardReadingSummaryDto>,
    @SerialName("next_cursor") val nextCursor: String? = null,
    @SerialName("has_more") val hasMore: Boolean,
)
