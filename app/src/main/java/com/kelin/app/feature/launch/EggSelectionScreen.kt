package com.kelin.app.feature.launch

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
import androidx.compose.ui.unit.sp
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinLayout
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography

internal object EggSelectionTags {
    const val SCREEN = "egg_selection_screen"
    const val BACK_BUTTON = "egg_selection_back"
    const val SUBMIT_BUTTON = "egg_selection_submit"
    const val HINT_TEXT = "egg_selection_hint"
    const val ERROR_BANNER = "egg_selection_error"
    const val RETRY_BUTTON = "egg_selection_retry"
    fun card(option: EggSelectionOption): String = "egg_card_${option.name.lowercase()}"
}

/**
 * Mirrors iOS `EggSelectionView.swift`:
 * top back bar, headline/subtitle, animated temperature radial glow behind 3 `SpiritEggCard`s,
 * gesture hint row, primary CTA "碰一碰它", permanent-choice caption, and inline retry banner.
 */
@Composable
internal fun EggSelectionScreen(
    selectedOption: EggSelectionOption,
    onSelectOption: (EggSelectionOption) -> Unit,
    onBackToAgreement: () -> Unit,
    onSubmit: () -> Unit,
    isSubmitting: Boolean,
    errorMessage: String?,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val animatedGlowColor by animateColorAsState(
        targetValue = selectedOption.accentColor.copy(alpha = selectedOption.glowAlpha),
        animationSpec = tween(durationMillis = 700, easing = EaseOut),
        label = "egg_glow_color",
    )

    KelinScreenBackground(
        modifier = modifier.testTag(EggSelectionTags.SCREEN),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar matching iOS KelinPageHeader(onBack:)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = KelinSize.pageHeaderHeight)
                    .padding(horizontal = KelinSpacing.pageHorizontal),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(KelinSize.minimumTouchTarget)
                        .clip(RoundedCornerShape(KelinRadius.small))
                        .clickable(enabled = !isSubmitting, role = Role.Button, onClick = onBackToAgreement)
                        .semantics { contentDescription = "返回协议" }
                        .testTag(EggSelectionTags.BACK_BUTTON),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    BackChevronIcon(
                        color = KelinColor.textPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            // Title block
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = KelinSpacing.pageHorizontal)
                    .padding(top = KelinSpacing.small),
                horizontalAlignment = Alignment.Start,
            ) {
                Text(
                    text = "这枚蛋还没有性格",
                    color = KelinColor.textPrimary,
                    fontSize = KelinTypography.largeTitle.size,
                    lineHeight = KelinTypography.largeTitle.lineHeight,
                )
                Text(
                    text = "温度只决定它最初靠近你的方式",
                    color = KelinColor.textSecondary,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }

            // Center area: radial glow + 3 egg cards + hint row
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(240.dp)) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(animatedGlowColor, Color.Transparent),
                            center = center,
                            radius = size.minDimension * 0.5f,
                        ),
                        radius = size.minDimension * 0.5f,
                        center = center,
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = KelinSpacing.pageHorizontal),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(KelinSpacing.largeSection),
                ) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = KelinLayout.standardContentWidth)
                            .fillMaxWidth()
                            .selectableGroup()
                            .semantics { contentDescription = "选择蛋温" },
                        horizontalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
                    ) {
                        EggSelectionOption.entries.forEach { option ->
                            SpiritEggCard(
                                option = option,
                                isSelected = selectedOption == option,
                                onClick = {
                                    if (!isSubmitting) onSelectOption(option)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag(EggSelectionTags.card(option)),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.heightIn(min = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TouchHintIcon(
                            color = KelinColor.textSecondary,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = selectedOption.hint,
                            color = KelinColor.textSecondary,
                            fontSize = KelinTypography.secondary.size,
                            lineHeight = KelinTypography.secondary.lineHeight,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag(EggSelectionTags.HINT_TEXT),
                        )
                    }
                }
            }

            // Bottom CTA + caption + failure banner
            Column(
                modifier = Modifier
                    .widthIn(max = KelinLayout.standardContentWidth)
                    .fillMaxWidth()
                    .padding(horizontal = KelinSpacing.pageHorizontal)
                    .padding(bottom = KelinSpacing.standard),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
            ) {
                val shape = RoundedCornerShape(KelinRadius.small)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(KelinSize.primaryButtonHeight)
                        .clip(shape)
                        .background(KelinColor.accent)
                        .clickable(enabled = !isSubmitting, role = Role.Button, onClick = onSubmit)
                        .alpha(if (isSubmitting) 0.92f else 1f)
                        .testTag(EggSelectionTags.SUBMIT_BUTTON),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSubmitting) {
                        KelinLoadingDots(color = KelinColor.textPrimary)
                    } else {
                        Text(
                            text = "碰一碰它",
                            color = KelinColor.textPrimary,
                            fontSize = KelinTypography.body.size,
                            lineHeight = KelinTypography.body.lineHeight,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                Text(
                    text = "以后不能重新选择蛋温",
                    color = KelinColor.textSecondary,
                    fontSize = KelinTypography.secondary.size,
                    lineHeight = KelinTypography.secondary.lineHeight,
                )

                if (errorMessage != null) {
                    Row(
                        modifier = Modifier
                            .padding(top = KelinSpacing.small)
                            .testTag(EggSelectionTags.ERROR_BANNER),
                        horizontalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = errorMessage,
                            color = KelinColor.danger,
                            fontSize = KelinTypography.secondary.size,
                            lineHeight = KelinTypography.secondary.lineHeight,
                        )
                        Text(
                            text = "再试一次",
                            color = KelinColor.textPrimary,
                            fontSize = KelinTypography.secondary.size,
                            lineHeight = KelinTypography.secondary.lineHeight,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clickable(enabled = !isSubmitting, role = Role.Button, onClick = onRetry)
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                .testTag(EggSelectionTags.RETRY_BUTTON),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BackChevronIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val path = Path().apply {
            moveTo(size.width * 0.65f, size.height * 0.18f)
            lineTo(size.width * 0.30f, size.height * 0.50f)
            lineTo(size.width * 0.65f, size.height * 0.82f)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(
                width = 2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}

@Composable
private fun TouchHintIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val stroke = 1.3.dp.toPx()
        drawCircle(
            color = color.copy(alpha = 0.55f),
            radius = size.minDimension * 0.44f,
            style = Stroke(width = stroke),
        )
        drawCircle(
            color = color,
            radius = size.minDimension * 0.18f,
        )
    }
}
