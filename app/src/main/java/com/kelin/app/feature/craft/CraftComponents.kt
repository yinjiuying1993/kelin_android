package com.kelin.app.feature.craft

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kelin.app.R
import com.kelin.app.domain.model.SpiritStage
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography

@Composable
internal fun CraftPageHeader(
    title: String,
    onBack: (() -> Unit)? = null,
    backTitle: String = "返回",
    backEnabled: Boolean = true,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = KelinSize.pageHeaderHeight)
            .padding(horizontal = KelinSpacing.pageHorizontal, vertical = 4.dp),
    ) {
        if (onBack != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .heightIn(min = KelinSize.minimumTouchTarget)
                    .clip(RoundedCornerShape(KelinRadius.small))
                    .clickable(enabled = backEnabled, role = Role.Button, onClick = onBack)
                    .padding(end = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "‹",
                    color = KelinColor.textPrimary.copy(alpha = if (backEnabled) 1f else 0.4f),
                    fontSize = KelinTypography.pageTitle.size,
                    lineHeight = KelinTypography.pageTitle.lineHeight,
                )
                Text(
                    text = backTitle,
                    color = KelinColor.textPrimary.copy(alpha = if (backEnabled) 1f else 0.4f),
                    fontSize = KelinTypography.body.size,
                    lineHeight = KelinTypography.body.lineHeight,
                )
            }
        }

        Text(
            text = title,
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.pageTitle.size,
            lineHeight = KelinTypography.pageTitle.lineHeight,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.Center),
        )

        if (trailing != null) {
            Row(
                modifier = Modifier.align(Alignment.CenterEnd),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                content = trailing,
            )
        }
    }
}

@Composable
internal fun CraftCapsuleProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 6.dp,
    trackColor: Color = KelinColor.surfaceSecondary,
    fillColor: Color = KelinColor.accent,
) {
    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(trackColor),
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .height(height)
                    .clip(CircleShape)
                    .background(fillColor),
            )
        }
    }
}

@Composable
internal fun CraftTeachPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "craft_home_teach",
) {
    Button(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(KelinSize.primaryButtonHeight)
            .testTag(testTag),
        shape = RoundedCornerShape(KelinRadius.large),
        colors = ButtonDefaults.buttonColors(
            containerColor = KelinColor.accent,
            contentColor = KelinColor.textPrimary,
        ),
    ) {
        Text(
            text = CraftHomePresentation.TEACH_ACTION,
            fontSize = KelinTypography.cardTitle.size,
            lineHeight = KelinTypography.cardTitle.lineHeight,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
internal fun CraftEmptyTeachSection(
    spiritStage: SpiritStage,
    onTeach: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "craft_empty_pulse")
    val pulseAlpha by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 0.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse_alpha",
    )
    val ringScale by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5000),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "ring_scale",
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(KelinRadius.standard))
                .background(KelinColor.surfacePrimary)
                .border(1.dp, KelinColor.borderSubtle, RoundedCornerShape(KelinRadius.standard))
                .testTag("craft_empty_teach"),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 28.dp, y = (-28).dp)
                    .size(120.dp)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                KelinColor.accent.copy(alpha = 0.14f),
                                Color.Transparent,
                            ),
                        ),
                        shape = CircleShape,
                    ),
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = KelinSpacing.standard),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 20.dp, bottom = 8.dp)
                        .size(width = 144.dp, height = 168.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(144.dp)
                            .alpha(pulseAlpha)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        KelinColor.accent.copy(alpha = 0.22f),
                                        KelinColor.accentCold.copy(alpha = 0.12f),
                                        Color.Transparent,
                                    ),
                                ),
                                shape = CircleShape,
                            ),
                    )
                    Box(
                        modifier = Modifier
                            .size(128.dp)
                            .scale(ringScale)
                            .alpha(0.4f)
                            .border(1.dp, KelinColor.accent.copy(alpha = 0.28f), CircleShape),
                    )
                    CraftGrimoireBookDrawing(
                        modifier = Modifier
                            .size(144.dp)
                            .offset(y = 10.dp),
                    )
                    Image(
                        painter = painterResource(id = spiritStageDrawable(spiritStage)),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(80.dp)
                            .offset(y = (-34).dp)
                            .clip(CircleShape)
                            .border(1.dp, KelinColor.accent.copy(alpha = 0.35f), CircleShape),
                    )
                    Box(
                        modifier = Modifier
                            .offset(x = 36.dp, y = (-44).dp)
                            .size(6.dp)
                            .alpha(pulseAlpha)
                            .background(KelinColor.accentCold, CircleShape),
                    )
                    Box(
                        modifier = Modifier
                            .offset(x = (-42).dp, y = 18.dp)
                            .size(4.dp)
                            .alpha(pulseAlpha)
                            .background(KelinColor.accent, CircleShape),
                    )
                }

                Text(
                    text = CraftHomePresentation.EMPTY_BODY,
                    color = KelinColor.textSecondary,
                    fontSize = KelinTypography.secondary.size,
                    lineHeight = KelinTypography.secondary.lineHeight,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )

                Row(
                    modifier = Modifier
                        .padding(top = 12.dp, bottom = 16.dp)
                        .clip(CircleShape)
                        .background(KelinColor.surfaceSecondary.copy(alpha = 0.45f))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .alpha(pulseAlpha)
                            .background(KelinColor.accent.copy(alpha = 0.7f), CircleShape),
                    )
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        CraftTeachPrimaryButton(
            onClick = onTeach,
            testTag = "craft_empty_teach_button",
        )
    }
}

private fun spiritStageDrawable(stage: SpiritStage): Int = when (stage) {
    SpiritStage.WHELP -> R.drawable.room_spirit_whelp
    SpiritStage.FORMED -> R.drawable.room_spirit_formed
    SpiritStage.AWAKE -> R.drawable.room_spirit_awake
}

/**
 * 1:1 Compose port of iOS `CraftGrimoireBookDrawing` (viewBox 0..160).
 */
@Composable
internal fun CraftGrimoireBookDrawing(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.aspectRatio(1f)) {
        val factor = minOf(size.width, size.height) / 160f
        scale(scaleX = factor, scaleY = factor, pivot = Offset.Zero) {
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to Color(0xFF8C7CFF).copy(alpha = 0.45f),
                        0.5f to Color(0xFF73B8D4).copy(alpha = 0.2f),
                        1f to Color(0xFF8C7CFF).copy(alpha = 0f),
                    ),
                    center = Offset(80f, 102f),
                    radius = 42f,
                ),
                radius = 42f,
                center = Offset(80f, 102f),
            )

            drawCover(left = true)
            drawCover(left = false)
            fillPage(pageGleamLeft112(), opacity = 0.7f, left = true)
            fillPage(pageGleamRight112(), opacity = 0.7f, left = false)
            fillPage(pageGleamLeft108(), opacity = 0.9f, left = true)
            fillPage(pageGleamRight108(), opacity = 0.9f, left = false)
            drawTopPage(left = true)
            drawTopPage(left = false)

            val spine = Path().apply {
                moveTo(78f, 92f)
                lineTo(82f, 92f)
                lineTo(82f, 124f)
                lineTo(81f, 123f)
                lineTo(79f, 123f)
                lineTo(78f, 124f)
                close()
            }
            drawPath(spine, color = Color(0xFF17132D))

            drawRibbon()
            drawArcLines(left = true)
            drawArcLines(left = false)

            drawCircle(Color(0xFFF2B86B).copy(alpha = 0.85f), radius = 2.2f, center = Offset(80f, 86f))
            drawCircle(Color(0xFF73B8D4).copy(alpha = 0.7f), radius = 1.4f, center = Offset(66f, 78f))
            drawCircle(Color(0xFFC7BFFF).copy(alpha = 0.75f), radius = 1.6f, center = Offset(94f, 77f))

            val star = Path().apply {
                moveTo(80f, 72f)
                lineTo(81.2f, 75.2f)
                lineTo(84.4f, 76.4f)
                lineTo(81.2f, 77.6f)
                lineTo(80f, 80.8f)
                lineTo(78.8f, 77.6f)
                lineTo(75.6f, 76.4f)
                lineTo(78.8f, 75.2f)
                close()
            }
            drawPath(star, color = Color.White.copy(alpha = 0.85f))
        }
    }
}

private fun DrawScope.drawCover(left: Boolean) {
    val path = if (left) coverLeftPath() else coverRightPath()
    drawPath(
        path = path,
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF2B244D), Color(0xFF18152B), Color(0xFF0F0D1C)),
            start = if (left) Offset(0f, 48f) else Offset(160f, 48f),
            end = if (left) Offset(160f, 160f) else Offset(0f, 160f),
        ),
    )
    drawPath(path, color = KelinColor.accent.copy(alpha = 0.4f), style = Stroke(width = 1f))
}

private fun coverLeftPath() = Path().apply {
    moveTo(24f, 116f)
    cubicTo(44f, 114f, 66f, 119f, 79f, 126f)
    lineTo(79f, 104f)
    cubicTo(66f, 97f, 44f, 92f, 24f, 94f)
    close()
}

private fun coverRightPath() = Path().apply {
    moveTo(136f, 116f)
    cubicTo(116f, 114f, 94f, 119f, 81f, 126f)
    lineTo(81f, 104f)
    cubicTo(94f, 97f, 116f, 92f, 136f, 94f)
    close()
}

private fun DrawScope.fillPage(path: Path, opacity: Float, left: Boolean) {
    drawPath(
        path = path,
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFF323B52).copy(alpha = opacity),
                Color(0xFF202638).copy(alpha = opacity),
                Color(0xFF161A26).copy(alpha = opacity),
            ),
            start = if (left) Offset.Zero else Offset(160f, 0f),
            end = if (left) Offset(160f, 160f) else Offset.Zero,
        ),
    )
}

private fun pageGleamLeft112() = Path().apply {
    moveTo(27f, 112f)
    cubicTo(46f, 110f, 66f, 115f, 78f, 122f)
    lineTo(78f, 101f)
    cubicTo(66f, 94f, 46f, 89f, 27f, 91f)
    close()
}

private fun pageGleamRight112() = Path().apply {
    moveTo(133f, 112f)
    cubicTo(114f, 110f, 94f, 115f, 82f, 122f)
    lineTo(82f, 101f)
    cubicTo(94f, 94f, 114f, 89f, 133f, 91f)
    close()
}

private fun pageGleamLeft108() = Path().apply {
    moveTo(30f, 108f)
    cubicTo(50f, 106f, 67f, 111f, 78f, 118f)
    lineTo(78f, 97f)
    cubicTo(67f, 90f, 50f, 85f, 30f, 87f)
    close()
}

private fun pageGleamRight108() = Path().apply {
    moveTo(130f, 108f)
    cubicTo(110f, 106f, 93f, 111f, 82f, 118f)
    lineTo(82f, 97f)
    cubicTo(93f, 90f, 110f, 85f, 130f, 87f)
    close()
}

private fun DrawScope.drawTopPage(left: Boolean) {
    val path = if (left) {
        Path().apply {
            moveTo(33f, 104f)
            cubicTo(52f, 101f, 70f, 106f, 79f, 113f)
            lineTo(79f, 91f)
            cubicTo(70f, 84f, 52f, 79f, 33f, 82f)
            close()
        }
    } else {
        Path().apply {
            moveTo(127f, 104f)
            cubicTo(108f, 101f, 90f, 106f, 81f, 113f)
            lineTo(81f, 91f)
            cubicTo(90f, 84f, 108f, 79f, 127f, 82f)
            close()
        }
    }
    drawPath(
        path = path,
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF434168), Color(0xFF282442), Color(0xFF1C1932)),
            start = if (left) Offset(16f, 16f) else Offset(144f, 16f),
            end = if (left) Offset(144f, 144f) else Offset(16f, 144f),
        ),
    )
    drawPath(path, color = Color(0xFFC7BFFF).copy(alpha = 0.35f), style = Stroke(width = 0.8f))
}

private fun DrawScope.drawRibbon() {
    val ribbon = Path().apply {
        moveTo(80f, 89f)
        lineTo(80f, 134f)
        cubicTo(80f, 136f, 78f, 138f, 76f, 137f)
        lineTo(73f, 135f)
        lineTo(70f, 137f)
        cubicTo(69f, 137f, 68f, 136f, 68f, 135f)
        lineTo(70f, 100f)
        close()
    }
    drawPath(
        path = ribbon,
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFC7BFFF), KelinColor.accent, Color(0xFF6253CD)),
            start = Offset(80f, 89f),
            end = Offset(80f, 137f),
        ),
    )
    drawPath(ribbon, color = Color(0xFFE5DEFF).copy(alpha = 0.6f), style = Stroke(width = 0.6f))
}

private fun DrawScope.drawArcLines(left: Boolean) {
    val specs = if (left) {
        listOf(
            floatArrayOf(42f, 89f, 71f, 93f, 0.4f),
            floatArrayOf(44f, 94f, 71f, 98f, 0.28f),
            floatArrayOf(47f, 99f, 71f, 103f, 0.2f),
        )
    } else {
        listOf(
            floatArrayOf(118f, 89f, 89f, 93f, 0.4f),
            floatArrayOf(116f, 94f, 89f, 98f, 0.28f),
            floatArrayOf(113f, 99f, 89f, 103f, 0.2f),
        )
    }
    val dash = PathEffect.dashPathEffect(floatArrayOf(1f, 4f), 0f)
    for (spec in specs) {
        val line = Path().apply {
            moveTo(spec[0], spec[1])
            quadraticTo((spec[0] + spec[2]) / 2f, spec[1] - 4f, spec[2], spec[3])
        }
        drawPath(
            path = line,
            color = KelinColor.accent.copy(alpha = spec[4]),
            style = Stroke(width = 1.2f, cap = StrokeCap.Round, pathEffect = dash),
        )
    }
}
