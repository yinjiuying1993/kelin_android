package com.kelin.app.feature.wizard

import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.dto.WizardReadingKindDto
import com.kelin.app.data.network.dto.WizardReadingPageDto
import com.kelin.app.data.network.dto.WizardReadingSummaryDto
import com.kelin.app.data.wizard.FakeWizardService
import com.kelin.app.data.wizard.WizardPaths
import com.kelin.app.domain.model.WizardKind
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WizardHistoryModelTest {
    @Test
    fun anEmptyPageIsSuccessAndTheSummaryIsKept() = runTest {
        val service = FakeWizardService()
        val empty = WizardHistoryModel(service, WizardKind.ZIWEI)
        empty.refresh()
        assertTrue(empty.items.isEmpty())
        assertFalse(empty.hasMore)
        assertNull(empty.loadError)
        assertEquals(listOf(WizardPaths.readings(WizardReadingKindDto.ZIWEI, limit = 30)), service.paths)

        service.pages[WizardReadingKindDto.PEACH_BLOSSOM] = page(
            summary = "阳历 1998-03-21 12时",
            id = "00000000-0000-4000-8000-0000000000d1",
            kind = WizardReadingKindDto.PEACH_BLOSSOM,
            nextCursor = "abc",
            hasMore = true,
        )
        service.cursorPages["abc"] = page(
            summary = "问一下",
            id = "00000000-0000-4000-8000-0000000000d2",
            kind = WizardReadingKindDto.PEACH_BLOSSOM,
            nextCursor = null,
            hasMore = false,
        )
        val model = WizardHistoryModel(service, WizardKind.PEACH)
        model.refresh()
        model.loadMore()
        assertEquals(listOf("阳历 1998-03-21 12时", "问一下"), model.items.map { it.summary })
        assertEquals(listOf("2026-11-19T03:00:00Z", "2026-11-19T03:00:00Z"), model.items.map { it.createdAt })
        assertEquals(WizardKind.PEACH, model.items[0].kind)
        assertFalse(model.hasMore)
        assertEquals(
            listOf(
                WizardPaths.readings(WizardReadingKindDto.ZIWEI, limit = 30),
                WizardPaths.readings(WizardReadingKindDto.PEACH_BLOSSOM, limit = 30),
                WizardPaths.readings(WizardReadingKindDto.PEACH_BLOSSOM, "abc", 30),
            ),
            service.paths,
        )
        assertFalse(historySource().contains("阳历"))
    }

    @Test
    fun aBadCursorReloadsOnceAndTheNextOneStays() = runTest {
        val service = FakeWizardService()
        service.rejectCursor = true
        service.pages[WizardReadingKindDto.TAROT] = page(
            summary = "问一下",
            id = "00000000-0000-4000-8000-0000000000d4",
            kind = WizardReadingKindDto.TAROT,
            nextCursor = "bad",
            hasMore = true,
        )
        val model = WizardHistoryModel(service, WizardKind.TAROT)
        model.refresh()
        model.loadMore()
        assertNull(model.loadError)
        assertEquals(listOf("问一下"), model.items.map { it.summary })
        model.loadMore()
        assertEquals(AppError.InvalidCursor, model.loadError)
        assertEquals(listOf("问一下"), model.items.map { it.summary })
        assertEquals(
            listOf(
                WizardPaths.readings(WizardReadingKindDto.TAROT, limit = 30),
                WizardPaths.readings(WizardReadingKindDto.TAROT, "bad", 30),
                WizardPaths.readings(WizardReadingKindDto.TAROT, limit = 30),
                WizardPaths.readings(WizardReadingKindDto.TAROT, "bad", 30),
            ),
            service.paths,
        )
    }

    @Test
    fun switchingKindDropsTheCursor() = runTest {
        val service = FakeWizardService()
        service.listFailure = AppError.InvalidCursor
        val stuck = WizardHistoryModel(service, WizardKind.PEACH)
        stuck.refresh()
        assertEquals(AppError.InvalidCursor, stuck.loadError)
        assertTrue(stuck.items.isEmpty())
        assertEquals(
            listOf(
                WizardPaths.readings(WizardReadingKindDto.PEACH_BLOSSOM, limit = 30),
                WizardPaths.readings(WizardReadingKindDto.PEACH_BLOSSOM, limit = 30),
            ),
            service.paths,
        )

        service.listFailure = null
        service.pages[WizardReadingKindDto.PEACH_BLOSSOM] = page(
            summary = "阳历 1998-03-21 12时",
            id = "00000000-0000-4000-8000-0000000000d1",
            kind = WizardReadingKindDto.PEACH_BLOSSOM,
            nextCursor = "keep",
            hasMore = true,
        )
        val model = WizardHistoryModel(service, WizardKind.PEACH)
        model.refresh()
        model.switchKind(WizardKind.DIVINATION)
        assertTrue(model.items.isEmpty())
        assertEquals(
            WizardPaths.readings(WizardReadingKindDto.DIVINATION, limit = 30),
            service.paths.last(),
        )
        assertFalse(service.paths.last().contains("cursor="))
    }

    private fun page(
        summary: String,
        id: String,
        kind: WizardReadingKindDto,
        nextCursor: String?,
        hasMore: Boolean,
    ) = WizardReadingPageDto(
        items = listOf(
            WizardReadingSummaryDto(
                id = id,
                kind = kind,
                createdAt = "2026-11-19T03:00:00Z",
                summary = summary,
            ),
        ),
        nextCursor = nextCursor,
        hasMore = hasMore,
    )

    private fun historySource(): String {
        val start = File(requireNotNull(System.getProperty("user.dir")))
        val root = generateSequence(start) { it.parentFile }.take(5).first { dir ->
            File(dir, "app/src/main").isDirectory
        }
        return File(root, "app/src/main/java/com/kelin/app/feature/wizard/WizardHistoryModel.kt").readText()
    }
}
