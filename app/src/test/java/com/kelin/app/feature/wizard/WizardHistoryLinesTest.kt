package com.kelin.app.feature.wizard

import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.dto.WizardReadingKindDto
import com.kelin.app.data.network.dto.WizardReadingPageDto
import com.kelin.app.data.network.dto.WizardReadingSummaryDto
import com.kelin.app.data.wizard.FakeWizardService
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.rules.WizardFormRules
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import java.time.ZoneId

class WizardHistoryLinesTest {
    @Test
    fun theSummaryStaysAndTheDateFollowsTheZone() = runTest {
        val service = FakeWizardService()
        service.pages[WizardReadingKindDto.PEACH_BLOSSOM] = WizardReadingPageDto(
            items = listOf(
                item(
                    "00000000-0000-4000-8000-0000000000d1",
                    WizardReadingKindDto.PEACH_BLOSSOM,
                    "2026-11-15T16:30:00Z",
                    "阳历 1998-03-21 12时",
                ),
                item(
                    "00000000-0000-4000-8000-0000000000d4",
                    WizardReadingKindDto.PEACH_BLOSSOM,
                    "2026-11-15T16:30:00Z",
                    "问一下",
                ),
            ),
            nextCursor = null,
            hasMore = false,
        )
        val model = WizardHistoryModel(service, WizardKind.PEACH)
        model.refresh()
        val shanghai = model.lines(ZoneId.of("Asia/Shanghai"))
        val utc = model.lines(ZoneId.of("UTC"))
        assertEquals(listOf("阳历 1998-03-21 12时", "问一下"), shanghai.map { it.primary })
        assertEquals(listOf("11月16日", "11月16日"), shanghai.map { it.dateLine })
        assertEquals(listOf("11月15日", "11月15日"), utc.map { it.dateLine })
        assertFalse(shanghai[0].dateLine.contains("2026"))
        assertFalse(shanghai[0].dateLine.contains("1998"))
        assertNull(model.emptyLine())
        assertFalse(linesSource().contains("阳历"))
    }

    @Test
    fun anEmptyPageSaysSoAndABadTimestampDoesNotInventADate() = runTest {
        val service = FakeWizardService()
        val empty = WizardHistoryModel(service, WizardKind.ZIWEI)
        empty.refresh()
        assertEquals(WizardFormRules.EMPTY_HISTORY, empty.emptyLine())
        assertEquals("还没有记录", empty.emptyLine())

        service.listFailure = AppError.InvalidCursor
        val failed = WizardHistoryModel(service, WizardKind.TAROT)
        failed.refresh()
        assertNull(failed.emptyLine())

        service.listFailure = null
        service.pages[WizardReadingKindDto.DIVINATION] = WizardReadingPageDto(
            items = listOf(
                item(
                    "00000000-0000-4000-8000-0000000000d3",
                    WizardReadingKindDto.DIVINATION,
                    "昨天",
                    "问一下",
                ),
            ),
            nextCursor = null,
            hasMore = false,
        )
        val broken = WizardHistoryModel(service, WizardKind.DIVINATION)
        broken.refresh()
        val line = broken.lines(ZoneId.of("Asia/Shanghai")).single()
        assertEquals("问一下", line.primary)
        assertEquals("", line.dateLine)
        assertNull(broken.emptyLine())
    }

    private fun item(
        id: String,
        kind: WizardReadingKindDto,
        createdAt: String,
        summary: String,
    ) = WizardReadingSummaryDto(
        id = id,
        kind = kind,
        createdAt = createdAt,
        summary = summary,
    )

    private fun linesSource(): String {
        val start = File(requireNotNull(System.getProperty("user.dir")))
        val root = generateSequence(start) { it.parentFile }.take(5).first { dir ->
            File(dir, "app/src/main").isDirectory
        }
        return File(root, "app/src/main/java/com/kelin/app/feature/wizard/WizardHistoryLines.kt").readText()
    }
}
