package com.kelin.app.data.wizard

import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.dto.WizardBirthRequestDto
import com.kelin.app.data.network.dto.WizardCalendarDto
import com.kelin.app.data.network.dto.WizardDivinationDto
import com.kelin.app.data.network.dto.WizardDivinationRequestDto
import com.kelin.app.data.network.dto.WizardGenderDto
import com.kelin.app.data.network.dto.WizardGradeDto
import com.kelin.app.data.network.dto.WizardPeachDto
import com.kelin.app.data.network.dto.WizardPillarsDto
import com.kelin.app.data.network.dto.WizardReadingKindDto
import com.kelin.app.data.network.dto.WizardReadingPageDto
import com.kelin.app.data.network.dto.WizardReadingSummaryDto
import com.kelin.app.data.network.dto.WizardTarotCardDto
import com.kelin.app.data.network.dto.WizardTarotDto
import com.kelin.app.data.network.dto.WizardTarotPositionDto
import com.kelin.app.data.network.dto.WizardTarotRequestDto
import com.kelin.app.data.network.dto.WizardZiweiDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.model.WizardRequestException
import com.kelin.app.domain.rules.WizardCalendar
import com.kelin.app.domain.rules.WizardGender
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class WizardServiceTest {
    @Test
    fun theSameClientIdReplaysAndAnotherKindConflicts() = runTest {
        val service = FakeWizardService()
        service.nextPeach = peachDto()
        val body = birth("00000000-0000-4000-8000-0000000000c1")
        val first = service.submitPeach(body)
        val again = service.submitPeach(body)
        assertEquals(first.id, again.id)
        assertEquals("甲子", again.columns.year)
        assertEquals(WizardGender.FEMALE, again.gender)
        assertEquals(WizardCalendar.SOLAR, again.calendar)
        val encoded = KelinJson.api.encodeToString(WizardBirthRequestDto.serializer(), body)
        assertFalse(KelinJson.api.parseToJsonElement(encoded).jsonObject.keys.contains("pillars"))
        val conflict = runCatching {
            service.nextZiwei = ziweiDto()
            service.submitZiwei(body)
        }.exceptionOrNull()
        assertTrue(conflict is WizardRequestException)
        assertEquals(AppError.IdempotencyConflict, (conflict as WizardRequestException).error)
    }

    @Test
    fun aChangedHourConflictsAndAMissingSpiritStoresNothing() = runTest {
        val service = FakeWizardService()
        service.spiritMissing = true
        val missing = runCatching { service.submitPeach(birth("00000000-0000-4000-8000-0000000000c1")) }
            .exceptionOrNull()
        assertEquals(AppError.NotFound, (missing as WizardRequestException).error)
        service.spiritMissing = false
        service.nextPeach = peachDto()
        val created = service.submitPeach(birth("00000000-0000-4000-8000-0000000000c1"))
        val changed = runCatching {
            service.submitPeach(birth("00000000-0000-4000-8000-0000000000c1", hour = 13))
        }.exceptionOrNull()
        assertEquals(AppError.IdempotencyConflict, (changed as WizardRequestException).error)
        val other = UUID.fromString("00000000-0000-4000-8000-0000000000aa")
        val detailMiss = runCatching { service.peachDetail(other) }.exceptionOrNull()
        assertEquals(AppError.NotFound, (detailMiss as WizardRequestException).error)
        assertEquals(created.id, service.peachDetail(created.id).id)
        assertEquals(listOf(WizardPaths.PEACH, WizardPaths.reading(other), WizardPaths.reading(created.id)), service.paths)
    }

    @Test
    fun listStaysOnOneKindAndTarotKeepsTheServerNames() = runTest {
        val service = FakeWizardService()
        service.pages[WizardReadingKindDto.PEACH_BLOSSOM] = WizardReadingPageDto(
            items = listOf(
                WizardReadingSummaryDto(
                    id = "00000000-0000-4000-8000-0000000000d1",
                    kind = WizardReadingKindDto.PEACH_BLOSSOM,
                    createdAt = "2026-11-19T03:00:00Z",
                    summary = "阳历 1998-03-21 12时",
                ),
                WizardReadingSummaryDto(
                    id = "00000000-0000-4000-8000-0000000000d4",
                    kind = WizardReadingKindDto.TAROT,
                    createdAt = "2026-11-19T03:00:00Z",
                    summary = "问一下",
                ),
            ),
            nextCursor = null,
            hasMore = false,
        )
        val page = service.list(
            WizardReadingKindDto.PEACH_BLOSSOM,
            null,
            WizardPaths.DEFAULT_PAGE_LIMIT,
        )
        assertEquals(listOf(WizardKind.PEACH), page.items.map { it.kind })
        assertEquals("阳历 1998-03-21 12时", page.items[0].summary)
        service.nextDivination = WizardDivinationDto(
            id = "00000000-0000-4000-8000-0000000000d3",
            upper = 8,
            lower = 8,
            movingLine = 6,
            primaryName = "坤为地",
            changedName = "山地剥",
            question = "问一下",
            grade = WizardGradeDto.MIDDLE,
            verse = "",
            answer = "",
        )
        val cast = service.submitDivination(
            WizardDivinationRequestDto("00000000-0000-4000-8000-0000000000c2", listOf(8, 16), "问一下"),
        )
        assertEquals("坤为地", cast.primaryName)
        assertEquals("中平签", cast.grade)
        assertEquals("", cast.verse)
        service.nextTarot = WizardTarotDto(
            id = "00000000-0000-4000-8000-0000000000d4",
            question = "问一下",
            cards = listOf(
                WizardTarotCardDto(WizardTarotPositionDto.PAST, "甲牌", false),
                WizardTarotCardDto(WizardTarotPositionDto.PRESENT, "乙牌", true),
                WizardTarotCardDto(WizardTarotPositionDto.FUTURE, "丙牌", false),
            ),
            past = "",
            present = "",
            future = "",
        )
        val tarot = service.submitTarot(
            WizardTarotRequestDto("00000000-0000-4000-8000-0000000000c3", "问一下"),
        )
        assertEquals(listOf("过去", "现在", "未来"), tarot.cards.map { it.positionTitle })
        assertEquals("乙牌", tarot.cards[1].name)
        assertTrue(tarot.cards[1].reversed)
        val tarotBody = KelinJson.api.encodeToString(
            WizardTarotRequestDto.serializer(),
            WizardTarotRequestDto("00000000-0000-4000-8000-0000000000c3", "问一下"),
        )
        assertFalse(KelinJson.api.parseToJsonElement(tarotBody).jsonObject.keys.contains("cards"))
    }

    private fun birth(clientId: String, hour: Int = 12) = WizardBirthRequestDto(
        clientId = clientId,
        calendar = WizardCalendarDto.SOLAR,
        year = 1998,
        month = 3,
        day = 21,
        hour = hour,
        leapMonth = false,
        gender = WizardGenderDto.FEMALE,
    )

    private fun peachDto() = WizardPeachDto(
        id = "00000000-0000-4000-8000-0000000000d1",
        pillars = WizardPillarsDto("甲子", "乙丑", "丙寅", "丁卯"),
        gender = WizardGenderDto.FEMALE,
        calendar = WizardCalendarDto.SOLAR,
        leapMonth = false,
        pattern = "",
        dayMaster = "",
        marriage = "",
        wealth = "",
        career = "",
    )

    private fun ziweiDto() = WizardZiweiDto(
        id = "00000000-0000-4000-8000-0000000000d2",
        pillars = WizardPillarsDto("甲子", "乙丑", "丙寅", "丁卯"),
        gender = WizardGenderDto.FEMALE,
        calendar = WizardCalendarDto.SOLAR,
        leapMonth = false,
        marriage = "",
        career = "",
        wealth = "",
    )
}
