package com.kelin.app.ui.theme

/**
 * A4-T05: width strategy aligned with iOS 375–430 band,
 * plus common Android portrait widths (360 / 411).
 *
 * Values are density-independent dp numbers for pure JVM tests.
 */
object KelinWidthRules {
    val pageHorizontalDp: Float = KelinSpacing.pageHorizontal.value
    val standardContentWidthDp: Float = KelinLayout.standardContentWidth.value
    val maxHostWidthDp: Float = KelinLayout.maxHostWidth.value
    val maxCardWidthDp: Float = KelinLayout.maxCardWidth.value
    val minUsableContentWidthDp: Float = KelinLayout.minUsableContentWidth.value
    val referenceViewportWidthsDp: List<Int> = KelinLayout.referenceViewportWidthsDp

    /** Outer host max width: never exceed screen, cap at maxHostWidth on large screens. */
    fun constrainedHostWidth(viewportWidthDp: Float): Float =
        minOf(viewportWidthDp, maxHostWidthDp)

    /**
     * Inner content / dock usable width after page gutters,
     * also capped by standardContentWidth (353).
     */
    fun contentWidth(viewportWidthDp: Float): Float {
        val host = constrainedHostWidth(viewportWidthDp)
        val afterGutter = (host - pageHorizontalDp * 2).coerceAtLeast(0f)
        return minOf(afterGutter, standardContentWidthDp)
    }

    fun cardWidth(viewportWidthDp: Float): Float =
        minOf(contentWidth(viewportWidthDp), maxCardWidthDp)

    fun doesNotOverflow(viewportWidthDp: Float): Boolean {
        val host = constrainedHostWidth(viewportWidthDp)
        val content = contentWidth(viewportWidthDp)
        return host <= viewportWidthDp + 0.01f &&
            content <= host + 0.01f &&
            content >= minUsableContentWidthDp - 0.01f
    }
}
