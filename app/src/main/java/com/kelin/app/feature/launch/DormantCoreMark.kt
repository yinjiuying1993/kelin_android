package com.kelin.app.feature.launch

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.kelin.app.ui.theme.KelinColor

/**
 * Mirrors iOS `DormantCoreMark.swift`:
 * multi-layer ambient halo + slow rotating dashed ring (28s) + glowing center core dot.
 */
@Composable
internal fun DormantCoreMark(
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "dormant_core_ring")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 28_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ring_rotation",
    )

    Box(
        modifier = modifier.size(96.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(96.dp)) {
            val outerGlowRadius = 144.dp.toPx()
            val midGlowRadius = 96.dp.toPx()
            val innerGlowRadius = 72.dp.toPx()

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        KelinColor.accentSurface.copy(alpha = 0.30f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = outerGlowRadius,
                ),
                radius = outerGlowRadius,
                center = center,
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        KelinColor.accent.copy(alpha = 0.12f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = midGlowRadius,
                ),
                radius = midGlowRadius,
                center = center,
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        KelinColor.accent.copy(alpha = 0.22f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = innerGlowRadius,
                ),
                radius = innerGlowRadius,
                center = center,
            )

            rotate(degrees = rotation, pivot = center) {
                drawCircle(
                    color = KelinColor.accent.copy(alpha = 0.30f),
                    radius = 48.dp.toPx(),
                    center = center,
                    style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(2.dp.toPx(), 12.dp.toPx()),
                        ),
                    ),
                )
            }

            // Center dot halo + core
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        KelinColor.accent.copy(alpha = 0.85f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = 18.dp.toPx(),
                ),
                radius = 18.dp.toPx(),
                center = center,
            )
            drawCircle(
                color = KelinColor.textPrimary.copy(alpha = 0.92f),
                radius = 6.dp.toPx(),
                center = center,
            )
        }
    }
}
