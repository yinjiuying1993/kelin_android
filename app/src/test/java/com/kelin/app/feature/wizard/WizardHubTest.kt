package com.kelin.app.feature.wizard

import com.kelin.app.domain.model.WizardKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WizardHubTest {
    @Test
    fun theHubHasFourEntriesAlignedWithIos() {
        assertEquals("巫师", WizardHub.PAGE_TITLE)
        assertEquals(4, WizardHub.ENTRIES.size)
        assertEquals(
            listOf("桃花", "紫微", "求签", "塔罗"),
            WizardHub.ENTRIES.map { it.title },
        )
        assertEquals("八字 · 姻缘、财运、事业", WizardHub.ENTRIES[0].subtitle)
        assertEquals("紫微斗数 · 婚姻、事业、财运", WizardHub.ENTRIES[1].subtitle)
        assertEquals("两个数字 · 问一件事", WizardHub.ENTRIES[2].subtitle)
        assertEquals("三张牌 · 问一件事", WizardHub.ENTRIES[3].subtitle)
        assertEquals(listOf("四柱推演", "斗数排盘", "周易象数", "时空三阵"), WizardHub.ENTRIES.map { it.badge })
        assertEquals(listOf("桃", "星", "卦", "塔"), WizardHub.ENTRIES.map { it.watermark })
        assertEquals("卦随心转 · 象自意生", WizardHub.MOTTO_TITLE)
        assertEquals("心法要义", WizardHub.MOTTO_BADGE)
    }

    @Test
    fun noSpiritLeavesTheFormClosed() {
        val hub = WizardHub()
        assertEquals("还没有精灵", hub.statusLine(hasSpirit = false))
        assertFalse(hub.open(WizardKind.PEACH, hasSpirit = false))
        assertNull(hub.route)
        assertTrue(hub.open(WizardKind.TAROT, hasSpirit = true))
        assertEquals(WizardKind.TAROT, hub.route)
        assertNull(hub.statusLine(hasSpirit = true))
        hub.close()
        assertNull(hub.route)
    }

    @Test
    fun aMissingWriteClosesTheFormUntilTheSpiritIsSeenAgain() {
        val hub = WizardHub()
        assertTrue(hub.open(WizardKind.DIVINATION, hasSpirit = true))
        hub.noteWriteNotFound()
        assertNull(hub.route)
        assertFalse(hub.open(WizardKind.DIVINATION, hasSpirit = true))
        assertEquals("还没有精灵", hub.statusLine(hasSpirit = true))
        hub.onSpiritChanged(hasSpirit = true)
        assertFalse(hub.canOpen(hasSpirit = true))
        hub.onSpiritChanged(hasSpirit = false)
        hub.onSpiritChanged(hasSpirit = true)
        assertTrue(hub.open(WizardKind.PEACH, hasSpirit = true))
        assertEquals(WizardKind.PEACH, hub.route)
    }
}
