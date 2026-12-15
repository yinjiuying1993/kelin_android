package com.kelin.app.feature.spiritchat

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.kelin.app.ui.components.KelinRemoteImage
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinTypography
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Circular spirit avatar matching iOS `SpiritChatAvatar`.
 * Loads remote `avatarUrl` via [KelinRemoteImage] and falls back to the iOS twin-eye placeholder.
 */
@Composable
internal fun SpiritChatAvatar(
    avatarUrl: String?,
    highlighted: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    showUnreadDot: Boolean = false,
) {
    val eyeDiameter = if (size > 36.dp) 5.dp else 3.dp
    val eyeSpacing = if (size > 36.dp) 8.dp else 4.dp

    Box(modifier = modifier.size(size)) {
        KelinRemoteImage(
            url = avatarUrl,
            contentDescription = null,
            modifier = Modifier
                .size(size)
                .clip(CircleShape),
            placeholder = {
                Box(
                    modifier = Modifier
                        .size(size)
                        .background(if (highlighted) KelinColor.accentSurface else KelinColor.surfaceSecondary),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(eyeSpacing),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(eyeDiameter)
                                .clip(CircleShape)
                                .background(Color.White),
                        )
                        Box(
                            modifier = Modifier
                                .size(eyeDiameter)
                                .clip(CircleShape)
                                .background(Color.White),
                        )
                    }
                }
            },
        )
        if (showUnreadDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(KelinColor.accent)
                    .border(width = 2.dp, color = KelinColor.surfacePrimary, shape = CircleShape),
            )
        }
    }
}

/**
 * Glowing unread count pill matching iOS `SpiritChatListView` (`99+` cap + accent halo).
 */
@Composable
internal fun SpiritChatUnreadPill(
    text: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .drawBehind {
                val radius = maxOf(size.width, size.height) * 0.9f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            KelinColor.accent.copy(alpha = 0.45f),
                            KelinColor.accent.copy(alpha = 0f),
                        ),
                        center = center,
                        radius = radius,
                    ),
                    radius = radius,
                    center = center,
                )
            }
            .shadow(
                elevation = 6.dp,
                shape = CircleShape,
                ambientColor = KelinColor.accent.copy(alpha = 0.45f),
                spotColor = KelinColor.accent.copy(alpha = 0.45f),
            )
            .widthIn(min = 20.dp)
            .clip(CircleShape)
            .background(KelinColor.accent)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.label.size,
            lineHeight = KelinTypography.label.lineHeight,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

/**
 * Trailing swipe-to-reveal destructive delete row mirroring iOS
 * `.swipeActions(edge: .trailing, allowsFullSwipe: false)`.
 */
@Composable
internal fun SwipeToRevealDeleteRow(
    onRequestDelete: () -> Unit,
    modifier: Modifier = Modifier,
    actionWidth: Dp = 80.dp,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val revealWidthPx = with(density) { actionWidth.toPx() }
    val offsetX = remember { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(KelinRadius.standard)),
    ) {
        // Revealed trailing delete action
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(actionWidth)
                .fillMaxHeight()
                .clip(RoundedCornerShape(KelinRadius.standard))
                .background(KelinColor.danger)
                .clickable(role = Role.Button) {
                    coroutineScope.launch { offsetX.animateTo(0f) }
                    onRequestDelete()
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "删除",
                color = KelinColor.textPrimary,
                fontSize = KelinTypography.body.size,
                fontWeight = FontWeight.Medium,
            )
        }

        // Foreground row content
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = rememberDraggableState { delta ->
                        val next = (offsetX.value + delta).coerceIn(-revealWidthPx, 0f)
                        coroutineScope.launch { offsetX.snapTo(next) }
                    },
                    onDragStopped = { velocity ->
                        val shouldReveal = offsetX.value < -revealWidthPx * 0.45f || velocity < -600f
                        coroutineScope.launch {
                            offsetX.animateTo(if (shouldReveal) -revealWidthPx else 0f)
                        }
                    },
                ),
        ) {
            content()
        }
    }
}

/**
 * Small broken-heart icon mirroring iOS `heart.slash` (12pt) for unavailable spirits.
 */
@Composable
internal fun SpiritBrokenHeartIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(12.dp)) {
        val w = size.width
        val h = size.height
        val heart = Path().apply {
            moveTo(w * 0.5f, h * 0.86f)
            cubicTo(w * 0.14f, h * 0.62f, w * 0.06f, h * 0.36f, w * 0.24f, h * 0.20f)
            cubicTo(w * 0.36f, h * 0.10f, w * 0.48f, h * 0.18f, w * 0.5f, h * 0.30f)
            cubicTo(w * 0.52f, h * 0.18f, w * 0.64f, h * 0.10f, w * 0.76f, h * 0.20f)
            cubicTo(w * 0.94f, h * 0.36f, w * 0.86f, h * 0.62f, w * 0.5f, h * 0.86f)
            close()
        }
        drawPath(
            path = heart,
            color = tint,
            style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round),
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.14f, h * 0.14f),
            end = Offset(w * 0.86f, h * 0.86f),
            strokeWidth = 1.2.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

/**
 * Star-orbit empty illustration mirroring iOS `SpiritChatListView.emptyMark` + `SpiritChatEmptyMark`.
 */
@Composable
internal fun SpiritChatEmptyMark(
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "spirit_chat_empty_float")
    val floatOffsetDp by transition.animateFloat(
        initialValue = 0f,
        targetValue = -6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3800, easing = EaseInOut),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "spirit_chat_empty_offset",
    )

    Box(
        modifier = modifier.size(200.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Soft ambient glow behind the disc (mirrors blurred 168pt accent circle)
        Canvas(modifier = Modifier.size(200.dp)) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        KelinColor.accent.copy(alpha = 0.24f),
                        KelinColor.accent.copy(alpha = 0.08f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = size.minDimension * 0.5f,
                ),
                radius = size.minDimension * 0.5f,
                center = center,
            )
        }

        Canvas(
            modifier = Modifier
                .size(200.dp)
                .offset(y = floatOffsetDp.dp),
        ) {
            val s = size.width / 400f
            fun pt(x: Float, y: Float) = Offset(x * s, y * s)

            // Outer radial glow (20..380)
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to KelinColor.accent.copy(alpha = 0.32f),
                        0.5f to KelinColor.accentSurface.copy(alpha = 0.18f),
                        1f to KelinColor.backgroundBase.copy(alpha = 0f),
                    ),
                    center = pt(200f, 200f),
                    radius = 180f * s,
                ),
                radius = 180f * s,
                center = pt(200f, 200f),
            )

            // Inner dashed star-orbit (52..348)
            drawOval(
                color = KelinColor.accent.copy(alpha = 0.45f),
                topLeft = pt(52f, 52f),
                size = Size(296f * s, 296f * s),
                style = Stroke(
                    width = 1.2f * s,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f * s, 8f * s)),
                ),
            )

            // Outer dotted star-orbit (38..362)
            drawOval(
                color = KelinColor.accent.copy(alpha = 0.28f),
                topLeft = pt(38f, 38f),
                size = Size(324f * s, 324f * s),
                style = Stroke(
                    width = 0.8f * s,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(1f * s, 14f * s)),
                ),
            )

            // Center disc (74..326)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        KelinColor.surfaceSecondary,
                        KelinColor.surfacePrimary,
                        KelinColor.backgroundBase,
                    ),
                    center = pt(160f, 150f),
                    radius = 140f * s,
                ),
                radius = 126f * s,
                center = pt(200f, 200f),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.08f),
                radius = 126f * s,
                center = pt(200f, 200f),
                style = Stroke(width = 1.5f * s),
            )
            drawCircle(
                color = KelinColor.accent.copy(alpha = 0.25f),
                radius = 126f * s,
                center = pt(200f, 200f),
                style = Stroke(width = 1f * s),
            )

            // Speech bubble silhouette
            val bubble = Path().apply {
                moveTo(148f * s, 182f * s)
                cubicTo(148f * s, 142f * s, 176f * s, 118f * s, 214f * s, 118f * s)
                cubicTo(252f * s, 118f * s, 278f * s, 142f * s, 278f * s, 182f * s)
                cubicTo(278f * s, 204f * s, 266f * s, 222f * s, 246f * s, 233f * s)
                lineTo(248f * s, 255f * s)
                lineTo(222f * s, 243f * s)
                cubicTo(219f * s, 244f * s, 216f * s, 244f * s, 214f * s, 244f * s)
                cubicTo(176f * s, 244f * s, 148f * s, 220f * s, 148f * s, 182f * s)
                close()
            }
            drawPath(bubble, color = KelinColor.backgroundCenter.copy(alpha = 0.92f))
            drawPath(
                bubble,
                color = KelinColor.primaryTint.copy(alpha = 0.55f),
                style = Stroke(width = 2f * s),
            )

            // Glowing spirit core inside bubble
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White,
                        KelinColor.primaryTint,
                        KelinColor.accent,
                        KelinColor.accentSurface.copy(alpha = 0f),
                    ),
                    center = pt(200f, 172f),
                    radius = 36f * s,
                ),
                topLeft = pt(179f, 150f),
                size = Size(68f * s, 60f * s),
            )

            // Three typing dots
            for (x in floatArrayOf(195f, 213f, 231f)) {
                drawCircle(
                    color = Color.White,
                    radius = 3.2f * s,
                    center = pt(x, 180f),
                )
            }

            // Top-right 4-point star
            val star = Path().apply {
                moveTo(268f * s, 111f * s)
                quadraticTo(269f * s, 123f * s, 283f * s, 126f * s)
                quadraticTo(269f * s, 129f * s, 268f * s, 141f * s)
                quadraticTo(267f * s, 129f * s, 253f * s, 126f * s)
                quadraticTo(267f * s, 123f * s, 268f * s, 111f * s)
                close()
            }
            drawPath(star, color = KelinColor.textPrimary)

            // Bottom-left spark
            val spark = Path().apply {
                moveTo(132f * s, 232f * s)
                quadraticTo(132.5f * s, 238.5f * s, 140f * s, 240f * s)
                quadraticTo(132.5f * s, 241.5f * s, 132f * s, 248f * s)
                quadraticTo(131.5f * s, 241.5f * s, 124f * s, 240f * s)
                quadraticTo(131.5f * s, 238.5f * s, 132f * s, 232f * s)
                close()
            }
            drawPath(spark, color = KelinColor.accentCold.copy(alpha = 0.8f))
        }
    }
}
