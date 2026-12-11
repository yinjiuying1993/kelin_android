package com.kelin.app.ui.theme

import androidx.compose.ui.graphics.Color
import com.kelin.app.domain.model.VitalityTone
import org.junit.Assert.assertEquals
import org.junit.Test

class DesignTokensTest {
    @Test
    fun colorTokensMatchVisualSpecification() {
        assertEquals(Color(0xFF10131B), KelinColor.backgroundBase)
        assertEquals(Color(0xFF171B28), KelinColor.backgroundCenter)
        assertEquals(Color(0xFF0E1118), KelinColor.backgroundEdge)
        assertEquals(Color(0xFF181D2A), KelinColor.surfacePrimary)
        assertEquals(Color(0xFF202638), KelinColor.surfaceSecondary)
        assertEquals(Color(0xFFF2F4F8), KelinColor.textPrimary)
        assertEquals(Color(0xFF9BA5B8), KelinColor.textSecondary)
        assertEquals(Color(0xFF8C7CFF), KelinColor.accent)
        assertEquals(Color(0xFF7465E8), KelinColor.accentPressed)
        assertEquals(Color(0xFF2B2750), KelinColor.accentSurface)
        assertEquals(Color(0xFF2B039C), KelinColor.onPrimary)
        assertEquals(Color(0xFFC7BFFF), KelinColor.primaryTint)
        assertEquals(Color(0xFFF2B86B), KelinColor.accentWarm)
        assertEquals(Color(0xFF73B8D4), KelinColor.accentCold)
        assertEquals(Color(0xFF7BC8A4), KelinColor.success)
        assertEquals(Color(0xFFDB6B78), KelinColor.danger)
    }

    @Test
    fun spacingRadiusAndSizeTokensMatchVisualSpecification() {
        assertEquals(4, KelinSpacing.xSmall.value.toInt())
        assertEquals(8, KelinSpacing.small.value.toInt())
        assertEquals(12, KelinSpacing.compact.value.toInt())
        assertEquals(16, KelinSpacing.standard.value.toInt())
        assertEquals(20, KelinSpacing.pageHorizontal.value.toInt())
        assertEquals(24, KelinSpacing.section.value.toInt())
        assertEquals(32, KelinSpacing.largeSection.value.toInt())

        assertEquals(14, KelinRadius.small.value.toInt())
        assertEquals(18, KelinRadius.standard.value.toInt())
        assertEquals(24, KelinRadius.large.value.toInt())

        assertEquals(44, KelinSize.minimumTouchTarget.value.toInt())
        assertEquals(52, KelinSize.primaryButtonHeight.value.toInt())
        assertEquals(48, KelinSize.inputMinimumHeight.value.toInt())
        assertEquals(32, KelinSize.filterChipHeight.value.toInt())
        assertEquals(72, KelinSize.roomActionDockHeight.value.toInt())
        assertEquals(20, KelinIconSize.standard.value.toInt())
        assertEquals(22, KelinIconSize.navigation.value.toInt())
        assertEquals(36, KelinIconSize.emptyState.value.toInt())
        assertEquals(353, KelinLayout.standardContentWidth.value.toInt())
        assertEquals(393, KelinLayout.referenceCanvasWidth.value.toInt())
        assertEquals(417, KelinLayout.maxHostWidth.value.toInt())
        assertEquals(390, KelinLayout.maxCardWidth.value.toInt())
        assertEquals(listOf(360, 375, 393, 411, 430), KelinLayout.referenceViewportWidthsDp)
    }

    @Test
    fun typographyMetricsMatchVisualSpecification() {
        assertEquals(28, KelinTypography.largeTitle.size.value.toInt())
        assertEquals(34, KelinTypography.largeTitle.lineHeight.value.toInt())
        assertEquals(20, KelinTypography.pageTitle.size.value.toInt())
        assertEquals(15, KelinTypography.body.size.value.toInt())
        assertEquals(21, KelinTypography.body.lineHeight.value.toInt())
        assertEquals(12, KelinTypography.label.size.value.toInt())
        assertEquals(16, KelinTypography.label.lineHeight.value.toInt())
    }

    @Test
    fun vitalityToneTokensUseBrandColors() {
        assertEquals(KelinColor.textSecondary, VitalityToneTokens.color(VitalityTone.NEUTRAL))
        assertEquals(KelinColor.accentWarm, VitalityToneTokens.color(VitalityTone.WARM))
        assertEquals(KelinColor.accentCold, VitalityToneTokens.color(VitalityTone.COLD))
        assertEquals(KelinColor.danger, VitalityToneTokens.color(VitalityTone.CAUTION))
        assertEquals(KelinColor.success, VitalityToneTokens.color(VitalityTone.POSITIVE))
    }
}
