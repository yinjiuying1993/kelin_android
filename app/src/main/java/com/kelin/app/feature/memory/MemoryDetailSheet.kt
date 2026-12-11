package com.kelin.app.feature.memory

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.kelin.app.domain.model.MemoryConfirm
import com.kelin.app.domain.model.MemoryDetailModel
import com.kelin.app.domain.model.MemoryTypeTint
import com.kelin.app.domain.rules.MemoryMutationRules
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography

object MemoryDetailTags {
    const val SHEET = "memory_detail_sheet"
    const val DISMISS = "memory_detail_dismiss"
    const val SUMMARY = "memory_detail_summary"
    const val TYPE = "memory_detail_type"
    const val TIME = "memory_detail_time"
    const val IMPACT = "memory_detail_impact"
    const val STATUS = "memory_detail_status"
    const val CORRECT = "memory_detail_correct"
    const val SEAL = "memory_detail_seal"
    const val DELETE = "memory_detail_delete"
    const val CONFIRM = "memory_detail_confirm"
    const val CORRECTION_FIELD = "memory_detail_correction_field"
}

@Composable
fun MemoryDetailSheet(
    detail: MemoryDetailModel,
    confirm: MemoryConfirm?,
    correctionDraft: String,
    onCorrectionDraftChange: (String) -> Unit,
    onConfirmChange: (MemoryConfirm?) -> Unit,
    onSubmitCorrect: () -> Unit,
    onSubmitSeal: () -> Unit,
    onSubmitDelete: () -> Unit,
    onDismiss: () -> Unit,
    mutationErrorMessage: String? = null,
    isMutating: Boolean = false,
    modifier: Modifier = Modifier,
    managementEnabled: Boolean = true,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(KelinColor.backgroundEdge.copy(alpha = 0.65f))
            .clickable(enabled = !isMutating, onClick = onDismiss)
            .testTag(MemoryDetailTags.SHEET),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = KelinRadius.large, topEnd = KelinRadius.large))
                .background(KelinColor.surfacePrimary)
                .clickable(enabled = false) {}
                .verticalScroll(rememberScrollState())
                .padding(
                    horizontal = KelinSpacing.pageHorizontal,
                    vertical = KelinSpacing.section,
                ),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = detail.typeTitle,
                        color = tintColor(detail.tint),
                        fontSize = KelinTypography.label.size,
                        modifier = Modifier.testTag(MemoryDetailTags.TYPE),
                    )
                    Spacer(modifier = Modifier.height(KelinSpacing.xSmall))
                    Text(
                        text = "记忆详情",
                        color = KelinColor.textPrimary,
                        fontSize = KelinTypography.cardTitle.size,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(KelinSize.minimumTouchTarget)
                        .clickable(enabled = !isMutating, onClick = onDismiss)
                        .testTag(MemoryDetailTags.DISMISS),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(KelinColor.surfaceSecondary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "×",
                            color = KelinColor.textSecondary,
                            fontSize = KelinTypography.label.size,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(KelinSpacing.section))

            Text(
                text = detail.quotedSummary,
                color = KelinColor.textPrimary,
                fontSize = KelinTypography.pageTitle.size,
                modifier = Modifier.testTag(MemoryDetailTags.SUMMARY),
            )

            Spacer(modifier = Modifier.height(KelinSpacing.standard))

            detailRow(title = "时间", value = detail.timeText, tag = MemoryDetailTags.TIME)
            Spacer(modifier = Modifier.height(KelinSpacing.small))
            detailRow(title = "影响", value = detail.impactTitle, tag = MemoryDetailTags.IMPACT)
            Spacer(modifier = Modifier.height(KelinSpacing.small))
            detailRow(title = "状态", value = detail.statusTitle, tag = MemoryDetailTags.STATUS)

            if (confirm == MemoryConfirm.CORRECT) {
                Spacer(modifier = Modifier.height(KelinSpacing.standard))
                BasicTextField(
                    value = correctionDraft,
                    onValueChange = onCorrectionDraftChange,
                    enabled = managementEnabled && !isMutating,
                    textStyle = androidx.compose.ui.text.TextStyle(
                        color = KelinColor.textPrimary,
                        fontSize = KelinTypography.body.size,
                    ),
                    cursorBrush = SolidColor(KelinColor.accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(KelinColor.surfaceSecondary, RoundedCornerShape(12.dp))
                        .padding(KelinSpacing.compact)
                        .testTag(MemoryDetailTags.CORRECTION_FIELD),
                )
                Text(
                    text = "${MemoryMutationRules.trimmedCount(correctionDraft)}/500",
                    color = if (MemoryMutationRules.isSubmittableSummary(correctionDraft)) {
                        KelinColor.textSecondary
                    } else {
                        KelinColor.danger
                    },
                    fontSize = KelinTypography.secondary.size,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = KelinSpacing.xSmall),
                )
            }

            if (mutationErrorMessage != null) {
                Spacer(modifier = Modifier.height(KelinSpacing.small))
                Text(
                    text = mutationErrorMessage,
                    color = KelinColor.danger,
                    fontSize = KelinTypography.secondary.size,
                )
            }

            Spacer(modifier = Modifier.height(KelinSpacing.section))

            Text(
                text = "记忆可以纠正、封存或删除",
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.secondary.size,
            )

            Spacer(modifier = Modifier.height(KelinSpacing.compact))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
            ) {
                actionChip(
                    title = "纠正",
                    tint = KelinColor.accent,
                    tag = MemoryDetailTags.CORRECT,
                    enabled = managementEnabled && !isMutating,
                ) { onConfirmChange(MemoryConfirm.CORRECT) }
                actionChip(
                    title = "封存",
                    tint = KelinColor.accentWarm,
                    tag = MemoryDetailTags.SEAL,
                    enabled = managementEnabled && !isMutating,
                ) { onConfirmChange(MemoryConfirm.SEAL) }
                actionChip(
                    title = "删除",
                    tint = KelinColor.danger,
                    tag = MemoryDetailTags.DELETE,
                    enabled = managementEnabled && !isMutating,
                ) { onConfirmChange(MemoryConfirm.DELETE) }
            }

            if (confirm != null) {
                Spacer(modifier = Modifier.height(KelinSpacing.section))
                confirmBar(
                    confirm = confirm,
                    correctionBlocked = !managementEnabled ||
                        (confirm == MemoryConfirm.CORRECT && !MemoryMutationRules.isSubmittableSummary(correctionDraft)),
                    isMutating = isMutating,
                    onCancel = { onConfirmChange(null) },
                    onSubmit = {
                        when (confirm) {
                            MemoryConfirm.CORRECT -> onSubmitCorrect()
                            MemoryConfirm.SEAL -> onSubmitSeal()
                            MemoryConfirm.DELETE -> onSubmitDelete()
                            MemoryConfirm.CLEAR_ALL -> Unit
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun confirmBar(
    confirm: MemoryConfirm,
    correctionBlocked: Boolean,
    isMutating: Boolean,
    onCancel: () -> Unit,
    onSubmit: () -> Unit,
) {
    val title = when (confirm) {
        MemoryConfirm.CORRECT -> "纠正这段记忆？"
        MemoryConfirm.SEAL -> "暂时不再提起？"
        MemoryConfirm.DELETE -> "删除这段记忆？"
        MemoryConfirm.CLEAR_ALL -> "清空全部记忆？"
    }
    val message = when (confirm) {
        MemoryConfirm.CORRECT -> "只会改摘要，不会改它记得有多深。"
        MemoryConfirm.SEAL -> "它不会再提起，对应刻痕会逐渐淡化。"
        MemoryConfirm.DELETE -> "删除后，它不会再用这件事回应你。"
        MemoryConfirm.CLEAR_ALL -> MemoryMutationRules.clearAllConfirmMessage()
    }
    val actionTitle = when (confirm) {
        MemoryConfirm.CORRECT -> "纠正"
        MemoryConfirm.SEAL -> "封存"
        MemoryConfirm.DELETE -> "删除"
        MemoryConfirm.CLEAR_ALL -> "清空"
    }
    val actionColor = when (confirm) {
        MemoryConfirm.DELETE, MemoryConfirm.CLEAR_ALL -> KelinColor.danger
        MemoryConfirm.SEAL -> KelinColor.accentWarm
        MemoryConfirm.CORRECT -> KelinColor.accent
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(MemoryDetailTags.CONFIRM),
    ) {
        Text(
            text = title,
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.cardTitle.size,
        )
        Spacer(modifier = Modifier.height(KelinSpacing.small))
        Text(
            text = message,
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.secondary.size,
        )
        Spacer(modifier = Modifier.height(KelinSpacing.compact))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(KelinColor.surfaceSecondary)
                    .clickable(enabled = !isMutating, onClick = onCancel),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "取消",
                    color = KelinColor.textSecondary,
                    fontSize = KelinTypography.body.size,
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(actionColor.copy(alpha = if (correctionBlocked) 0.4f else 1f))
                    .clickable(
                        enabled = !isMutating && !correctionBlocked,
                        onClick = onSubmit,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = actionTitle,
                    color = KelinColor.textPrimary,
                    fontSize = KelinTypography.body.size,
                )
            }
        }
    }
}

@Composable
private fun actionChip(
    title: String,
    tint: Color,
    tag: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(tint.copy(alpha = 0.12f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = KelinSpacing.compact)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = title,
            color = tint,
            fontSize = KelinTypography.body.size,
        )
    }
}

@Composable
private fun detailRow(
    title: String,
    value: String,
    tag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = title,
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.secondary.size,
            modifier = Modifier.padding(end = KelinSpacing.standard),
        )
        Text(
            text = value,
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.body.size,
            modifier = Modifier
                .weight(1f)
                .testTag(tag),
        )
    }
}

private fun tintColor(tint: MemoryTypeTint): Color =
    when (tint) {
        MemoryTypeTint.ACCENT -> KelinColor.accent
        MemoryTypeTint.COLD -> KelinColor.accentCold
        MemoryTypeTint.WARM -> KelinColor.accentWarm
        MemoryTypeTint.SUCCESS -> KelinColor.success
        MemoryTypeTint.SECONDARY -> KelinColor.textSecondary
    }
