package com.kelin.app.feature.wizard

import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.WizardCalendarDto
import com.kelin.app.data.network.dto.WizardDivinationDto
import com.kelin.app.data.network.dto.WizardGenderDto
import com.kelin.app.data.network.dto.WizardGradeDto
import com.kelin.app.data.network.dto.WizardPeachDto
import com.kelin.app.data.network.dto.WizardPillarsDto
import com.kelin.app.data.network.dto.WizardTarotCardDto
import com.kelin.app.data.network.dto.WizardTarotDto
import com.kelin.app.data.network.dto.WizardTarotPositionDto
import com.kelin.app.data.network.dto.WizardZiweiDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.wizard.WizardMapper
import com.kelin.app.domain.model.WizardKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WizardParityTest {
    @Test
    fun shichenTableMatchesIosTwelveTraditionalPeriods() {
        assertEquals(12, WizardShichen.all.size)
        assertEquals("子时", WizardShichen.all.first().name)
        assertEquals(23, WizardShichen.all.first().hour)
        assertEquals("午时", WizardShichen.defaultSelection.name)
        assertEquals(11, WizardShichen.defaultSelection.hour)
        assertEquals("亥时", WizardShichen.all.last().name)
        assertEquals(21, WizardShichen.all.last().hour)
        assertEquals("子时", WizardShichen.forHour(0)?.name)
        assertEquals("午时", WizardShichen.forHour(12)?.name)
        assertNull(WizardShichen.forHour(null))
        assertNull(WizardShichen.forHour(24))
    }

    @Test
    fun waitingCopyMatchesIosPerKind() {
        assertEquals("星宿推行中 ✦", waitingCopyFor(WizardKind.PEACH).statusActive)
        assertEquals("斗数推演中 ✦", waitingCopyFor(WizardKind.ZIWEI).statusActive)
        assertEquals("灵数定卦中 ✦", waitingCopyFor(WizardKind.DIVINATION).statusActive)
        assertEquals("感应抽牌中 ✦", waitingCopyFor(WizardKind.TAROT).statusActive)
        WizardKind.entries.forEach { kind ->
            val copy = waitingCopyFor(kind)
            assertEquals(3, copy.cards.size)
            assertTrue(copy.cards[1].isCenter)
        }
    }

    @Test
    fun peachDtoAcceptsOptionalCreatedAtLikeIos() {
        val raw = """
            {"ok":true,"data":{"id":"00000000-0000-4000-8000-0000000000d1","pillars":{"year":"甲子","month":"乙丑","day":"丙寅","hour":"丁卯"},"gender":"female","calendar":"lunar","leap_month":true,"pattern":"格局","day_master":"日主","marriage":"姻缘","wealth":"财运","career":"事业","created_at":"2026-11-19T00:00:00Z"},"error":null,"request_id":"req-1","server_time":"2026-11-19T00:00:00Z"}
        """.trimIndent()
        val envelope = KelinJson.api.decodeFromString(
            ApiEnvelopeDto.serializer(WizardPeachDto.serializer()),
            raw,
        )
        val dto = requireNotNull(envelope.data)
        assertEquals("2026-11-19T00:00:00Z", dto.createdAt)
        val presented = WizardResultPresenter.peach(WizardMapper.peach(dto, dto.createdAt))
        assertEquals("阴历 · 闰月 · 女", presented.calendarGenderLine)
        assertEquals("丙寅", presented.pillars?.day)
    }

    @Test
    fun ziweiDivinationAndTarotPresentersCarryStructuredServerFields() {
        val ziwei = WizardMapper.ziwei(
            WizardZiweiDto(
                id = "00000000-0000-4000-8000-0000000000d2",
                pillars = WizardPillarsDto("甲子", "乙丑", "丙寅", "丁卯"),
                gender = WizardGenderDto.MALE,
                calendar = WizardCalendarDto.SOLAR,
                leapMonth = false,
                marriage = "婚姻正文",
                career = "事业正文",
                wealth = "财运正文",
            ),
        )
        val ziweiPresented = WizardResultPresenter.ziwei(ziwei)
        assertEquals("阳历 · 男", ziweiPresented.calendarGenderLine)
        assertNotNull(ziweiPresented.pillars)

        val divination = WizardMapper.divination(
            WizardDivinationDto(
                id = "00000000-0000-4000-8000-0000000000d3",
                upper = 1,
                lower = 8,
                movingLine = 1,
                primaryName = "天地否",
                changedName = "天雷无妄",
                question = "最近运势如何？",
                grade = WizardGradeDto.HIGH,
                verse = "初爻动变见春风。静守可成。",
                answer = "解答正文",
            ),
        )
        val divPresented = WizardResultPresenter.divination(divination)
        assertEquals("最近运势如何？", divPresented.question)
        assertEquals(1, divPresented.upper)
        assertEquals(8, divPresented.lower)
        assertEquals(1, divPresented.movingLine)

        val (primaryLines, changedLines) = WizardDivinationHexagram.lines(upper = 1, lower = 8, movingLine = 1)
        assertEquals(6, primaryLines.size)
        assertEquals(6, changedLines.size)
        // Top 3 lines are upper trigram 1 (乾 = all yang); bottom 3 lines are lower trigram 8 (坤 = all yin)
        assertTrue(primaryLines.take(3).all { it.isYang })
        assertTrue(primaryLines.drop(3).all { !it.isYang })
        // Moving line 1 is bottom-most line (index 5 in top-to-bottom order)
        assertTrue(primaryLines[5].isMoving)
        assertFalse(primaryLines[5].isYang)
        assertTrue(changedLines[5].isYang)
        assertTrue(changedLines[5].isMoving)

        val tarot = WizardMapper.tarot(
            WizardTarotDto(
                id = "00000000-0000-4000-8000-0000000000d4",
                question = "近期事业走向？",
                cards = listOf(
                    WizardTarotCardDto(WizardTarotPositionDto.FUTURE, "星星", false),
                    WizardTarotCardDto(WizardTarotPositionDto.PAST, "愚者", false),
                    WizardTarotCardDto(WizardTarotPositionDto.PRESENT, "力量", true),
                ),
                past = "过去正文",
                present = "现在正文",
                future = "未来正文",
            ),
        )
        val tarotPresented = WizardResultPresenter.tarot(tarot)
        assertEquals("近期事业走向？", tarotPresented.question)
        assertEquals(listOf("过去", "现在", "未来"), tarotPresented.tarotCards.map { it.positionTitle })
        assertEquals(listOf("愚者", "力量", "星星"), tarotPresented.tarotCards.map { it.name })
        assertTrue(tarotPresented.tarotCards[1].reversed)
    }
}
