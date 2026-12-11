package com.kelin.app.feature.promise

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.kelin.app.domain.rules.PromisePresentationRules
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography

object PromisePanelTags {
    const val PANEL = "promise_panel"
    const val STATUS = "promise_status"
    const val CREATE = "promise_create"
    const val PATCH = "promise_patch"
    const val COMPLETE = "promise_complete"
    const val CANCEL = "promise_cancel"
}

@Composable
fun PromisePanel(
    statusTitle: String,
    draftText: String,
    onDraftTextChange: (String) -> Unit,
    draftRemindAt: String,
    onDraftRemindAtChange: (String) -> Unit,
    canCreate: Boolean,
    canPatch: Boolean,
    canCompleteOrCancel: Boolean,
    onCreate: () -> Unit,
    onPatch: () -> Unit,
    onComplete: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(KelinRadius.standard))
            .background(KelinColor.surfacePrimary)
            .padding(KelinSpacing.standard)
            .testTag(PromisePanelTags.PANEL),
        verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
    ) {
        Text(
            text = PromisePresentationRules.title,
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.cardTitle.size,
        )
        Text(
            text = statusTitle,
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.label.size,
            modifier = Modifier.testTag(PromisePanelTags.STATUS),
        )
        OutlinedTextField(
            value = draftText,
            onValueChange = onDraftTextChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("约定内容") },
            singleLine = false,
            maxLines = 4,
        )
        OutlinedTextField(
            value = draftRemindAt,
            onValueChange = onDraftRemindAtChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("提醒时间（带时区）") },
            singleLine = true,
        )
        Spacer(modifier = Modifier.height(KelinSpacing.xSmall))
        Row(horizontalArrangement = Arrangement.spacedBy(KelinSpacing.compact)) {
            ActionChip(
                label = PromisePresentationRules.createLabel,
                enabled = canCreate,
                tag = PromisePanelTags.CREATE,
                onClick = onCreate,
            )
            ActionChip(
                label = PromisePresentationRules.patchLabel,
                enabled = canPatch,
                tag = PromisePanelTags.PATCH,
                onClick = onPatch,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(KelinSpacing.compact)) {
            ActionChip(
                label = PromisePresentationRules.completeLabel,
                enabled = canCompleteOrCancel,
                tag = PromisePanelTags.COMPLETE,
                onClick = onComplete,
            )
            ActionChip(
                label = PromisePresentationRules.cancelLabel,
                enabled = canCompleteOrCancel,
                tag = PromisePanelTags.CANCEL,
                onClick = onCancel,
            )
        }
    }
}

@Composable
private fun ActionChip(
    label: String,
    enabled: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    Text(
        text = label,
        color = KelinColor.textPrimary,
        fontSize = KelinTypography.label.size,
        modifier = Modifier
            .alpha(if (enabled) 1f else 0.4f)
            .clip(RoundedCornerShape(KelinRadius.small))
            .background(KelinColor.accent.copy(alpha = if (enabled) 0.9f else 0.35f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(tag),
    )
}
