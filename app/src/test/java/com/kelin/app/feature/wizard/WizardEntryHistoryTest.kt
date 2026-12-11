package com.kelin.app.feature.wizard

import com.kelin.app.data.network.dto.WizardBirthRequestDto
import com.kelin.app.data.network.dto.WizardCalendarDto
import com.kelin.app.data.network.dto.WizardGenderDto
import com.kelin.app.data.network.dto.WizardPeachDto
import com.kelin.app.data.network.dto.WizardPillarsDto
import com.kelin.app.data.network.dto.WizardReadingKindDto
import com.kelin.app.data.network.dto.WizardReadingPageDto
import com.kelin.app.data.network.dto.WizardReadingSummaryDto
import com.kelin.app.data.wizard.FakeWizardService
import com.kelin.app.data.wizard.WizardPaths
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.model.WizardReadingListItem
import com.kelin.app.domain.rules.WizardCalendar
import com.kelin.app.domain.rules.WizardFormRules
import com.kelin.app.domain.rules.WizardGender
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class WizardEntryHistoryTest {
    @Test
    fun aClosedEntryDoesNotLoadHistory() = runTest {
        val service = FakeWizardService()
        val flow = flow(service)
        flow.loadHistory()
        assertTrue(service.paths.isEmpty())

        service.spiritMissing = true
        val birth = readyBirth()
        val blocked = flow(service, birth)
        assertTrue(blocked.open(hasSpirit = true))
        blocked.send()
        blocked.loadHistory()
        assertTrue(service.paths.isEmpty())
        assertEquals(1, service.birthClientIds.size)
    }

    @Test
    fun anOpenEntryLoadsItsOwnRowsAndOpeningOneDoesNotWrite() = runTest {
        val service = FakeWizardService()
        service.nextPeach = peach()
        val created = service.submitPeach(birthBody())
        service.paths.clear()
        service.birthClientIds.clear()
        service.pages[WizardReadingKindDto.PEACH_BLOSSOM] = WizardReadingPageDto(
            items = listOf(
                WizardReadingSummaryDto(
                    id = created.id.toString(),
                    kind = WizardReadingKindDto.PEACH_BLOSSOM,
                    createdAt = "2026-11-19T03:00:00Z",
                    summary = "阳历 1998-03-21 12时",
                ),
            ),
            nextCursor = null,
            hasMore = false,
        )
        val flow = flow(service)
        assertTrue(flow.open(hasSpirit = true))
        flow.loadHistory()
        val line = flow.history.lines(ZoneId.of("Asia/Shanghai")).single()
        assertEquals("阳历 1998-03-21 12时", line.primary)
        assertEquals("11月19日", line.dateLine)
        assertEquals(
            listOf(WizardPaths.readings(WizardReadingKindDto.PEACH_BLOSSOM, limit = 30)),
            service.paths,
        )

        flow.openRecord(flow.history.items.single())
        assertEquals("……", flow.presented.blocks[0].text)
        assertEquals(
            listOf(
                WizardPaths.readings(WizardReadingKindDto.PEACH_BLOSSOM, limit = 30),
                WizardPaths.reading(created.id),
            ),
            service.paths,
        )
        assertTrue(service.birthClientIds.isEmpty())

        val other = WizardReadingListItem(
            created.id,
            WizardKind.TAROT,
            "2026-11-19T03:00:00Z",
            "问一下",
        )
        flow.openRecord(other)
        assertEquals(2, service.paths.size)
        assertEquals("……", flow.presented.blocks[0].text)
    }

    @Test
    fun anEmptyOpenListSaysThereIsNoRecord() = runTest {
        val service = FakeWizardService()
        val flow = flow(service)
        assertTrue(flow.open(hasSpirit = true))
        flow.loadHistory()
        assertEquals(WizardFormRules.EMPTY_HISTORY, flow.history.emptyLine())
        assertTrue(service.birthClientIds.isEmpty())
    }

    private fun flow(
        service: FakeWizardService,
        birth: WizardBirthForm = WizardBirthForm(),
    ) = WizardEntryFlow(
        service = service,
        hub = WizardHub(),
        birth = birth,
        divination = WizardDivinationForm(),
        tarot = WizardTarotForm(),
        kind = WizardKind.PEACH,
    )

    private fun readyBirth() = WizardBirthForm().apply {
        calendar = WizardCalendar.SOLAR
        gender = WizardGender.FEMALE
        hour = 12
        yearText = "1998"
        monthText = "3"
        dayText = "21"
    }

    private fun birthBody() = WizardBirthRequestDto(
        clientId = "00000000-0000-4000-8000-0000000000c1",
        calendar = WizardCalendarDto.SOLAR,
        year = 1998,
        month = 3,
        day = 21,
        hour = 12,
        leapMonth = false,
        gender = WizardGenderDto.FEMALE,
    )

    private fun peach() = WizardPeachDto(
        id = "00000000-0000-4000-8000-0000000000d1",
        pillars = WizardPillarsDto("甲子", "乙丑", "丙寅", "丁卯"),
        gender = WizardGenderDto.FEMALE,
        calendar = WizardCalendarDto.SOLAR,
        leapMonth = false,
        pattern = "……",
        dayMaster = "",
        marriage = "",
        wealth = "",
        career = "",
    )
}
