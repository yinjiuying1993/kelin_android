package com.kelin.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelin.app.domain.model.VitalityTone

/**
 * Product visual tokens from `0_kelin/3_ui/01_visual_design_system.md`.
 * Dark-only; do not invent alternate brand palettes in Feature screens.
 */
object KelinColor {
    val backgroundBase = Color(0xFF10131B)
    val backgroundCenter = Color(0xFF171B28)
    val backgroundEdge = Color(0xFF0E1118)
    val surfacePrimary = Color(0xFF181D2A)
    val surfaceSecondary = Color(0xFF202638)
    val textPrimary = Color(0xFFF2F4F8)
    val textSecondary = Color(0xFF9BA5B8)
    val accent = Color(0xFF8C7CFF)
    val accentPressed = Color(0xFF7465E8)
    val accentSurface = Color(0xFF2B2750)
    val onPrimary = Color(0xFF2B039C)
    val primaryTint = Color(0xFFC7BFFF)
    val accentWarm = Color(0xFFF2B86B)
    val accentCold = Color(0xFF73B8D4)
    val success = Color(0xFF7BC8A4)
    val danger = Color(0xFFDB6B78)
    val borderSubtle = Color.White.copy(alpha = 0.08f)
}

object KelinSpacing {
    val xSmall: Dp = 4.dp
    val small: Dp = 8.dp
    val compact: Dp = 12.dp
    val standard: Dp = 16.dp
    val pageHorizontal: Dp = 20.dp
    val section: Dp = 24.dp
    val largeSection: Dp = 32.dp
}

object KelinRadius {
    val small: Dp = 14.dp
    val standard: Dp = 18.dp
    val large: Dp = 24.dp
}

object KelinSize {
    val minimumTouchTarget: Dp = 44.dp
    val pageHeaderHeight: Dp = 48.dp
    val primaryButtonHeight: Dp = 52.dp
    val secondaryButtonHeight: Dp = 44.dp
    val inputMinimumHeight: Dp = 48.dp
    val settingsRowHeight: Dp = 52.dp
    val filterChipHeight: Dp = 32.dp
    val roomActionDockHeight: Dp = 72.dp
}

object KelinIconSize {
    val standard: Dp = 20.dp
    val navigation: Dp = 22.dp
    val emptyState: Dp = 36.dp
}

object KelinLayout {
    /** Design canvas width from visual system (393 × 852). */
    val referenceCanvasWidth: Dp = 393.dp

    /** Content width on the reference canvas (pageHorizontal × 2 deducted). */
    val standardContentWidth: Dp = 353.dp

    /**
     * Large-screen host cap: referenceCanvas + 24 (iOS kelinConstrainedContentWidth).
     * Prevents Dock / cards from stretching endlessly on tablets / foldables.
     */
    val maxHostWidth: Dp = 417.dp

    /** Optional card cap mentioned in acceptance notes for wide phones. */
    val maxCardWidth: Dp = 390.dp

    /** iOS acceptance band + common Android portrait widths (dp). */
    val referenceViewportWidthsDp: List<Int> = listOf(360, 375, 393, 411, 430)

    val minUsableContentWidth: Dp = 280.dp
}

data class KelinTypeStyle(
    val size: TextUnit,
    val lineHeight: TextUnit,
)

object KelinTypography {
    val largeTitle = KelinTypeStyle(size = 28.sp, lineHeight = 34.sp)
    val pageTitle = KelinTypeStyle(size = 20.sp, lineHeight = 25.sp)
    val cardTitle = KelinTypeStyle(size = 17.sp, lineHeight = 22.sp)
    val body = KelinTypeStyle(size = 15.sp, lineHeight = 21.sp)
    val secondary = KelinTypeStyle(size = 13.sp, lineHeight = 18.sp)
    val label = KelinTypeStyle(size = 12.sp, lineHeight = 16.sp)
}

object VitalityToneTokens {
    fun color(tone: VitalityTone): Color = when (tone) {
        VitalityTone.NEUTRAL -> KelinColor.textSecondary
        VitalityTone.WARM -> KelinColor.accentWarm
        VitalityTone.COLD -> KelinColor.accentCold
        VitalityTone.CAUTION -> KelinColor.danger
        VitalityTone.POSITIVE -> KelinColor.success
    }
}
