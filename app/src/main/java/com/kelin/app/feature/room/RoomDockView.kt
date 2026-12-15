package com.kelin.app.feature.room

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelin.app.domain.model.RoomDockAction
import com.kelin.app.feature.launch.RoomTab
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinLayout
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize

internal enum class RoomDockChrome {
    ELEVATED,
    TAB_BAR,
}

private enum class DockGlyph {
    HOUSE,
    SPARKLES,
    CHAT_BUBBLE,
    BRAIN,
    WAND,
}

/**
 * 4-slot floating bottom dock matching iOS `RoomDockView`.
 */
@Composable
internal fun RoomDockView(
    selectedTab: RoomTab,
    primaryAction: RoomDockAction,
    chrome: RoomDockChrome,
    onPrimarySlotClick: () -> Unit,
    onSelectTab: (RoomTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(KelinRadius.large)
    val containerColor = when (chrome) {
        RoomDockChrome.ELEVATED -> KelinColor.surfacePrimary.copy(alpha = 0.95f)
        RoomDockChrome.TAB_BAR -> KelinColor.backgroundBase.copy(alpha = 0.88f)
    }
    val elevation = when (chrome) {
        RoomDockChrome.ELEVATED -> 16.dp
        RoomDockChrome.TAB_BAR -> 12.dp
    }

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = KelinLayout.standardContentWidth)
                .fillMaxWidth()
                .height(KelinSize.roomActionDockHeight)
                .shadow(
                    elevation = elevation,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = 0.5f),
                    spotColor = Color.Black.copy(alpha = 0.5f),
                )
                .clip(shape)
                .background(containerColor)
                .border(1.dp, KelinColor.borderSubtle, shape)
                .testTag(RoomCanvasTags.DOCK),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val primaryGlyph = when (primaryAction) {
                RoomDockAction.CHAT, RoomDockAction.SOCIAL -> DockGlyph.HOUSE
                RoomDockAction.RECALL -> DockGlyph.SPARKLES
                RoomDockAction.HISTORY -> DockGlyph.CHAT_BUBBLE
            }
            DockSlotButton(
                title = RoomDockRules.primarySlotTitle(primaryAction),
                glyph = primaryGlyph,
                highlighted = RoomDockRules.isPrimarySlotHighlighted(selectedTab, primaryAction),
                onClick = onPrimarySlotClick,
                modifier = Modifier
                    .weight(1f)
                    .testTag("room_tab_${RoomTab.ROOM.name}"),
            )

            DockDivider()

            DockSlotButton(
                title = RoomTab.CRAFT.title,
                glyph = DockGlyph.SPARKLES,
                highlighted = RoomDockRules.isTabHighlighted(selectedTab, RoomTab.CRAFT),
                onClick = { onSelectTab(RoomTab.CRAFT) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("room_tab_${RoomTab.CRAFT.name}"),
            )

            DockDivider()

            DockSlotButton(
                title = RoomTab.ASK.title,
                glyph = DockGlyph.BRAIN,
                highlighted = RoomDockRules.isTabHighlighted(selectedTab, RoomTab.ASK),
                onClick = { onSelectTab(RoomTab.ASK) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("room_tab_${RoomTab.ASK.name}"),
            )

            DockDivider()

            DockSlotButton(
                title = RoomTab.WIZARD.title,
                glyph = DockGlyph.WAND,
                highlighted = RoomDockRules.isTabHighlighted(selectedTab, RoomTab.WIZARD),
                onClick = { onSelectTab(RoomTab.WIZARD) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("room_tab_${RoomTab.WIZARD.name}"),
            )
        }
    }
}

@Composable
private fun DockDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(24.dp)
            .background(Color.White.copy(alpha = 0.05f)),
    )
}

@Composable
private fun DockSlotButton(
    title: String,
    glyph: DockGlyph,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pillShape = RoundedCornerShape(KelinRadius.small)
    val tint = if (highlighted) Color.White else KelinColor.textSecondary

    Box(
        modifier = modifier
            .fillMaxHeight()
            .heightIn(min = KelinSize.minimumTouchTarget)
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .clip(pillShape)
            .then(
                if (highlighted) {
                    Modifier
                        .background(KelinColor.accentSurface.copy(alpha = 0.42f), pillShape)
                        .border(1.dp, KelinColor.accent.copy(alpha = 0.30f), pillShape)
                } else {
                    Modifier
                },
            )
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            DockIcon(glyph = glyph, tint = tint, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = title,
                color = tint,
                fontSize = 11.sp,
                fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DockIcon(
    glyph: DockGlyph,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (glyph) {
            DockGlyph.HOUSE -> {
                val roof = Path().apply {
                    moveTo(w * 0.14f, h * 0.48f)
                    lineTo(w * 0.50f, h * 0.16f)
                    lineTo(w * 0.86f, h * 0.48f)
                }
                drawPath(roof, color = tint, style = stroke)
                val body = Path().apply {
                    moveTo(w * 0.24f, h * 0.46f)
                    lineTo(w * 0.24f, h * 0.84f)
                    lineTo(w * 0.76f, h * 0.84f)
                    lineTo(w * 0.76f, h * 0.46f)
                }
                drawPath(body, color = tint, style = stroke)
            }
            DockGlyph.SPARKLES -> {
                val star = Path().apply {
                    moveTo(w * 0.50f, h * 0.12f)
                    lineTo(w * 0.60f, h * 0.40f)
                    lineTo(w * 0.88f, h * 0.50f)
                    lineTo(w * 0.60f, h * 0.60f)
                    lineTo(w * 0.50f, h * 0.88f)
                    lineTo(w * 0.40f, h * 0.60f)
                    lineTo(w * 0.12f, h * 0.50f)
                    lineTo(w * 0.40f, h * 0.40f)
                    close()
                }
                drawPath(star, color = tint, style = stroke)
                drawCircle(color = tint, radius = w * 0.06f, center = Offset(w * 0.80f, h * 0.22f))
            }
            DockGlyph.CHAT_BUBBLE -> {
                val bubble = Path().apply {
                    moveTo(w * 0.20f, h * 0.22f)
                    lineTo(w * 0.80f, h * 0.22f)
                    lineTo(w * 0.80f, h * 0.68f)
                    lineTo(w * 0.44f, h * 0.68f)
                    lineTo(w * 0.26f, h * 0.84f)
                    lineTo(w * 0.26f, h * 0.68f)
                    lineTo(w * 0.20f, h * 0.68f)
                    close()
                }
                drawPath(bubble, color = tint, style = stroke)
            }
            DockGlyph.BRAIN -> {
                drawCircle(color = tint, radius = w * 0.30f, center = Offset(w * 0.50f, h * 0.44f), style = stroke)
                drawLine(color = tint, start = Offset(w * 0.50f, h * 0.20f), end = Offset(w * 0.50f, h * 0.68f), strokeWidth = 1.4.dp.toPx(), cap = StrokeCap.Round)
                drawLine(color = tint, start = Offset(w * 0.36f, h * 0.82f), end = Offset(w * 0.64f, h * 0.82f), strokeWidth = 1.7.dp.toPx(), cap = StrokeCap.Round)
            }
            DockGlyph.WAND -> {
                drawLine(
                    color = tint,
                    start = Offset(w * 0.20f, h * 0.80f),
                    end = Offset(w * 0.66f, h * 0.34f),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                drawCircle(color = tint, radius = w * 0.08f, center = Offset(w * 0.74f, h * 0.26f))
                drawCircle(color = tint.copy(alpha = 0.75f), radius = w * 0.05f, center = Offset(w * 0.48f, h * 0.20f))
                drawCircle(color = tint.copy(alpha = 0.75f), radius = w * 0.05f, center = Offset(w * 0.82f, h * 0.52f))
            }
        }
    }
}
