package com.kelin.app.feature.wizard

import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.dto.WizardCalendarDto
import com.kelin.app.data.network.dto.WizardGenderDto
import com.kelin.app.data.network.dto.WizardPeachDto
import com.kelin.app.data.network.dto.WizardPillarsDto
import com.kelin.app.data.wizard.FakeWizardService
import com.kelin.app.data.wizard.WizardPaths
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.model.WizardPhase
import com.kelin.app.domain.model.WizardReadingListItem
import com.kelin.app.domain.rules.WizardCalendar
import com.kelin.app.domain.rules.WizardGender
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class WizardEntryFlowTest {
    @Test
    fun aClosedHubDoesNotSend() = runTest {
        val service = FakeWizardService()
        val flow = flow(service, readyBirth())
        assertFalse(flow.open(hasSpirit = false))
        flow.send()
        assertTrue(service.paths.isEmpty())
        assertTrue(service.birthClientIds.isEmpty())

        val open = flow(service, WizardBirthForm())
        assertTrue(open.open(hasSpirit = true))
        open.send()
        assertTrue(service.paths.isEmpty())
        assertEquals(WizardPhase.FORM, open.submit.phase)
    }

    @Test
    fun aMissingSpiritDoesNotSendTheEditedBirthAgain() = runTest {
        val service = FakeWizardService()
        service.spiritMissing = true
        val birth = readyBirth()
        val flow = flow(service, birth)
        assertTrue(flow.open(hasSpirit = true))
        flow.send()
        assertEquals(WizardPhase.FORM, flow.submit.phase)
        assertEquals(AppError.NotFound, flow.submit.failure)
        assertTrue(service.paths.isEmpty())
        assertEquals(1, service.birthClientIds.size)
        assertFalse(flow.hub.canOpen(hasSpirit = true))
        assertEquals("还没有精灵", flow.hub.statusLine(hasSpirit = true))
        birth.hour = 13
        birth.yearText = "1999"
        flow.send()
        assertEquals(1, service.birthClientIds.size)
        assertTrue(service.paths.isEmpty())
        assertEquals(13, birth.hour)
        assertEquals("1999", birth.yearText)
        assertEquals("3", birth.monthText)
        assertEquals("21", birth.dayText)
    }

    @Test
    fun aFinishedWriteOpensThatReadingAndHistoryDoesNotWrite() = runTest {
        val service = FakeWizardService()
        service.nextPeach = peach()
        val birth = readyBirth()
        val flow = flow(service, birth)
        assertTrue(flow.open(hasSpirit = true))
        flow.send()
        requireNotNull(flow.submit.readingId)
        assertEquals(WizardPhase.RESULT, flow.submit.phase)
        assertNull(flow.submit.clientId)
        assertEquals("……", flow.presented.blocks[0].text)
        assertEquals(
            listOf(WizardPaths.PEACH),
            service.paths,
        )
        assertTrue(flow.hub.canOpen(hasSpirit = true))

        val missing = UUID.fromString("00000000-0000-4000-8000-0000000000aa")
        flow.openRecord(
            WizardReadingListItem(missing, WizardKind.PEACH, "2026-11-19T03:00:00Z", "阳历 1998-03-21 12时"),
        )
        assertTrue(flow.presented.blocks.isEmpty())
        assertEquals(AppError.NotFound, flow.detail.loadError)
        assertTrue(flow.hub.canOpen(hasSpirit = true))
        assertEquals(
            listOf(
                WizardPaths.PEACH,
                WizardPaths.reading(missing),
            ),
            service.paths,
        )
        assertEquals(12, birth.hour)
    }

    private fun flow(service: FakeWizardService, birth: WizardBirthForm) = WizardEntryFlow(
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
