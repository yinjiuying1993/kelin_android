package com.kelin.app.feature.launch

import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinSpacing

internal object HatchTransitionTags {
    const val OVERLAY = "hatch_transition_overlay"
    const val INCUBATING_EGG = "incubating_egg_view"
}

/**
 * Mirrors iOS `IncubatingEggView.swift`:
 * gently floating 160x200dp dark oval egg with ambient violet aura, specular highlight,
 * inner bottom violet glow, glowing violet crack path, and ground shadow.
 */
@Composable
internal fun IncubatingEggView(
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "incubating_egg_float")
    val floatOffsetDp by transition.animateFloat(
        initialValue = 0f,
        targetValue = -3.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = EaseInOut),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "float_offset",
    )

    Box(
        modifier = modifier
            .height(240.dp)
            .testTag(HatchTransitionTags.INCUBATING_EGG),
        contentAlignment = Alignment.Center,
    ) {
        // Ambient aura behind egg
        Canvas(modifier = Modifier.size(256.dp)) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        KelinColor.accent.copy(alpha = 0.14f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = size.minDimension * 0.5f,
                ),
                radius = size.minDimension * 0.5f,
                center = center,
            )
        }

        // Floating egg + ground shadow
        Box(
            modifier = Modifier.offset(y = floatOffsetDp.dp),
            contentAlignment = Alignment.Center,
        ) {
            // Ground shadow
            Canvas(
                modifier = Modifier
                    .offset(y = 108.dp)
                    .size(width = 112.dp, height = 20.dp),
            ) {
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.60f),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = size.width * 0.5f,
                    ),
                )
            }

            // 160x200dp egg shell with violet crack
            Canvas(modifier = Modifier.size(width = 160.dp, height = 200.dp)) {
                val ovalRect = Rect(Offset.Zero, size)
                val eggPath = Path().apply { addOval(ovalRect) }

                clipPath(eggPath) {
                    // Deep dark shell vertical gradient
                    drawOval(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF21293B).copy(alpha = 0.90f),
                                Color(0xFF141726).copy(alpha = 0.95f),
                                Color(0xFF0A0D17),
                            ),
                            startY = 0f,
                            endY = size.height,
                        ),
                        topLeft = Offset.Zero,
                        size = size,
                    )

                    // Inner bottom violet glow
                    val glowCenter = Offset(size.width * 0.5f, size.height * 0.72f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                KelinColor.accent.copy(alpha = 0.45f),
                                KelinColor.accentPressed.copy(alpha = 0.20f),
                                Color.Transparent,
                            ),
                            center = glowCenter,
                            radius = 68.dp.toPx(),
                        ),
                        radius = 68.dp.toPx(),
                        center = glowCenter,
                    )

                    // Top-left rotated sheen ellipse
                    rotate(degrees = -22f, pivot = Offset(size.width * 0.35f, size.height * 0.16f)) {
                        drawOval(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.25f),
                                    Color.Transparent,
                                ),
                                start = Offset(16.dp.toPx(), 8.dp.toPx()),
                                end = Offset(96.dp.toPx(), 56.dp.toPx()),
                            ),
                            topLeft = Offset(16.dp.toPx(), 8.dp.toPx()),
                            size = Size(80.dp.toPx(), 48.dp.toPx()),
                        )
                    }

                    // VioletCrackShape matching iOS bezier path
                    val midX = size.width / 2f
                    val crackPath = Path().apply {
                        moveTo(midX, size.height * 0.34f)
                        quadraticTo(
                            midX + 10.dp.toPx(),
                            size.height * 0.43f,
                            midX + 5.dp.toPx(),
                            size.height * 0.51f,
                        )
                        lineTo(midX + 2.dp.toPx(), size.height * 0.59f)
                        quadraticTo(
                            midX - 2.dp.toPx(),
                            size.height * 0.65f,
                            midX + 10.dp.toPx(),
                            size.height * 0.71f,
                        )
                        moveTo(midX + 2.dp.toPx(), size.height * 0.51f)
                        quadraticTo(
                            midX - 6.dp.toPx(),
                            size.height * 0.545f,
                            midX - 9.dp.toPx(),
                            size.height * 0.57f,
                        )
                    }

                    // Glow halo behind crack
                    drawPath(
                        path = crackPath,
                        color = KelinColor.accent.copy(alpha = 0.65f),
                        style = Stroke(
                            width = 4.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )
                    // Crisp white core crack line
                    drawPath(
                        path = crackPath,
                        color = Color.White.copy(alpha = 0.95f),
                        style = Stroke(
                            width = 1.2.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )
                }

                // Shell outer border
                drawOval(
                    color = Color.White.copy(alpha = 0.08f),
                    topLeft = Offset.Zero,
                    size = size,
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
        }
    }
}

/**
 * Mirrors iOS `HatchTransitionOverlay.swift`:
 * translucent dark scrim with `IncubatingEggView` + `KelinLoadingDots`, fading out smoothly as the egg cracks open.
 */
@Composable
internal fun HatchTransitionOverlay(
    fadingOut: Boolean,
    modifier: Modifier = Modifier,
) {
    val eggAlpha by animateFloatAsState(
        targetValue = if (fadingOut) 0f else 1f,
        animationSpec = tween(durationMillis = 1000, easing = EaseOut),
        label = "hatch_transition_alpha",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.35f))
            .semantics { contentDescription = "孵化中" }
            .testTag(HatchTransitionTags.OVERLAY),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(KelinSpacing.section),
        ) {
            IncubatingEggView(modifier = Modifier.alpha(eggAlpha))
            KelinLoadingDots()
        }
    }
}
