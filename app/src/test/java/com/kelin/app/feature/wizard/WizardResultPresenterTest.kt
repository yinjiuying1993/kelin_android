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
import com.kelin.app.data.network.dto.WizardZiweiDto
import com.kelin.app.data.wizard.FakeWizardService
import com.kelin.app.domain.model.WizardKind
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WizardResultPresenterTest {
    @Test
    fun anEmptyPeachSectionDoesNotBorrowTheNextOne() = runTest {
        val service = FakeWizardService()
        service.nextPeach = WizardPeachDto(
            id = "00000000-0000-4000-8000-0000000000d1",
            pillars = WizardPillarsDto("甲子", "乙丑", "丙寅", "丁卯"),
            gender = WizardGenderDto.FEMALE,
            calendar = WizardCalendarDto.SOLAR,
            leapMonth = false,
            pattern = "",
            dayMaster = "日主这段",
            marriage = "",
            wealth = "财运这段",
            career = "",
        )
        val detail = WizardDetailModel(service)
        detail.open(WizardKind.PEACH, service.submitPeach(birth()).id)
        val page = WizardResultPresenter.present(detail)
        assertEquals(listOf("格局", "日主五行纳音", "姻缘", "财运", "事业"), page.blocks.map { it.title })
        assertTrue(page.blocks[0].placeholder)
        assertEquals("这次没有写出来", page.blocks[0].text)
        assertEquals("日主这段", page.blocks[1].text)
        assertTrue(page.blocks[2].placeholder)
        assertEquals("财运这段", page.blocks[3].text)
        assertFalse(page.blocks[2].text.contains("财运这段"))
        assertNull(page.gradeLine)
        assertTrue(page.cardLines.isEmpty())
    }

    @Test
    fun ziweiHasNoPatternAndAMissingDetailStaysEmpty() = runTest {
        val service = FakeWizardService()
        service.nextZiwei = WizardZiweiDto(
            id = "00000000-0000-4000-8000-0000000000d2",
            pillars = WizardPillarsDto("甲子", "乙丑", "丙寅", "丁卯"),
            gender = WizardGenderDto.FEMALE,
            calendar = WizardCalendarDto.SOLAR,
            leapMonth = false,
            marriage = "婚姻这段",
            career = "",
            wealth = "财运这段",
        )
        val detail = WizardDetailModel(service)
        val created = service.submitZiwei(birth())
        detail.open(WizardKind.ZIWEI, created.id)
        val page = WizardResultPresenter.present(detail)
        assertEquals(listOf("婚姻", "事业", "财运"), page.blocks.map { it.title })
        assertEquals("婚姻这段", page.blocks[0].text)
        assertTrue(page.blocks[1].placeholder)
        assertFalse(page.blocks[1].text.contains("财运这段"))
        detail.open(WizardKind.PEACH, created.id)
        assertEquals(AppError.NotFound, detail.loadError)
        val missing = WizardResultPresenter.present(detail)
        assertTrue(missing.blocks.isEmpty())
        assertTrue(missing.cardLines.isEmpty())
    }

    @Test
    fun divinationAndTarotUseOnlyTheirOwnServerText() = runTest {
        val service = FakeWizardService()
        service.nextDivination = WizardDivinationDto(
            id = "00000000-0000-4000-8000-0000000000d3",
            upper = 8,
            lower = 8,
            movingLine = 6,
            primaryName = "坤为地",
            changedName = "山地剥",
            question = "问一下",
            grade = WizardGradeDto.MIDDLE,
            verse = "坤厚载物守初心，龙战归真道自生。剥极必复春阳动。",
            answer = "",
        )
        service.nextTarot = WizardTarotDto(
            id = "00000000-0000-4000-8000-0000000000d4",
            question = "问一下",
            cards = listOf(
                WizardTarotCardDto(WizardTarotPositionDto.PAST, "甲牌", false),
                WizardTarotCardDto(WizardTarotPositionDto.PRESENT, "乙牌", true),
                WizardTarotCardDto(WizardTarotPositionDto.FUTURE, "丙牌", false),
            ),
            past = "",
            present = "现在这段",
            future = "",
        )
        val cast = service.submitDivination(
            WizardDivinationRequestDto("00000000-0000-4000-8000-0000000000c2", listOf(8, 16), "问一下"),
        )
        val drawn = service.submitTarot(
            WizardTarotRequestDto("00000000-0000-4000-8000-0000000000c3", "问一下"),
        )
        val detail = WizardDetailModel(service)
        detail.open(WizardKind.DIVINATION, cast.id)
        val divination = WizardResultPresenter.present(detail)
        assertEquals("中平签", divination.gradeLine)
        assertFalse(divination.gradePlaceholder)
        assertEquals("动爻 六", divination.movingLineTitle)
        assertEquals("坤为地", divination.primaryName)
        assertEquals("山地剥", divination.changedName)
        assertEquals("签语", divination.blocks[0].title)
        assertEquals("坤厚载物守初心，龙战归真道自生。\n剥极必复春阳动。", divination.blocks[0].text)
        assertTrue(divination.blocks[1].placeholder)
        assertFalse(divination.blocks[1].text.contains("坤厚"))
        detail.open(WizardKind.TAROT, drawn.id)
        val tarot = WizardResultPresenter.present(detail)
        assertEquals(
            listOf("过去  甲牌 · 正位", "现在  乙牌 · 逆位", "未来  丙牌 · 正位"),
            tarot.cardLines,
        )
        assertEquals(listOf("过去", "现在", "未来"), tarot.blocks.map { it.title })
        assertTrue(tarot.blocks[0].placeholder)
        assertFalse(tarot.blocks[0].text.contains("甲牌"))
        assertEquals("现在这段", tarot.blocks[1].text)
        assertTrue(tarot.blocks[2].placeholder)
        val source = presenterSource()
        assertFalse(source.contains("坤为地"))
        assertFalse(source.contains("甲牌"))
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

    private fun presenterSource(): String {
        val start = File(requireNotNull(System.getProperty("user.dir")))
        val root = generateSequence(start) { it.parentFile }.take(5).first { dir ->
            File(dir, "app/src/main").isDirectory
        }
        return File(root, "app/src/main/java/com/kelin/app/feature/wizard/WizardResultPresenter.kt").readText()
    }
}
