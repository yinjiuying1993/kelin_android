package com.kelin.app.domain.model

import com.kelin.app.domain.rules.WizardCalendar
import com.kelin.app.domain.rules.WizardGender
import java.util.UUID

data class WizardBirthColumns(
    val year: String,
    val month: String,
    val day: String,
    val hour: String,
)

data class WizardPeachReading(
    val id: UUID,
    val columns: WizardBirthColumns,
    val gender: WizardGender,
    val calendar: WizardCalendar,
    val leapMonth: Boolean,
    val pattern: String,
    val dayMaster: String,
    val marriage: String,
    val wealth: String,
    val career: String,
    val createdAt: String? = null,
)

data class WizardZiweiReading(
    val id: UUID,
    val columns: WizardBirthColumns,
    val gender: WizardGender,
    val calendar: WizardCalendar,
    val leapMonth: Boolean,
    val marriage: String,
    val career: String,
    val wealth: String,
    val createdAt: String? = null,
)

data class WizardDivinationReading(
    val id: UUID,
    val upper: Int,
    val lower: Int,
    val movingLine: Int,
    val primaryName: String,
    val changedName: String,
    val question: String,
    val grade: String,
    val verse: String,
    val answer: String,
    val createdAt: String? = null,
)

data class WizardTarotCardReading(
    val positionTitle: String,
    val name: String,
    val reversed: Boolean,
)

data class WizardTarotReading(
    val id: UUID,
    val question: String,
    val cards: List<WizardTarotCardReading>,
    val past: String,
    val present: String,
    val future: String,
    val createdAt: String? = null,
)

data class WizardReadingListItem(
    val id: UUID,
    val kind: WizardKind,
    val createdAt: String,
    val summary: String,
)

data class WizardReadingPage(
    val items: List<WizardReadingListItem>,
    val nextCursor: String?,
    val hasMore: Boolean,
)
