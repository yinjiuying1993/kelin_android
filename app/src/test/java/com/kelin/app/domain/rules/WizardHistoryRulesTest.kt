package com.kelin.app.domain.rules

import com.kelin.app.domain.model.WizardKind
import com.kelin.app.feature.wizard.WizardReadingShelf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

class WizardHistoryRulesTest {
    @Test
    fun theDateLineUsesTheDeviceZoneAndDropsTheYear() {
        val instant = Instant.parse("2026-11-15T16:30:00Z")
        val shanghai = WizardHistoryRules.monthDay(instant, ZoneId.of("Asia/Shanghai"))
        val utc = WizardHistoryRules.monthDay(instant, ZoneId.of("UTC"))
        assertEquals("11月16日", shanghai)
        assertEquals("11月15日", utc)
        assertEquals("1月5日", WizardHistoryRules.monthDay(Instant.parse("2026-01-05T00:00:00Z"), ZoneId.of("UTC")))
        assertFalse(shanghai.contains("2026"))
    }

    @Test
    fun thePrimaryLineStaysAsGivenAndTheNewestReadingIsFirst() {
        val line = WizardHistoryRules.line(
            primary = "阳历 1998-03-21 12时",
            createdAt = Instant.parse("2026-11-16T02:00:00Z"),
            zone = ZoneId.of("Asia/Shanghai"),
        )
        assertEquals("阳历 1998-03-21 12时", line.primary)
        assertEquals("11月16日", line.dateLine)
        val shelf = WizardReadingShelf { _, _ -> }
        val older = UUID.randomUUID()
        val newer = UUID.randomUUID()
        shelf.remember(WizardKind.PEACH, older)
        shelf.remember(WizardKind.PEACH, newer)
        assertEquals(listOf(newer, older), shelf.ids(WizardKind.PEACH))
        assertTrue(shelf.ids(WizardKind.ZIWEI).isEmpty())
        assertEquals("还没有记录", WizardFormRules.EMPTY_HISTORY)
    }
}
