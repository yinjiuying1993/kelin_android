package com.kelin.app.feature.ask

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = KelinSize.pageHeaderHeight)
            .padding(horizontal = KelinSpacing.pageHorizontal, vertical = KelinSpacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            Text(
                text = "返回",
                color = KelinColor.textPrimary,
                fontSize = KelinTypography.body.size,
                modifier = Modifier
                    .clip(RoundedCornerShape(KelinRadius.small))
                    .clickable(role = Role.Button, onClick = onBack)
                    .padding(horizontal = KelinSpacing.small, vertical = KelinSpacing.xSmall),
            )
        }
        Text(
            text = title,
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.pageTitle.size,
            lineHeight = KelinTypography.pageTitle.lineHeight,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(start = if (onBack != null) KelinSpacing.small else 0.dp),
        )
        if (trailingAction != null) {
            TextButton(
                onClick = trailingAction.second,
                modifier = if (trailingTag != null) Modifier.testTag(trailingTag) else Modifier,
            ) {
                Text(
                    text = trailingAction.first,
                    color = KelinColor.primaryTint,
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
            .background(KelinColor.surfaceSecondary)
            .border(1.dp, KelinColor.danger.copy(alpha = 0.4f), RoundedCornerShape(KelinRadius.small))
            .padding(KelinSpacing.compact)
            .testTag(AskTags.ERROR_BANNER),
        verticalArrangement = Arrangement.spacedBy(KelinSpacing.xSmall),
    ) {
        Text(
            text = copy.title,
            color = KelinColor.danger,
            fontSize = KelinTypography.secondary.size,
            lineHeight = KelinTypography.secondary.lineHeight,
        )
        Text(
            text = copy.message,
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.secondary.size,
            lineHeight = KelinTypography.secondary.lineHeight,
        )
        if (onRetry != null) {
            TextButton(
                onClick = onRetry,
                modifier = Modifier.testTag(AskTags.ERROR_RETRY),
            ) {
                Text(
                    text = copy.recoveryActionTitle ?: "重试",
                    color = KelinColor.primaryTint,
                )
            }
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
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(KelinRadius.standard))
            .background(KelinColor.surfacePrimary)
            .border(1.dp, KelinColor.borderSubtle, RoundedCornerShape(KelinRadius.standard))
            .clickable(role = Role.Button, onClick = onOpenDetail)
            .padding(KelinSpacing.standard),
        verticalArrangement = Arrangement.spacedBy(KelinSpacing.small),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val spiritClickable = card.spiritId != null && onOpenSpirit != null
            Text(
                text = card.spiritMetaLine,
                color = if (spiritClickable) KelinColor.primaryTint else KelinColor.textSecondary,
                fontSize = KelinTypography.secondary.size,
                lineHeight = KelinTypography.secondary.lineHeight,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (spiritClickable) {
                            Modifier.clickable(role = Role.Button) {
                                onOpenSpirit?.invoke(requireNotNull(card.spiritId), card.spiritName, card.official)
                            }
                        } else {
                            Modifier
                        },
                    ),
            )
            AskStatusBadge(
                label = card.statusLabel,
                isRated = card.isRated,
            )
        }
        Text(
            text = card.question,
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.body.size,
            lineHeight = KelinTypography.body.lineHeight,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = card.skillTitle?.let { "技能：$it" }.orEmpty(),
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.label.size,
                lineHeight = KelinTypography.label.lineHeight,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (!card.isRated && onOpenReview != null) {
                Text(
                    text = "去评价",
                    color = KelinColor.accentWarm,
                    fontSize = KelinTypography.label.size,
                    modifier = Modifier
                        .clip(RoundedCornerShape(KelinRadius.small))
                        .clickable(role = Role.Button, onClick = onOpenReview)
                        .padding(horizontal = KelinSpacing.small, vertical = KelinSpacing.xSmall),
                )
            }
        }
    }
}

@Composable
internal fun AskStatusBadge(
    label: String,
    isRated: Boolean,
) {
    val bg = if (isRated) KelinColor.surfaceSecondary else KelinColor.accentSurface
    val fg = if (isRated) KelinColor.success else KelinColor.accentWarm
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(KelinRadius.small))
            .background(bg)
            .padding(horizontal = KelinSpacing.small, vertical = KelinSpacing.xSmall),
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = KelinTypography.label.size,
            lineHeight = KelinTypography.label.lineHeight,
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
        shape = RoundedCornerShape(KelinRadius.standard),
        colors = ButtonDefaults.buttonColors(
            containerColor = KelinColor.accent,
            contentColor = KelinColor.textPrimary,
            disabledContainerColor = KelinColor.surfaceSecondary,
            disabledContentColor = KelinColor.textSecondary,
        ),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = KelinSize.primaryButtonHeight),
    ) {
        Text(text = text, fontSize = KelinTypography.body.size)
    }
}

@Composable
internal fun AskSecondaryButton(
    text: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(KelinRadius.standard),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = KelinSize.secondaryButtonHeight),
    ) {
        Text(
            text = text,
            color = if (enabled) KelinColor.textPrimary else KelinColor.textSecondary,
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
            verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact, Alignment.CenterVertically),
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
                text = copy.recoveryActionTitle ?: "开始孵化",
                enabled = true,
                onClick = onStartHatch,
            )
        }
    }
}
