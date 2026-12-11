package com.kelin.app.feature.wizard

import com.kelin.app.core.error.AppError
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
import com.kelin.app.domain.model.WizardPhase
import com.kelin.app.domain.rules.WizardCalendar
import com.kelin.app.domain.rules.WizardGender
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.ZoneId
import java.util.UUID

class WizardEntryRefreshTest {
    @Test
    fun aChartFailureDoesNotReloadAndTheRetryKeepsTheSameRequest() = runTest {
        val service = FakeWizardService()
        service.failNext = AppError.ChartFailed
        service.nextPeach = peach()
        val id = UUID.fromString("00000000-0000-4000-8000-0000000000d1")
        service.pages[WizardReadingKindDto.PEACH_BLOSSOM] = WizardReadingPageDto(
            items = listOf(
                WizardReadingSummaryDto(
                    id = id.toString(),
                    kind = WizardReadingKindDto.PEACH_BLOSSOM,
                    createdAt = "2026-11-19T03:00:00Z",
                    summary = "阳历 1998-03-21 12时",
                ),
            ),
            nextCursor = null,
            hasMore = false,
        )
        val birth = readyBirth()
        val flow = WizardEntryFlow(
            service = service,
            hub = WizardHub(),
            birth = birth,
            divination = WizardDivinationForm(),
            tarot = WizardTarotForm(),
            kind = WizardKind.PEACH,
        )
        assertTrue(flow.open(hasSpirit = true))
        flow.send()
        assertEquals(WizardPhase.FAILED, flow.submit.phase)
        assertTrue(flow.submit.showsRetry)
        assertTrue(service.paths.isEmpty())
        assertTrue(flow.history.items.isEmpty())
        val kept = flow.submit.clientId
        flow.retry()
        assertEquals(WizardPhase.RESULT, flow.submit.phase)
        assertNull(flow.submit.clientId)
        assertEquals(listOf(kept.toString(), kept.toString()), service.birthClientIds)
        assertEquals(12, birth.hour)
        assertEquals("1998", birth.yearText)
        assertEquals("……", flow.presented.blocks[0].text)
        assertEquals(listOf(WizardPaths.PEACH), service.paths)
        flow.loadHistory()
        assertEquals("阳历 1998-03-21 12时", flow.history.lines(ZoneId.of("Asia/Shanghai")).single().primary)
        assertEquals(
            listOf(
                WizardPaths.PEACH,
                WizardPaths.readings(WizardReadingKindDto.PEACH_BLOSSOM, limit = 30),
            ),
            service.paths,
        )
        assertFalse(flowSource().contains("阳历"))
    }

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

    private fun flowSource(): String {
        val start = File(requireNotNull(System.getProperty("user.dir")))
        val root = generateSequence(start) { it.parentFile }.take(5).first { dir ->
            File(dir, "app/src/main").isDirectory
        }
        return File(root, "app/src/main/java/com/kelin/app/feature/wizard/WizardEntryFlow.kt").readText()
    }
}
