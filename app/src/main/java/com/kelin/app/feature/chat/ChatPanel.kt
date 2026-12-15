package com.kelin.app.feature.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kelin.app.domain.model.ChatMessage
import com.kelin.app.domain.model.ChatMessageStatus
import com.kelin.app.domain.model.ChatRole
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography
import java.util.UUID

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
    canLoadMore: Boolean = false,
    loadingHistory: Boolean = false,
    onLoadMore: (() -> Unit)? = null,
    onRetryMessage: ((UUID) -> Unit)? = null,
    onCancelQueued: ((UUID) -> Unit)? = null,
    onRecall: (() -> Unit)? = null,
    showAwaySocialAction: Boolean = false,
    onOpenSocial: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag(ChatPanelTags.PANEL),
        verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (scrollMessages) Modifier.weight(1f).verticalScroll(rememberScrollState(), reverseScrolling = true)
                    else Modifier,
                )
                .testTag(ChatPanelTags.MESSAGE_LIST),
            verticalArrangement = Arrangement.spacedBy(KelinSpacing.standard),
        ) {
            if (canLoadMore && onLoadMore != null) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .clip(RoundedCornerShape(KelinRadius.pill))
                            .background(KelinColor.surfaceSecondary.copy(alpha = 0.8f))
                            .border(1.dp, KelinColor.borderSubtle, RoundedCornerShape(KelinRadius.pill))
                            .clickable(enabled = !loadingHistory, role = Role.Button, onClick = onLoadMore)
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (loadingHistory) "正在加载更早的消息…" else "加载更早的消息",
                            color = KelinColor.textSecondary,
                            fontSize = KelinTypography.secondary.size,
                        )
                    }
                }
            }

            for (message in messages) {
                ChatBubbleRow(
                    message = message,
                    onRetry = onRetryMessage,
                    onCancelQueued = onCancelQueued,
                )
            }

            if (isGenerating) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(KelinRadius.standard))
                            .background(KelinColor.surfacePrimary)
                            .border(1.dp, KelinColor.borderSubtle, RoundedCornerShape(KelinRadius.standard))
                            .padding(horizontal = KelinSpacing.standard, vertical = KelinSpacing.compact),
                    ) {
                        Text(
                            text = "它正在回复…",
                            color = KelinColor.textSecondary,
                            fontSize = KelinTypography.secondary.size,
                            modifier = Modifier.testTag(ChatPanelTags.GENERATING),
                        )
                    }
                }
            }
        }

        if (queueIsFull) {
            Text(
                text = "排队已满，请稍候",
                color = KelinColor.accentWarm,
                fontSize = KelinTypography.label.size,
                modifier = Modifier.testTag(ChatPanelTags.QUEUE_FULL),
            )
        }

        if (showRecallGuide) {
            val shape = RoundedCornerShape(KelinRadius.standard)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(KelinColor.surfacePrimary)
                    .border(1.dp, KelinColor.accent.copy(alpha = 0.35f), shape)
                    .padding(KelinSpacing.standard)
                    .testTag("chat_recall_instead"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "可以叫它回来。",
                    color = KelinColor.textPrimary,
                    fontSize = KelinTypography.body.size,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .heightIn(min = KelinSize.minimumTouchTarget)
                        .clip(RoundedCornerShape(KelinRadius.small))
                        .background(KelinColor.accentSurface)
                        .border(1.dp, KelinColor.accent.copy(alpha = 0.45f), RoundedCornerShape(KelinRadius.small))
                        .clickable(enabled = onRecall != null, role = Role.Button) { onRecall?.invoke() }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "叫它回来",
                        color = KelinColor.primaryTint,
                        fontSize = KelinTypography.secondary.size,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        } else if (!allowsNormalChat && presenceLine != null) {
            val shape = RoundedCornerShape(KelinRadius.standard)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(KelinColor.surfaceSecondary.copy(alpha = 0.72f))
                    .border(1.dp, KelinColor.borderSubtle, shape)
                    .padding(horizontal = KelinSpacing.standard, vertical = KelinSpacing.compact),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = presenceLine,
                    color = KelinColor.textSecondary,
                    fontSize = KelinTypography.body.size,
                    modifier = Modifier
                        .weight(1f)
                        .testTag(ChatPanelTags.PRESENCE_LINE),
                )
                if (showAwaySocialAction && onOpenSocial != null) {
                    Box(
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .clip(RoundedCornerShape(KelinRadius.pill))
                            .background(KelinColor.accentSurface)
                            .border(1.dp, KelinColor.accent.copy(alpha = 0.4f), RoundedCornerShape(KelinRadius.pill))
                            .clickable(role = Role.Button, onClick = onOpenSocial)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "看行程",
                            color = KelinColor.primaryTint,
                            fontSize = KelinTypography.secondary.size,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        } else if (allowsNormalChat) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(KelinRadius.pill))
                    .background(KelinColor.surfacePrimary)
                    .border(1.dp, KelinColor.borderSubtle, RoundedCornerShape(KelinRadius.pill))
                    .padding(horizontal = KelinSpacing.compact, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = draftText,
                    onValueChange = onDraftChange,
                    placeholder = {
                        Text(
                            text = "说点什么...",
                            color = KelinColor.textTertiary,
                            fontSize = KelinTypography.body.size,
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = KelinColor.textPrimary,
                        unfocusedTextColor = KelinColor.textPrimary,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        cursorColor = KelinColor.accent,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag(ChatPanelTags.DRAFT),
                    maxLines = 4,
                )
                Box(
                    modifier = Modifier
                        .heightIn(min = KelinSize.minimumTouchTarget)
                        .alpha(if (canSubmit) 1f else 0.4f)
                        .clip(RoundedCornerShape(KelinRadius.pill))
                        .background(KelinColor.accent.copy(alpha = if (canSubmit) 0.92f else 0.35f))
                        .clickable(enabled = canSubmit, role = Role.Button, onClick = onSend)
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag(ChatPanelTags.SEND),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "发送",
                        color = KelinColor.textPrimary,
                        fontSize = KelinTypography.secondary.size,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatBubbleRow(
    message: ChatMessage,
    onRetry: ((UUID) -> Unit)?,
    onCancelQueued: ((UUID) -> Unit)?,
) {
    val isUser = message.role == ChatRole.USER
    val bubbleShape = RoundedCornerShape(KelinRadius.standard)
    val bubbleBackground = if (isUser) KelinColor.accentSurface else KelinColor.surfacePrimary
    val bubbleBorder = if (isUser) KelinColor.accent.copy(alpha = 0.35f) else KelinColor.borderSubtle
    val bubbleAlpha = if (isUser && message.status != ChatMessageStatus.ACCEPTED) 0.82f else 1f
    val statusText = RoomChatPresentationRules.statusLabel(message.status)

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = if (isUser) 280.dp else 304.dp)
                .alpha(bubbleAlpha)
                .clip(bubbleShape)
                .background(bubbleBackground)
                .border(1.dp, bubbleBorder, bubbleShape)
                .padding(horizontal = KelinSpacing.standard, vertical = KelinSpacing.compact),
        ) {
            Text(
                text = message.content,
                color = KelinColor.textPrimary,
                fontSize = KelinTypography.body.size,
            )
        }

        if (!isUser && message.sourceRefs.isNotEmpty()) {
            for (ref in message.sourceRefs) {
                val title = ref.title?.takeIf { it.isNotBlank() } ?: continue
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(KelinRadius.pill))
                        .background(KelinColor.surfaceSecondary.copy(alpha = 0.72f))
                        .border(1.dp, KelinColor.borderSubtle, RoundedCornerShape(KelinRadius.pill))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "它想起了 · $title",
                        color = KelinColor.textSecondary,
                        fontSize = KelinTypography.label.size,
                    )
                }
            }
        }

        if (message.status == ChatMessageStatus.FAILED && onRetry != null) {
            Text(
                text = "发送失败，轻触重试",
                color = KelinColor.danger,
                fontSize = KelinTypography.label.size,
                modifier = Modifier.clickable(role = Role.Button) { onRetry(message.clientId) },
            )
        } else if (statusText != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(KelinSpacing.small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = statusText,
                    color = KelinColor.textTertiary,
                    fontSize = KelinTypography.label.size,
                )
                if (message.status == ChatMessageStatus.QUEUED && onCancelQueued != null) {
                    Text(
                        text = "取消",
                        color = KelinColor.textSecondary,
                        fontSize = KelinTypography.label.size,
                        modifier = Modifier.clickable(role = Role.Button) { onCancelQueued(message.clientId) },
                    )
                }
            }
        }
    }
}
