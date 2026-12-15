package com.kelin.app.feature.ask

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kelin.app.core.error.AppError
import com.kelin.app.domain.rules.V3SpiritGateCopy
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinConstrainedContentWidth
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography
import java.util.UUID

object AskTags {
    const val SPIRIT_GATE: String = "ask_spirit_gate"
    const val HOME_SCREEN: String = "ask_home"
    const val HOME_COMPOSE: String = "ask_home_compose"
    const val HOME_ALL_HISTORY: String = "ask_home_all_history"
    const val HOME_EMPTY: String = "ask_home_empty"
    const val ERROR_BANNER: String = "ask_error_banner"
    const val ERROR_RETRY: String = "ask_error_retry"
    const val INPUT_SCREEN: String = "ask_input"
    const val INPUT_FIELD: String = "ask_input_field"
    const val INPUT_SUBMIT: String = "ask_input_submit"
    const val MATCHING_SCREEN: String = "ask_matching"
    const val UNMATCHED_SCREEN: String = "ask_unmatched"
    const val DIALOGUE_SCREEN: String = "ask_dialogue"
    const val FOLLOW_INPUT: String = "ask_follow_input"
    const val FOLLOW_SEND: String = "ask_follow_send"
    const val ALL_QUESTIONS_SCREEN: String = "ask_all_questions"
    const val REVIEW_SCREEN: String = "ask_review"
    const val REVIEW_SUBMIT: String = "ask_review_submit"
    const val SPIRIT_PROFILE_SCREEN: String = "ask_spirit_profile"
    const val SPIRIT_CHAT_BUTTON: String = "ask_spirit_chat_button"
}

@Composable
internal fun AskPageHeader(
    title: String,
    onBack: (() -> Unit)? = null,
    trailingAction: Pair<String, () -> Unit>? = null,
    trailingTag: String? = null,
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
                    .clickable(role = Role.Button, onClick = onBack)
                    .padding(end = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "‹",
                    color = KelinColor.textPrimary,
                    fontSize = KelinTypography.pageTitle.size,
                    lineHeight = KelinTypography.pageTitle.lineHeight,
                )
                Text(
                    text = "返回",
                    color = KelinColor.textPrimary,
                    fontSize = KelinTypography.body.size,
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
        if (trailingAction != null) {
            TextButton(
                onClick = trailingAction.second,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .then(if (trailingTag != null) Modifier.testTag(trailingTag) else Modifier),
            ) {
                Text(
                    text = trailingAction.first,
                    color = KelinColor.textSecondary,
                    fontSize = KelinTypography.secondary.size,
                )
            }
        }
    }
}

@Composable
internal fun AskErrorBanner(
    error: AppError,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val copy = AskPresentation.errorCopy(error)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(KelinRadius.small))
            .background(KelinColor.surfaceSecondary.copy(alpha = 0.9f))
            .padding(KelinSpacing.standard)
            .testTag(AskTags.ERROR_BANNER),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = copy.message.ifBlank { copy.title },
            color = KelinColor.accentWarm,
            fontSize = KelinTypography.secondary.size,
            lineHeight = KelinTypography.secondary.lineHeight,
        )
        if (onRetry != null) {
            Text(
                text = copy.recoveryActionTitle ?: "重试",
                color = KelinColor.accent,
                fontSize = KelinTypography.secondary.size,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(role = Role.Button, onClick = onRetry)
                    .padding(vertical = 2.dp)
                    .testTag(AskTags.ERROR_RETRY),
            )
        }
    }
}

@Composable
internal fun AskQuestionCard(
    card: AskQuestionCardPresentation,
    onOpenDetail: () -> Unit,
    onOpenSpirit: ((UUID, String, Boolean) -> Unit)? = null,
    onOpenReview: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val toneColor = if (card.official) KelinColor.accentCold else KelinColor.accent
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(KelinRadius.standard))
            .background(KelinColor.surfacePrimary)
            .border(1.dp, KelinColor.borderSubtle, RoundedCornerShape(KelinRadius.standard))
            .clickable(role = Role.Button, onClick = onOpenDetail)
            .padding(KelinSpacing.standard),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(toneColor, CircleShape),
                )
                val spiritClickable = card.spiritId != null && onOpenSpirit != null
                Text(
                    text = if (spiritClickable) "${card.spiritName} ›" else card.spiritName,
                    color = toneColor,
                    fontSize = KelinTypography.secondary.size,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (spiritClickable) {
                        Modifier.clickable(role = Role.Button) {
                            onOpenSpirit?.invoke(requireNotNull(card.spiritId), card.spiritName, card.official)
                        }
                    } else {
                        Modifier
                    },
                )
                val badgeText = card.spiritMetaLine
                    .split(" · ")
                    .drop(1)
                    .joinToString(" · ")
                if (badgeText.isNotBlank()) {
                    Text(
                        text = badgeText,
                        color = if (card.official) KelinColor.textSecondary else KelinColor.primaryTint,
                        fontSize = KelinTypography.label.size,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (card.official) KelinColor.surfaceSecondary else KelinColor.accentSurface)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
            Text(
                text = "›",
                color = KelinColor.textSecondary.copy(alpha = 0.6f),
                fontSize = KelinTypography.body.size,
            )
        }

        Text(
            text = card.question,
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.body.size,
            lineHeight = KelinTypography.body.lineHeight,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!card.skillTitle.isNullOrBlank()) {
                Text(
                    text = card.skillTitle,
                    color = KelinColor.textSecondary,
                    fontSize = KelinTypography.secondary.size,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
            Spacer(Modifier.weight(1f))
            if (!card.isRated) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AskStatusBadge(label = "待评价", isRated = false)
                    if (onOpenReview != null) {
                        Text(
                            text = "去评价 →",
                            color = KelinColor.textPrimary,
                            fontSize = KelinTypography.label.size,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(KelinColor.accent)
                                .clickable(role = Role.Button, onClick = onOpenReview)
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                        )
                    }
                }
            } else {
                AskStatusBadge(label = card.statusLabel, isRated = true)
            }
        }
    }
}

@Composable
internal fun AskStatusBadge(
    label: String,
    isRated: Boolean,
    modifier: Modifier = Modifier,
) {
    val accentColor = when {
        !isRated -> KelinColor.textSecondary
        label == "满意" -> KelinColor.success
        label == "非常满意" -> KelinColor.accentWarm
        else -> KelinColor.textSecondary
    }
    val bgColor = if (isRated) accentColor.copy(alpha = 0.12f) else KelinColor.surfaceSecondary
    Text(
        text = label,
        color = accentColor,
        fontSize = KelinTypography.label.size,
        lineHeight = KelinTypography.label.lineHeight,
        modifier = modifier
            .clip(CircleShape)
            .background(bgColor)
            .then(
                if (isRated) {
                    Modifier.border(1.dp, accentColor.copy(alpha = 0.25f), CircleShape)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

@Composable
internal fun AskEmptyOrbitState(modifier: Modifier = Modifier) {
    val infinite = rememberInfiniteTransition(label = "ask_empty_orbit")
    val outerAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 40000, easing = LinearEasing),
        ),
        label = "outer_orbit",
    )
    val innerAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = -360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 28000, easing = LinearEasing),
        ),
        label = "inner_orbit",
    )
    val glowAlpha by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 0.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glow_alpha",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
            .testTag(AskTags.HOME_EMPTY),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier.size(176.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(144.dp)
                    .alpha(glowAlpha)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                KelinColor.accent.copy(alpha = 0.2f),
                                Color.Transparent,
                            ),
                        ),
                        shape = CircleShape,
                    ),
            )
            DashedOrbitRing(
                diameter = 164.dp,
                color = KelinColor.accent.copy(alpha = 0.25f),
                dash = floatArrayOf(8f, 16f),
                modifier = Modifier.rotate(outerAngle),
            )
            DashedOrbitRing(
                diameter = 132.dp,
                color = KelinColor.accentCold.copy(alpha = 0.2f),
                dash = floatArrayOf(4f, 20f),
                modifier = Modifier.rotate(innerAngle),
            )
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(KelinColor.surfacePrimary),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(KelinColor.accentSurface),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "✦",
                        color = KelinColor.accent,
                        fontSize = KelinTypography.largeTitle.size,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .offset(x = 28.dp, y = (-40).dp)
                    .size(8.dp)
                    .alpha(glowAlpha)
                    .background(KelinColor.accentCold, CircleShape),
            )
            Box(
                modifier = Modifier
                    .offset(x = (-42).dp, y = 34.dp)
                    .size(6.dp)
                    .background(KelinColor.accentWarm.copy(alpha = 0.75f), CircleShape),
            )
        }

        Text(
            text = AskPresentation.EMPTY_HOME_TITLE,
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.cardTitle.size,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = "还没问过。点提问，去找有这门本事的精灵。",
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.secondary.size,
            lineHeight = KelinTypography.secondary.lineHeight,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun AskSpiritSeedVisual(modifier: Modifier = Modifier) {
    val infinite = rememberInfiniteTransition(label = "ask_spirit_seed")
    val outerAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18000, easing = LinearEasing),
        ),
        label = "seed_outer",
    )
    val innerAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = -360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 24000, easing = LinearEasing),
        ),
        label = "seed_inner",
    )
    val coreAlpha by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 0.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "seed_core",
    )

    Box(
        modifier = modifier.size(120.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(120.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            KelinColor.accent.copy(alpha = 0.22f),
                            KelinColor.accentSurface.copy(alpha = 0.35f),
                            Color.Transparent,
                        ),
                    ),
                    shape = CircleShape,
                ),
        )
        DashedOrbitRing(
            diameter = 104.dp,
            color = KelinColor.accent.copy(alpha = 0.22f),
            dash = floatArrayOf(8f, 16f),
            modifier = Modifier.rotate(outerAngle),
        )
        DashedOrbitRing(
            diameter = 88.dp,
            color = KelinColor.primaryTint.copy(alpha = 0.16f),
            dash = floatArrayOf(4f, 12f),
            modifier = Modifier.rotate(innerAngle),
        )
        Box(
            modifier = Modifier
                .size(80.dp)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            KelinColor.accentSurface.copy(alpha = 0.5f),
                            KelinColor.surfacePrimary,
                            KelinColor.backgroundEdge,
                        ),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(KelinColor.accent.copy(alpha = 0.25f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 16.dp, height = 20.dp)
                        .alpha(coreAlpha)
                        .clip(CircleShape)
                        .background(KelinColor.primaryTint),
                )
            }
            Box(
                modifier = Modifier
                    .offset(x = 18.dp, y = (-14).dp)
                    .size(6.dp)
                    .background(KelinColor.textPrimary.copy(alpha = 0.7f), CircleShape),
            )
        }
    }
}

@Composable
internal fun DashedOrbitRing(
    diameter: Dp,
    color: Color,
    dash: FloatArray,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(diameter)) {
        drawCircle(
            color = color,
            style = Stroke(
                width = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(dash, 0f),
            ),
        )
    }
}

@Composable
internal fun AskPrimaryButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(KelinRadius.small),
        colors = ButtonDefaults.buttonColors(
            containerColor = KelinColor.accent,
            contentColor = KelinColor.textPrimary,
            disabledContainerColor = KelinColor.surfaceSecondary,
            disabledContentColor = KelinColor.textSecondary,
        ),
        modifier = modifier
            .fillMaxWidth()
            .height(KelinSize.primaryButtonHeight),
    ) {
        Text(
            text = text,
            fontSize = KelinTypography.cardTitle.size,
            lineHeight = KelinTypography.cardTitle.lineHeight,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
internal fun AskSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(KelinRadius.small),
        modifier = modifier
            .fillMaxWidth()
            .height(KelinSize.secondaryButtonHeight),
    ) {
        Text(
            text = text,
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.body.size,
        )
    }
}

@Composable
internal fun AskSpiritGateScreen(
    onStartHatch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val copy = V3SpiritGateCopy.askBlocked
    KelinConstrainedContentWidth(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(KelinColor.backgroundBase)
                .padding(horizontal = KelinSpacing.pageHorizontal)
                .testTag(AskTags.SPIRIT_GATE),
            verticalArrangement = Arrangement.spacedBy(KelinSpacing.standard, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = copy.title,
                color = KelinColor.textPrimary,
                fontSize = KelinTypography.pageTitle.size,
                lineHeight = KelinTypography.pageTitle.lineHeight,
            )
            Text(
                text = copy.message,
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.body.size,
                lineHeight = KelinTypography.body.lineHeight,
            )
            Spacer(modifier = Modifier.height(KelinSpacing.small))
            AskPrimaryButton(
                text = copy.actionTitle,
                enabled = true,
                onClick = onStartHatch,
            )
        }
    }
}
