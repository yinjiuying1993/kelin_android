package com.kelin.app.data.wizard

import com.kelin.app.data.network.dto.WizardReadingKindDto
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.feature.wizard.WizardHistoryModel
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class WizardPageLimitTest {
    @Test
    fun thePageSizeStaysBetweenOneAndFifty() {
        assertEquals(30, WizardPaths.pageLimit(null))
        assertEquals(30, WizardPaths.pageLimit(30))
        assertEquals(1, WizardPaths.pageLimit(0))
        assertEquals(1, WizardPaths.pageLimit(-4))
        assertEquals(50, WizardPaths.pageLimit(50))
        assertEquals(50, WizardPaths.pageLimit(80))
        assertEquals(
            "/wizard/readings?kind=peach_blossom&limit=30",
            WizardPaths.readings(WizardReadingKindDto.PEACH_BLOSSOM, limit = 30),
        )
        assertEquals(
            "/wizard/readings?kind=tarot&cursor=abc&limit=50",
            WizardPaths.readings(WizardReadingKindDto.TAROT, "abc", 80),
        )
    }

    @Test
    fun theHistoryListAsksForTheDefaultPage() = runTest {
        val service = FakeWizardService()
        val model = WizardHistoryModel(service, WizardKind.PEACH)
        model.refresh()
        assertEquals(
            listOf(WizardPaths.readings(WizardReadingKindDto.PEACH_BLOSSOM, limit = 30)),
            service.paths,
        )
        service.list(WizardReadingKindDto.TAROT, "abc", 80)
        assertEquals(
            WizardPaths.readings(WizardReadingKindDto.TAROT, "abc", 50),
            service.paths.last(),
        )
    }
}
