package com.kelin.app.feature.memory

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelin.app.domain.model.MemorySymbol
import com.kelin.app.domain.model.MemoryTimelineItem
import com.kelin.app.domain.model.MemoryTypeTint
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinIconSize
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography

/** Layout tokens matching iOS `MemoryLayout`. */
object MemoryLayout {
    val headerHeight: Dp = KelinSize.pageHeaderHeight
    val filterChipHeight: Dp = KelinSize.filterChipHeight
    val emptyActionWidth: Dp = 180.dp
    val emptyActionHeight: Dp = 48.dp
    val iconWell: Dp = 36.dp
    val timelineGutter: Dp = 24.dp
    val cardRadius: Dp = 18.dp
    val timelineLineWidth: Dp = 2.dp
    val timelineLineLeading: Dp = 10.dp
    val timelineDotOuterSize: Dp = 22.dp
    val timelineDotInnerSize: Dp = 10.dp
    val timelineDotTopOffset: Dp = 10.dp
}

/**
 * 1:1 Compose implementation of iOS `MemoryTimelineCard` with continuous left rail.
 */
@Composable
internal fun MemoryTimelineCard(
    item: MemoryTimelineItem,
    dayTitle: String?,
    isFirst: Boolean,
    isLast: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accentColor = memoryTintColor(item.tint)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                if (!(isFirst && isLast)) {
                    val lineWidthPx = MemoryLayout.timelineLineWidth.toPx()
                    val lineLeftPx = MemoryLayout.timelineLineLeading.toPx()
                    val dotCenterYPx =
                        (MemoryLayout.timelineDotTopOffset + MemoryLayout.timelineDotOuterSize / 2).toPx()
                    val startY = if (isFirst) dotCenterYPx else 0f
                    val endY = if (isLast) dotCenterYPx else size.height
                    if (endY > startY) {
                        drawRect(
                            color = KelinColor.surfaceSecondary,
                            topLeft = Offset(lineLeftPx, startY),
                            size = Size(lineWidthPx, endY - startY),
                        )
                    }
                }
            }
            .padding(bottom = if (isLast) 0.dp else KelinSpacing.section),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = MemoryLayout.timelineGutter),
            verticalArrangement = Arrangement.spacedBy(KelinSpacing.small),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = dayTitle ?: " ",
                    color = KelinColor.textSecondary,
                    fontSize = KelinTypography.label.size,
                    lineHeight = KelinTypography.label.lineHeight,
                    modifier = Modifier.alpha(if (dayTitle == null) 0f else 1f),
                )
                Spacer(modifier = Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(KelinColor.accentSurface.copy(alpha = 0.3f))
                        .padding(horizontal = KelinSpacing.small, vertical = 3.dp),
                ) {
                    Text(
                        text = item.typeTitle,
                        color = accentColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = KelinSize.minimumTouchTarget)
                    .clip(RoundedCornerShape(MemoryLayout.cardRadius))
                    .background(KelinColor.surfacePrimary)
                    .semantics {
                        contentDescription = "${item.memory.summary}，影响 · ${item.impactTitle}"
                    }
                    .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                    .padding(KelinSpacing.standard)
                    .testTag("memory_card_${item.id}"),
                horizontalArrangement = Arrangement.spacedBy(KelinSpacing.standard),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(MemoryLayout.iconWell)
                        .clip(RoundedCornerShape(KelinRadius.small))
                        .background(KelinColor.accentSurface),
                    contentAlignment = Alignment.Center,
                ) {
                    MemorySymbolIcon(
                        symbol = item.symbol,
                        tint = accentColor,
                        modifier = Modifier.size(KelinIconSize.standard),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "“${item.memory.summary}”",
                        color = KelinColor.textPrimary,
                        fontSize = KelinTypography.cardTitle.size,
                        lineHeight = KelinTypography.cardTitle.lineHeight,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "影响 · ${item.impactTitle}",
                        color = KelinColor.textSecondary,
                        fontSize = KelinTypography.secondary.size,
                        lineHeight = KelinTypography.secondary.lineHeight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Canvas(modifier = Modifier.size(14.dp)) {
                    val stroke = 1.8.dp.toPx()
                    val midY = size.height / 2f
                    val leftX = size.width * 0.30f
                    val rightX = size.width * 0.72f
                    val topY = size.height * 0.16f
                    val bottomY = size.height * 0.84f
                    drawLine(
                        color = KelinColor.textSecondary,
                        start = Offset(leftX, topY),
                        end = Offset(rightX, midY),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = KelinColor.textSecondary,
                        start = Offset(rightX, midY),
                        end = Offset(leftX, bottomY),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = 0.dp, y = MemoryLayout.timelineDotTopOffset)
                .size(MemoryLayout.timelineDotOuterSize),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(MemoryLayout.timelineDotOuterSize)
                    .clip(CircleShape)
                    .background(KelinColor.backgroundBase),
            )
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.22f)),
            )
            Box(
                modifier = Modifier
                    .size(MemoryLayout.timelineDotInnerSize)
                    .clip(CircleShape)
                    .background(accentColor),
            )
        }
    }
}

@Composable
private fun MemorySymbolIcon(
    symbol: MemorySymbol,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        when (symbol) {
            MemorySymbol.DIAMOND -> {
                val path = Path().apply {
                    moveTo(w * 0.5f, h * 0.10f)
                    lineTo(w * 0.88f, h * 0.5f)
                    lineTo(w * 0.5f, h * 0.90f)
                    lineTo(w * 0.12f, h * 0.5f)
                    close()
                }
                drawPath(path = path, color = tint)
            }
            MemorySymbol.SPARKLES -> {
                fun starPath(cx: Float, cy: Float, outer: Float, inner: Float): Path =
                    Path().apply {
                        moveTo(cx, cy - outer)
                        lineTo(cx + inner, cy - inner)
                        lineTo(cx + outer, cy)
                        lineTo(cx + inner, cy + inner)
                        lineTo(cx, cy + outer)
                        lineTo(cx - inner, cy + inner)
                        lineTo(cx - outer, cy)
                        lineTo(cx - inner, cy - inner)
                        close()
                    }
                drawPath(starPath(w * 0.44f, h * 0.54f, w * 0.34f, w * 0.11f), color = tint)
                drawPath(starPath(w * 0.78f, h * 0.24f, w * 0.16f, w * 0.055f), color = tint)
            }
            MemorySymbol.PEOPLE -> {
                // Primary person
                drawCircle(color = tint, radius = w * 0.16f, center = Offset(w * 0.38f, h * 0.32f))
                val primaryBody = Path().apply {
                    moveTo(w * 0.12f, h * 0.84f)
                    quadraticTo(w * 0.12f, h * 0.56f, w * 0.38f, h * 0.56f)
                    quadraticTo(w * 0.64f, h * 0.56f, w * 0.64f, h * 0.84f)
                    close()
                }
                drawPath(primaryBody, color = tint)
                // Secondary person
                drawCircle(color = tint.copy(alpha = 0.8f), radius = w * 0.13f, center = Offset(w * 0.70f, h * 0.38f))
                val secondaryBody = Path().apply {
                    moveTo(w * 0.58f, h * 0.84f)
                    quadraticTo(w * 0.58f, h * 0.60f, w * 0.74f, h * 0.60f)
                    quadraticTo(w * 0.90f, h * 0.60f, w * 0.90f, h * 0.84f)
                    close()
                }
                drawPath(secondaryBody, color = tint.copy(alpha = 0.8f))
            }
            MemorySymbol.CIRCLE -> {
                drawCircle(color = tint, radius = w * 0.32f, center = Offset(w * 0.5f, h * 0.5f))
                drawCircle(
                    color = tint.copy(alpha = 0.35f),
                    radius = w * 0.42f,
                    center = Offset(w * 0.5f, h * 0.5f),
                    style = Stroke(width = 1.2.dp.toPx()),
                )
            }
        }
    }
}

internal fun memoryTintColor(tint: MemoryTypeTint): Color =
    when (tint) {
        MemoryTypeTint.ACCENT -> KelinColor.accent
        MemoryTypeTint.COLD -> KelinColor.accentCold
        MemoryTypeTint.WARM -> KelinColor.accentWarm
        MemoryTypeTint.SUCCESS -> KelinColor.success
        MemoryTypeTint.SECONDARY -> KelinColor.textSecondary
    }
