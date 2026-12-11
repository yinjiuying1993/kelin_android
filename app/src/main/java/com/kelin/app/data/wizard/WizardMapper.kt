package com.kelin.app.data.wizard

import com.kelin.app.data.network.dto.WizardCalendarDto
import com.kelin.app.data.network.dto.WizardDivinationDto
import com.kelin.app.data.network.dto.WizardGenderDto
import com.kelin.app.data.network.dto.WizardGradeDto
import com.kelin.app.data.network.dto.WizardPeachDetailDto
import com.kelin.app.data.network.dto.WizardPeachDto
import com.kelin.app.data.network.dto.WizardPillarsDto
import com.kelin.app.data.network.dto.WizardReadingKindDto
import com.kelin.app.data.network.dto.WizardReadingPageDto
import com.kelin.app.data.network.dto.WizardTarotCardDto
import com.kelin.app.data.network.dto.WizardTarotDto
import com.kelin.app.data.network.dto.WizardTarotPositionDto
import com.kelin.app.data.network.dto.WizardZiweiDto
import com.kelin.app.domain.model.WizardBirthColumns
import com.kelin.app.domain.model.WizardDivinationReading
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.model.WizardPeachReading
import com.kelin.app.domain.model.WizardReadingListItem
import com.kelin.app.domain.model.WizardReadingPage
import com.kelin.app.domain.model.WizardTarotCardReading
import com.kelin.app.domain.model.WizardTarotReading
import com.kelin.app.domain.model.WizardZiweiReading
import com.kelin.app.domain.rules.WizardCalendar
import com.kelin.app.domain.rules.WizardGender
import java.util.UUID

object WizardMapper {
    fun peach(dto: WizardPeachDto, createdAt: String? = null): WizardPeachReading = WizardPeachReading(
        id = UUID.fromString(dto.id),
        columns = columns(dto.pillars),
        gender = gender(dto.gender),
        calendar = calendar(dto.calendar),
        leapMonth = dto.leapMonth,
        pattern = dto.pattern,
        dayMaster = dto.dayMaster,
        marriage = dto.marriage,
        wealth = dto.wealth,
        career = dto.career,
        createdAt = createdAt,
    )

    fun peach(dto: WizardPeachDetailDto): WizardPeachReading = peach(
        WizardPeachDto(
            id = dto.id,
            pillars = dto.pillars,
            gender = dto.gender,
            calendar = dto.calendar,
            leapMonth = dto.leapMonth,
            pattern = dto.pattern,
            dayMaster = dto.dayMaster,
            marriage = dto.marriage,
            wealth = dto.wealth,
            career = dto.career,
        ),
        createdAt = dto.createdAt,
    )

    fun ziwei(dto: WizardZiweiDto, createdAt: String? = null): WizardZiweiReading = WizardZiweiReading(
        id = UUID.fromString(dto.id),
        columns = columns(dto.pillars),
        gender = gender(dto.gender),
        calendar = calendar(dto.calendar),
        leapMonth = dto.leapMonth,
        marriage = dto.marriage,
        career = dto.career,
        wealth = dto.wealth,
        createdAt = createdAt,
    )

    fun divination(dto: WizardDivinationDto, createdAt: String? = null): WizardDivinationReading =
        WizardDivinationReading(
            id = UUID.fromString(dto.id),
            upper = dto.upper,
            lower = dto.lower,
            movingLine = dto.movingLine,
            primaryName = dto.primaryName,
            changedName = dto.changedName,
            question = dto.question,
            grade = grade(dto.grade),
            verse = dto.verse,
            answer = dto.answer,
            createdAt = createdAt,
        )

    fun tarot(dto: WizardTarotDto, createdAt: String? = null): WizardTarotReading = WizardTarotReading(
        id = UUID.fromString(dto.id),
        question = dto.question,
        cards = dto.cards.map(::card),
        past = dto.past,
        present = dto.present,
        future = dto.future,
        createdAt = createdAt,
    )

    fun page(dto: WizardReadingPageDto, kind: WizardReadingKindDto): WizardReadingPage {
        val wanted = kind(kind)
        return WizardReadingPage(
            items = dto.items.filter { kind(it.kind) == wanted }.map { item ->
                WizardReadingListItem(
                    id = UUID.fromString(item.id),
                    kind = wanted,
                    createdAt = item.createdAt,
                    summary = item.summary,
                )
            },
            nextCursor = dto.nextCursor,
            hasMore = dto.hasMore,
        )
    }

    private fun columns(dto: WizardPillarsDto): WizardBirthColumns = WizardBirthColumns(
        year = dto.year,
        month = dto.month,
        day = dto.day,
        hour = dto.hour,
    )

    private fun gender(dto: WizardGenderDto): WizardGender = when (dto) {
        WizardGenderDto.MALE -> WizardGender.MALE
        WizardGenderDto.FEMALE -> WizardGender.FEMALE
    }

    private fun calendar(dto: WizardCalendarDto): WizardCalendar = when (dto) {
        WizardCalendarDto.SOLAR -> WizardCalendar.SOLAR
        WizardCalendarDto.LUNAR -> WizardCalendar.LUNAR
    }

    private fun grade(dto: WizardGradeDto): String = when (dto) {
        WizardGradeDto.TOP -> "上上签"
        WizardGradeDto.HIGH -> "上吉签"
        WizardGradeDto.MIDDLE_HIGH -> "中吉签"
        WizardGradeDto.MIDDLE -> "中平签"
        WizardGradeDto.MIDDLE_LOW -> "中下签"
        WizardGradeDto.LOW -> "下下签"
    }

    private fun card(dto: WizardTarotCardDto): WizardTarotCardReading = WizardTarotCardReading(
        positionTitle = when (dto.position) {
            WizardTarotPositionDto.PAST -> "过去"
            WizardTarotPositionDto.PRESENT -> "现在"
            WizardTarotPositionDto.FUTURE -> "未来"
        },
        name = dto.name,
        reversed = dto.reversed,
    )

    private fun kind(dto: WizardReadingKindDto): WizardKind = when (dto) {
        WizardReadingKindDto.PEACH_BLOSSOM -> WizardKind.PEACH
        WizardReadingKindDto.ZIWEI -> WizardKind.ZIWEI
        WizardReadingKindDto.DIVINATION -> WizardKind.DIVINATION
        WizardReadingKindDto.TAROT -> WizardKind.TAROT
    }
}
