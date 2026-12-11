package com.kelin.app.feature.wizard

import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.dto.WizardBirthRequestDto
import com.kelin.app.data.network.dto.WizardCalendarDto
import com.kelin.app.data.network.dto.WizardDivinationDto
import com.kelin.app.data.network.dto.WizardDivinationRequestDto
import com.kelin.app.data.network.dto.WizardGenderDto
import com.kelin.app.data.network.dto.WizardGradeDto
import com.kelin.app.data.network.dto.WizardPeachDto
import com.kelin.app.data.network.dto.WizardPillarsDto
import com.kelin.app.data.network.dto.WizardTarotCardDto
import com.kelin.app.data.network.dto.WizardTarotDto
import com.kelin.app.data.network.dto.WizardTarotPositionDto
import com.kelin.app.data.network.dto.WizardTarotRequestDto
import com.kelin.app.data.wizard.FakeWizardService
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.model.WizardReadingListItem
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.UUID

class WizardDetailModelTest {
    @Test
    fun theListKindOpensThatReadingAndKeepsTheTimestamp() = runTest {
        val service = FakeWizardService()
        service.detailCreatedAt = "2026-11-19T03:00:00Z"
        service.nextPeach = WizardPeachDto(
            id = "00000000-0000-4000-8000-0000000000d1",
            pillars = WizardPillarsDto("甲子", "乙丑", "丙寅", "丁卯"),
            gender = WizardGenderDto.FEMALE,
            calendar = WizardCalendarDto.SOLAR,
            leapMonth = false,
            pattern = "……",
            dayMaster = "……",
            marriage = "……",
            wealth = "……",
            career = "……",
        )
        val created = service.submitPeach(birth())
        val model = WizardDetailModel(service)
        val shelf = WizardReadingShelf { kind, id -> model.open(kind, id) }
        val item = WizardReadingListItem(
            id = created.id,
            kind = WizardKind.PEACH,
            createdAt = "2026-11-19T03:00:00Z",
            summary = "阳历 1998-03-21 12时",
        )
        model.openListed(item)
        assertEquals(WizardKind.PEACH, model.kind)
        assertEquals("2026-11-19T03:00:00Z", model.peach?.createdAt)
        assertEquals("……", model.peach?.pattern)
        assertNull(model.ziwei)
        assertNull(model.loadError)
        shelf.open(WizardKind.PEACH, created.id)
        val missing = UUID.fromString("00000000-0000-4000-8000-0000000000aa")
        shelf.remember(WizardKind.PEACH, created.id)
        shelf.open(WizardKind.PEACH, missing)
        assertEquals(AppError.NotFound, model.loadError)
        assertNull(model.peach)
        assertEquals(
            listOf(
                WizardKind.PEACH to created.id,
                WizardKind.PEACH to created.id,
                WizardKind.PEACH to missing,
            ),
            service.openedDetails,
        )
    }

    @Test
    fun theWrongKindDoesNotBorrowTheOtherReading() = runTest {
        val service = FakeWizardService()
        service.nextPeach = WizardPeachDto(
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
        val created = service.submitPeach(birth())
        val model = WizardDetailModel(service)
        model.open(WizardKind.PEACH, created.id)
        model.open(WizardKind.ZIWEI, created.id)
        assertEquals(WizardKind.ZIWEI, model.kind)
        assertEquals(AppError.NotFound, model.loadError)
        assertNull(model.peach)
        assertNull(model.ziwei)
        assertEquals(
            listOf(WizardKind.PEACH to created.id, WizardKind.ZIWEI to created.id),
            service.openedDetails,
        )
    }

    @Test
    fun tarotDetailKeepsTheServerCardNames() = runTest {
        val service = FakeWizardService()
        service.detailCreatedAt = "2026-11-19T03:00:00Z"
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
        val created = service.submitTarot(
            WizardTarotRequestDto("00000000-0000-4000-8000-0000000000c3", "问一下"),
        )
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
            WizardDivinationRequestDto(
                "00000000-0000-4000-8000-0000000000c2",
                listOf(8, 16),
                "问一下",
            ),
        )
        val model = WizardDetailModel(service)
        model.open(
            WizardKind.TAROT,
            UUID.fromString("00000000-0000-4000-8000-0000000000d4"),
        )
        assertEquals(created.id, model.tarot?.id)
        assertEquals(listOf("甲牌", "乙牌", "丙牌"), model.tarot?.cards?.map { it.name })
        assertEquals(listOf("过去", "现在", "未来"), model.tarot?.cards?.map { it.positionTitle })
        assertEquals("", model.tarot?.past)
        assertEquals("2026-11-19T03:00:00Z", model.tarot?.createdAt)
        model.open(WizardKind.DIVINATION, cast.id)
        assertNull(model.tarot)
        assertEquals("中平签", model.divination?.grade)
        assertEquals("", model.divination?.verse)
        assertEquals("坤为地", model.divination?.primaryName)
        assertEquals("2026-11-19T03:00:00Z", model.divination?.createdAt)
    }

    private fun birth() = WizardBirthRequestDto(
        clientId = "00000000-0000-4000-8000-0000000000c1",
        calendar = WizardCalendarDto.SOLAR,
        year = 1998,
        month = 3,
        day = 21,
        hour = 12,
        leapMonth = false,
        gender = WizardGenderDto.FEMALE,
    )
}
