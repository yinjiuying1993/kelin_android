package com.kelin.app.feature.launch

import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelin.app.R
import com.kelin.app.core.error.AppError
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinLayout
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography

internal object LaunchGateTags {
    const val SCREEN = "launch_gate_screen"
    const val LOADING_DOTS = "launch_gate_loading_dots"
    const val STATUS_CARD = "launch_gate_status_card"
    const val RETRY_BUTTON = "launch_gate_retry_button"
}

internal sealed interface LaunchGatePhase {
    data object Loading : LaunchGatePhase
    data class RecoverableError(val error: AppError) : LaunchGatePhase
}

/** Shared radial background matching iOS `.kelinScreenBackground()`. */
@Composable
internal fun KelinScreenBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val density = LocalDensity.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(KelinColor.backgroundBase)
            .drawBehind {
                val radiusPx = with(density) { 520.dp.toPx() }
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            KelinColor.backgroundCenter,
                            KelinColor.backgroundBase,
                            KelinColor.backgroundEdge,
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.38f),
                        radius = radiusPx,
                    ),
                )
            },
        content = content,
    )
}

/**
 * Mirrors iOS `LaunchGateView.swift`:
 * radial background, ambient breathing particles, 280dp LaunchMark with dual breathing halo,
 * brand copy, and footer (3 breathing dots or `KelinStatusCard` recovery card).
 */
@Composable
internal fun LaunchGateScreen(
    phase: LaunchGatePhase,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val markSide = 280.dp
    val markCenterOffset = (-60).dp
    val transition = rememberInfiniteTransition(label = "launch_gate_breath")
    val haloProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2100, easing = EaseInOut),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "halo_progress",
    )

    KelinScreenBackground(
        modifier = modifier.testTag(LaunchGateTags.SCREEN),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val width = maxWidth
            val height = maxHeight
            val markCenterY = height / 2f + markCenterOffset

            // Ambient particles (exact relative positions from iOS LaunchGateView)
            AmbientParticle(KelinColor.primaryTint, 2.dp, 2000, 0, width * 0.22f, height * 0.18f)
            AmbientParticle(KelinColor.accent, 1.5.dp, 2750, 1200, width * 0.81f, height * 0.32f)
            AmbientParticle(KelinColor.accentCold, 2.dp, 3000, 2100, width * 0.14f, height * 0.58f)
            AmbientParticle(KelinColor.primaryTint, 1.5.dp, 2400, 800, width * 0.75f, height * 0.68f)
            AmbientParticle(KelinColor.primaryTint, 1.dp, 1750, 2600, width * 0.68f, height * 0.42f)

            // Spirit mark centered at (width / 2, markCenterY)
            Box(
                modifier = Modifier
                    .size(markSide)
                    .offset(
                        x = (width - markSide) / 2f,
                        y = markCenterY - markSide / 2f,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                val outerAlpha = 0.08f + (0.18f - 0.08f) * haloProgress
                val innerAlpha = 0.14f + (0.28f - 0.14f) * haloProgress
                Canvas(modifier = Modifier.size(markSide)) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                KelinColor.accent.copy(alpha = outerAlpha),
                                Color.Transparent,
                            ),
                            center = center,
                            radius = size.minDimension * 0.5f,
                        ),
                        radius = size.minDimension * 0.5f,
                        center = center,
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                KelinColor.primaryTint.copy(alpha = innerAlpha),
                                Color.Transparent,
                            ),
                            center = center,
                            radius = size.minDimension * 0.36f,
                        ),
                        radius = size.minDimension * 0.36f,
                        center = center,
                    )
                }

                Image(
                    painter = painterResource(id = R.drawable.launch_mark),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(markSide),
                )

                LaunchParticleDot(
                    color = KelinColor.primaryTint,
                    diameter = 3.dp,
                    durationMillis = 1900,
                    delayMillis = 200,
                    modifier = Modifier.offset(x = 86.dp, y = (-118).dp),
                )
                LaunchParticleDot(
                    color = KelinColor.accentCold,
                    diameter = 2.dp,
                    durationMillis = 1200,
                    delayMillis = 400,
                    modifier = Modifier.offset(x = (-78).dp, y = 94.dp),
                )
            }

            // Brand copy positioned below the spirit mark
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = markCenterY + markSide / 2f + KelinSpacing.largeSection)
                    .padding(horizontal = KelinSpacing.pageHorizontal),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
            ) {
                Text(
                    text = "寄灵",
                    color = KelinColor.textPrimary,
                    fontSize = KelinTypography.largeTitle.size,
                    lineHeight = KelinTypography.largeTitle.lineHeight,
                    letterSpacing = 2.2.sp,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "相处，会在身上留下痕迹",
                    color = KelinColor.textSecondary.copy(alpha = 0.9f),
                    fontSize = KelinTypography.body.size,
                    lineHeight = KelinTypography.body.lineHeight,
                    letterSpacing = 0.6.sp,
                    textAlign = TextAlign.Center,
                )
            }

            // Bottom footer: status card or loading dots + tagline
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = KelinSpacing.standard),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(KelinSpacing.section),
            ) {
                when (phase) {
                    LaunchGatePhase.Loading -> {
                        KelinLoadingDots(
                            spacing = 10.dp,
                            modifier = Modifier.testTag(LaunchGateTags.LOADING_DOTS),
                        )
                    }
                    is LaunchGatePhase.RecoverableError -> {
                        KelinStatusCard(
                            copy = ErrorCopy.app(phase.error),
                            onRecovery = onRetry,
                            modifier = Modifier
                                .padding(horizontal = KelinSpacing.pageHorizontal)
                                .widthIn(max = KelinLayout.standardContentWidth)
                                .testTag(LaunchGateTags.STATUS_CARD),
                        )
                    }
                }

                Text(
                    text = "心智伴生 · 独特灵体",
                    color = KelinColor.textSecondary.copy(alpha = 0.7f),
                    fontSize = KelinTypography.label.size,
                    lineHeight = KelinTypography.label.lineHeight,
                    letterSpacing = 1.9.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun AmbientParticle(
    color: Color,
    diameter: Dp,
    durationMillis: Int,
    delayMillis: Int,
    x: Dp,
    y: Dp,
) {
    LaunchParticleDot(
        color = color,
        diameter = diameter,
        durationMillis = durationMillis,
        delayMillis = delayMillis,
        modifier = Modifier.offset(x = x - diameter / 2f, y = y - diameter / 2f),
    )
}

@Composable
internal fun LaunchParticleDot(
    color: Color,
    diameter: Dp,
    durationMillis: Int,
    delayMillis: Int,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "particle")
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = EaseInOut),
            repeatMode = RepeatMode.Reverse,
            initialStartOffset = StartOffset(delayMillis),
        ),
        label = "particle_alpha",
    )
    Box(
        modifier = modifier
            .size(diameter)
            .alpha(alpha)
            .clip(CircleShape)
            .background(color),
    )
}

/** Three slow breathing accent dots matching iOS `KelinLoadingDots`. */
@Composable
internal fun KelinLoadingDots(
    modifier: Modifier = Modifier,
    spacing: Dp = KelinSpacing.small,
    dotSize: Dp = 6.dp,
    color: Color = KelinColor.accent,
) {
    Row(
        modifier = modifier.semantics { contentDescription = "正在加载" },
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LaunchParticleDot(color = color, diameter = dotSize, durationMillis = 800, delayMillis = 0)
        LaunchParticleDot(color = color, diameter = dotSize, durationMillis = 800, delayMillis = 350)
        LaunchParticleDot(color = color, diameter = dotSize, durationMillis = 800, delayMillis = 700)
    }
}

/** Standard failure status card matching iOS `KelinStatusCard`. */
@Composable
internal fun KelinStatusCard(
    copy: ErrorCopy,
    onRecovery: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(KelinRadius.standard))
            .background(KelinColor.surfacePrimary)
            .border(1.dp, KelinColor.borderSubtle, RoundedCornerShape(KelinRadius.standard))
            .padding(KelinSpacing.standard),
        verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(KelinSpacing.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WarningCircleIcon(
                color = KelinColor.danger,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = copy.title,
                color = KelinColor.textPrimary,
                fontSize = KelinTypography.cardTitle.size,
                lineHeight = KelinTypography.cardTitle.lineHeight,
                fontWeight = FontWeight.Medium,
            )
        }

        Text(
            text = copy.message,
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.body.size,
            lineHeight = KelinTypography.body.lineHeight,
        )

        val actionTitle = copy.recoveryActionTitle ?: "再试一次"
        if (onRecovery != null) {
            Button(
                onClick = onRecovery,
                shape = RoundedCornerShape(KelinRadius.small),
                colors = ButtonDefaults.buttonColors(
                    containerColor = KelinColor.accent,
                    contentColor = KelinColor.textPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(KelinSize.primaryButtonHeight)
                    .heightIn(min = KelinSize.minimumTouchTarget)
                    .testTag(LaunchGateTags.RETRY_BUTTON),
            ) {
                Text(
                    text = actionTitle,
                    fontSize = KelinTypography.body.size,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun WarningCircleIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val stroke = 1.6.dp.toPx()
        drawCircle(
            color = color,
            radius = size.minDimension / 2f - stroke / 2f,
            style = Stroke(width = stroke),
        )
        drawLine(
            color = color,
            start = Offset(center.x, size.height * 0.28f),
            end = Offset(center.x, size.height * 0.56f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = color,
            radius = stroke * 0.65f,
            center = Offset(center.x, size.height * 0.72f),
        )
    }
}
