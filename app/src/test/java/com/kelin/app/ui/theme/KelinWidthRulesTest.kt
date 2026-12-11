package com.kelin.app.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KelinWidthRulesTest {
    @Test
    fun tokensMatchVisualSystemAndIosCap() {
        assertEquals(393f, KelinLayout.referenceCanvasWidth.value)
        assertEquals(353f, KelinLayout.standardContentWidth.value)
        assertEquals(417f, KelinLayout.maxHostWidth.value)
        assertEquals(390f, KelinLayout.maxCardWidth.value)
        assertEquals(280f, KelinLayout.minUsableContentWidth.value)
        assertEquals(20f, KelinSpacing.pageHorizontal.value)
        assertEquals(
            listOf(360, 375, 393, 411, 430),
            KelinLayout.referenceViewportWidthsDp,
        )
        assertEquals(
            KelinLayout.referenceCanvasWidth.value + 24f,
            KelinLayout.maxHostWidth.value,
            0.01f,
        )
    }

    @Test
    fun referenceViewportsDoNotOverflowAndStayUsable() {
        for (width in KelinWidthRules.referenceViewportWidthsDp) {
            val w = width.toFloat()
            assertTrue(
                "viewport $width must not overflow",
                KelinWidthRules.doesNotOverflow(w),
            )
            val content = KelinWidthRules.contentWidth(w)
            assertTrue(
                "dock/content usable at $width (got $content)",
                content >= KelinWidthRules.minUsableContentWidthDp - 0.01f,
            )
            assertTrue(
                "content capped by standard width at $width",
                content <= KelinWidthRules.standardContentWidthDp + 0.01f,
            )
        }
    }

    @Test
    fun largeScreensCapHostAndCardWidth() {
        val wide = 600f
        assertEquals(417f, KelinWidthRules.constrainedHostWidth(wide), 0.01f)
        assertEquals(353f, KelinWidthRules.contentWidth(wide), 0.01f)
        assertEquals(353f, KelinWidthRules.cardWidth(wide), 0.01f)

        val phone430 = 430f
        assertEquals(417f, KelinWidthRules.constrainedHostWidth(phone430), 0.01f)
        assertEquals(353f, KelinWidthRules.contentWidth(phone430), 0.01f)
    }

    @Test
    fun narrowPhonesKeepGuttersWithoutNegativeContent() {
        val narrow = 360f
        val content = KelinWidthRules.contentWidth(narrow)
        // 360 - 40 gutters = 320, still under 353 standard cap.
        assertEquals(320f, content, 0.01f)
        assertTrue(KelinWidthRules.doesNotOverflow(narrow))

        val ios375 = 375f
        assertEquals(335f, KelinWidthRules.contentWidth(ios375), 0.01f)
    }

    @Test
    fun widthTagContractsExist() {
        assertEquals("kelin_constrained_host", KelinWidthTags.CONSTRAINED_HOST)
        assertEquals("kelin_standard_content", KelinWidthTags.STANDARD_CONTENT)
    }
}
