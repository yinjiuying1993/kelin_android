package com.kelin.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography

object KelinPageHeaderTags {
    const val HEADER = "kelin_page_header"
    const val BACK = "kelin_page_header_back"
    const val TITLE = "kelin_page_header_title"
}

/**
 * Shared page header matching iOS `KelinPageHeader`:
 * left accent back button, centered page title, optional trailing action.
 */
@Composable
fun KelinPageHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    backTitle: String? = null,
    backAccessibilityLabel: String? = null,
    backEnabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
) {
    KelinPageHeader(
        onBack = onBack,
        modifier = modifier,
        backTitle = backTitle,
        backAccessibilityLabel = backAccessibilityLabel,
        backEnabled = backEnabled,
        trailing = trailing,
        titleContent = {
            Text(
                text = title,
                color = KelinColor.textPrimary,
                fontSize = KelinTypography.pageTitle.size,
                lineHeight = KelinTypography.pageTitle.lineHeight,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .semantics { heading() }
                    .testTag(KelinPageHeaderTags.TITLE),
            )
        },
    )
}

/**
 * Shared page header with a custom centered title slot (e.g. SpiritChat peer capsule).
 */
@Composable
fun KelinPageHeader(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    backTitle: String? = null,
    backAccessibilityLabel: String? = null,
    backEnabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
    titleContent: @Composable () -> Unit,
) {
    val resolvedBackLabel = backAccessibilityLabel
        ?: backTitle?.let { "返回$it" }
        ?: "返回"

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(KelinSize.pageHeaderHeight)
            .padding(horizontal = KelinSpacing.pageHorizontal)
            .testTag(KelinPageHeaderTags.HEADER),
    ) {
        Box(
            modifier = Modifier.align(Alignment.Center),
            contentAlignment = Alignment.Center,
        ) {
            titleContent()
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            KelinBackButton(
                title = backTitle,
                accessibilityLabel = resolvedBackLabel,
                enabled = backEnabled,
                onClick = onBack,
            )
            Spacer(modifier = Modifier.weight(1f))
            if (trailing != null) {
                Box(
                    modifier = Modifier.heightIn(min = KelinSize.minimumTouchTarget),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    trailing()
                }
            }
        }
    }
}

@Composable
fun KelinBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    accessibilityLabel: String = "返回",
    enabled: Boolean = true,
) {
    Row(
        modifier = modifier
            .widthIn(min = KelinSize.minimumTouchTarget)
            .heightIn(min = KelinSize.minimumTouchTarget)
            .alpha(if (enabled) 1f else 0.4f)
            .semantics { contentDescription = accessibilityLabel }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .testTag(KelinPageHeaderTags.BACK),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (title == null) 0.dp else 2.dp),
    ) {
        Canvas(modifier = Modifier.size(16.dp)) {
            val stroke = 2.dp.toPx()
            val midY = size.height / 2f
            val leftX = size.width * 0.28f
            val rightX = size.width * 0.72f
            val topY = size.height * 0.16f
            val bottomY = size.height * 0.84f
            drawLine(
                color = KelinColor.accent,
                start = Offset(rightX, topY),
                end = Offset(leftX, midY),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = KelinColor.accent,
                start = Offset(leftX, midY),
                end = Offset(rightX, bottomY),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
        if (title != null) {
            Text(
                text = title,
                color = KelinColor.accent,
                fontSize = 16.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
            )
        }
    }
}
