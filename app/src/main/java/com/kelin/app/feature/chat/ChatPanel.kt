package com.kelin.app.feature.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.kelin.app.domain.model.ChatMessage
import com.kelin.app.domain.model.ChatMessageStatus
import com.kelin.app.domain.model.ChatRole
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography

object ChatPanelTags {
    const val PANEL = "chat_panel"
    const val PRESENCE_LINE = "chat_presence_line"
    const val DRAFT = "chat_draft"
    const val SEND = "chat_send"
    const val QUEUE_FULL = "chat_queue_full"
    const val GENERATING = "chat_generating"
    const val MESSAGE_LIST = "chat_message_list"
}

@Composable
fun ChatPanel(
    messages: List<ChatMessage>,
    draftText: String,
    onDraftChange: (String) -> Unit,
    canSubmit: Boolean,
    isGenerating: Boolean,
    queueIsFull: Boolean,
    presenceLine: String?,
    allowsNormalChat: Boolean,
    showRecallGuide: Boolean,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
    scrollMessages: Boolean = false,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(KelinRadius.standard))
            .background(KelinColor.surfacePrimary)
            .padding(KelinSpacing.standard)
            .testTag(ChatPanelTags.PANEL),
        verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
    ) {
        if (presenceLine != null) {
            Text(
                text = presenceLine,
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.body.size,
                modifier = Modifier.testTag(ChatPanelTags.PRESENCE_LINE),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (scrollMessages) Modifier.weight(1f).verticalScroll(rememberScrollState(), reverseScrolling = true)
                    else Modifier,
                )
                .testTag(ChatPanelTags.MESSAGE_LIST),
            verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
        ) {
            for (message in messages) {
                val label = when (message.role) {
                    ChatRole.USER -> "我"
                    ChatRole.SPIRIT -> "它"
                }
                val status = when (message.status) {
                    ChatMessageStatus.QUEUED -> "（待发送）"
                    ChatMessageStatus.SENDING -> "（发送中）"
                    ChatMessageStatus.FAILED -> "（未发送）"
                    else -> ""
                }
                Text(
                    text = "$label$status：${message.content}",
                    color = KelinColor.textPrimary,
                    fontSize = KelinTypography.body.size,
                )
            }
        }
        if (isGenerating) {
            Text(
                text = "生成中…",
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.label.size,
                modifier = Modifier.testTag(ChatPanelTags.GENERATING),
            )
        }
        if (queueIsFull) {
            Text(
                text = "排队已满",
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.label.size,
                modifier = Modifier.testTag(ChatPanelTags.QUEUE_FULL),
            )
        }
        if (showRecallGuide) {
            Text(
                text = "叫它回来",
                color = KelinColor.textPrimary,
                fontSize = KelinTypography.body.size,
                modifier = Modifier.testTag("chat_recall_instead"),
            )
        }
        if (allowsNormalChat) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
            ) {
                OutlinedTextField(
                    value = draftText,
                    onValueChange = onDraftChange,
                    modifier = Modifier
                        .weight(1f)
                        .testTag(ChatPanelTags.DRAFT),
                    singleLine = true,
                )
                Text(
                    text = "发送",
                    color = KelinColor.textPrimary,
                    fontSize = KelinTypography.label.size,
                    modifier = Modifier
                        .alpha(if (canSubmit) 1f else 0.4f)
                        .clip(RoundedCornerShape(KelinRadius.small))
                        .background(KelinColor.accent.copy(alpha = if (canSubmit) 0.9f else 0.35f))
                        .clickable(enabled = canSubmit, onClick = onSend)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag(ChatPanelTags.SEND),
                )
            }
        }
    }
}
