package com.kelin.app.feature.memory

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinIconSize
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography

object MemoryEmptyTags {
    const val ROOT = "memory_empty_state"
    const val TITLE = "memory_empty_title"
    const val MESSAGE = "memory_empty_message"
    const val ACTION = "memory_empty_action"
    const val FILTER_EMPTY = "memory_filter_empty"
    const val OFFLINE_BANNER = "memory_offline_banner"
    const val ERROR_BANNER = "memory_error_banner"
}

/**
 * 1:1 Compose implementation of iOS `MemoryEmptyStateView` / `KelinEmptyState` (.tile).
 */
@Composable
fun MemoryEmptyStateView(
    copy: ErrorCopy,
    onTalk: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = KelinSpacing.pageHorizontal)
            .testTag(MemoryEmptyTags.ROOT),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val tileShape = RoundedCornerShape(16.dp)
        Box(
            modifier = Modifier
                .size(64.dp)
                .shadow(elevation = 6.dp, shape = tileShape)
                .clip(tileShape)
                .background(KelinColor.surfacePrimary)
                .border(1.dp, Color.White.copy(alpha = 0.1f), tileShape),
            contentAlignment = Alignment.Center,
        ) {
            StackedLayersIcon(
                color = KelinColor.accent.copy(alpha = 0.6f),
                modifier = Modifier.size(KelinIconSize.emptyState),
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = copy.title,
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.pageTitle.size,
            lineHeight = KelinTypography.pageTitle.lineHeight,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag(MemoryEmptyTags.TITLE),
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = copy.message,
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.secondary.size,
            lineHeight = KelinTypography.secondary.lineHeight,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .widthIn(max = 280.dp)
                .testTag(MemoryEmptyTags.MESSAGE),
        )

        val action = copy.recoveryActionTitle
        if (action != null && onTalk != null) {
            Spacer(modifier = Modifier.height(KelinSpacing.section))
            Row(
                modifier = Modifier
                    .widthIn(min = 200.dp)
                    .heightIn(min = KelinSize.minimumTouchTarget)
                    .clip(RoundedCornerShape(12.dp))
                    .background(KelinColor.accent)
                    .semantics { contentDescription = action }
                    .clickable(role = Role.Button, onClick = onTalk)
                    .padding(horizontal = KelinSpacing.standard, vertical = 10.dp)
                    .testTag(MemoryEmptyTags.ACTION),
                horizontalArrangement = Arrangement.spacedBy(KelinSpacing.small, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SpeechBubbleIcon(
                    color = KelinColor.textPrimary,
                    modifier = Modifier.size(17.dp),
                )
                Text(
                    text = action,
                    color = KelinColor.textPrimary,
                    fontSize = KelinTypography.body.size,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
fun MemoryFilterEmptyView(
    copy: ErrorCopy,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = KelinSpacing.largeSection, start = KelinSpacing.pageHorizontal, end = KelinSpacing.pageHorizontal)
            .testTag(MemoryEmptyTags.FILTER_EMPTY),
        contentAlignment = Alignment.TopCenter,
    ) {
        Text(
            text = copy.message,
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.secondary.size,
            lineHeight = KelinTypography.secondary.lineHeight,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun MemoryBanner(
    copy: ErrorCopy,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(KelinColor.surfaceSecondary)
            .padding(
                horizontal = KelinSpacing.pageHorizontal,
                vertical = KelinSpacing.compact,
            )
            .testTag(testTag),
    ) {
        Text(
            text = copy.message,
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.secondary.size,
        )
    }
}

@Composable
private fun StackedLayersIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

        val topLayer = Path().apply {
            moveTo(w * 0.5f, h * 0.14f)
            lineTo(w * 0.86f, h * 0.34f)
            lineTo(w * 0.5f, h * 0.54f)
            lineTo(w * 0.14f, h * 0.34f)
            close()
        }
        drawPath(topLayer, color = color, style = stroke)

        val middleLayer = Path().apply {
            moveTo(w * 0.14f, h * 0.52f)
            lineTo(w * 0.5f, h * 0.72f)
            lineTo(w * 0.86f, h * 0.52f)
        }
        drawPath(middleLayer, color = color, style = stroke)

        val bottomLayer = Path().apply {
            moveTo(w * 0.14f, h * 0.68f)
            lineTo(w * 0.5f, h * 0.88f)
            lineTo(w * 0.86f, h * 0.68f)
        }
        drawPath(bottomLayer, color = color, style = stroke)
    }
}

@Composable
private fun SpeechBubbleIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.08f, h * 0.12f),
            size = Size(w * 0.84f, h * 0.62f),
            cornerRadius = CornerRadius(w * 0.24f, w * 0.24f),
        )
        val tail = Path().apply {
            moveTo(w * 0.26f, h * 0.70f)
            lineTo(w * 0.16f, h * 0.90f)
            lineTo(w * 0.44f, h * 0.72f)
            close()
        }
        drawPath(tail, color = color)
    }
}
