package com.kelin.app.feature.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelin.app.domain.model.ChatComposerMode
import com.kelin.app.domain.model.ChatMessage
import com.kelin.app.domain.model.ChatMessageStatus
import com.kelin.app.domain.model.ChatRole
import com.kelin.app.domain.model.VoiceComposerPhase
import com.kelin.app.domain.rules.VoiceComposerPresentation
import com.kelin.app.domain.rules.VoiceRules
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
    composerMode: ChatComposerMode = ChatComposerMode.TEXT,
    voicePhase: VoiceComposerPhase = VoiceComposerPhase.Idle,
    hasVoiceCapability: Boolean = false,
    isVoiceQuotaBlocked: Boolean = false,
    playingSpeechMessageId: UUID? = null,
    onToggleSpeechBar: ((UUID) -> Unit)? = null,
    onSwitchToVoice: (() -> Unit)? = null,
    onSwitchToText: (() -> Unit)? = null,
    onVoiceHoldStart: (() -> Unit)? = null,
    onVoiceHoldUpdate: ((Double, Float) -> Unit)? = null,
    onVoiceHoldEnd: ((Boolean, Double) -> Unit)? = null,
    onVoiceTap: (() -> Unit)? = null,
    onCancelVoiceProcessing: (() -> Unit)? = null,
    showsMicrophonePermissionPrompt: Boolean = false,
    voiceStatusMessage: String? = null,
    onDismissMicrophonePermissionPrompt: (() -> Unit)? = null,
    onOpenMicrophoneSettings: (() -> Unit)? = null,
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
                    if (scrollMessages) {
                        Modifier.weight(1f).verticalScroll(
                            rememberScrollState(),
                            enabled = !voicePhase.isRecording,
                            reverseScrolling = true,
                        )
                    } else {
                        Modifier
                    },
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
                            .clip(CircleShape)
                            .background(KelinColor.surfaceSecondary.copy(alpha = 0.8f))
                            .border(1.dp, KelinColor.borderSubtle, CircleShape)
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
                    isPlayingSpeech = playingSpeechMessageId == message.id,
                    onToggleSpeech = onToggleSpeechBar?.let { toggle -> { toggle(message.id) } },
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

        if (showsMicrophonePermissionPrompt) {
            ChatMicrophonePermissionPrompt(
                onDismiss = { onDismissMicrophonePermissionPrompt?.invoke() },
                onOpenSettings = { onOpenMicrophoneSettings?.invoke() },
            )
        } else if (!voiceStatusMessage.isNullOrBlank()) {
            Text(
                text = voiceStatusMessage,
                color = KelinColor.accentWarm,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
            )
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
                            .clip(CircleShape)
                            .background(KelinColor.accentSurface)
                            .border(1.dp, KelinColor.accent.copy(alpha = 0.4f), CircleShape)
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
            ChatComposerBar(
                draftText = draftText,
                onDraftChange = onDraftChange,
                mode = composerMode,
                canSubmit = canSubmit,
                voicePhase = voicePhase,
                hasVoiceCapability = hasVoiceCapability,
                isVoiceQuotaBlocked = isVoiceQuotaBlocked,
                onSend = onSend,
                onSwitchToVoice = onSwitchToVoice ?: {},
                onSwitchToText = onSwitchToText ?: {},
                onVoiceHoldStart = onVoiceHoldStart ?: {},
                onVoiceHoldUpdate = onVoiceHoldUpdate ?: { _, _ -> },
                onVoiceHoldEnd = onVoiceHoldEnd ?: { _, _ -> },
                onVoiceTap = onVoiceTap ?: {},
                onCancelVoiceProcessing = onCancelVoiceProcessing ?: {},
            )
        }
    }
}

@Composable
private fun ChatComposerBar(
    draftText: String,
    onDraftChange: (String) -> Unit,
    mode: ChatComposerMode,
    canSubmit: Boolean,
    voicePhase: VoiceComposerPhase,
    hasVoiceCapability: Boolean,
    isVoiceQuotaBlocked: Boolean,
    onSend: () -> Unit,
    onSwitchToVoice: () -> Unit,
    onSwitchToText: () -> Unit,
    onVoiceHoldStart: () -> Unit,
    onVoiceHoldUpdate: (Double, Float) -> Unit,
    onVoiceHoldEnd: (Boolean, Double) -> Unit,
    onVoiceTap: () -> Unit,
    onCancelVoiceProcessing: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (mode == ChatComposerMode.VOICE && voicePhase.isRecording) {
            ChatVoiceRecordingHUD(
                durationSeconds = voicePhase.recordingDurationSeconds,
                willCancel = voicePhase.willCancel,
            )
        }

        if (mode == ChatComposerMode.TEXT || !hasVoiceCapability) {
            TextComposerRow(
                draftText = draftText,
                onDraftChange = onDraftChange,
                canSubmit = canSubmit,
                showMicToggle = hasVoiceCapability,
                isVoiceQuotaBlocked = isVoiceQuotaBlocked,
                onSend = onSend,
                onSwitchToVoice = onSwitchToVoice,
            )
        } else {
            VoiceComposerRow(
                voicePhase = voicePhase,
                onSwitchToText = onSwitchToText,
                onVoiceHoldStart = onVoiceHoldStart,
                onVoiceHoldUpdate = onVoiceHoldUpdate,
                onVoiceHoldEnd = onVoiceHoldEnd,
                onVoiceTap = onVoiceTap,
                onCancelProcessing = onCancelVoiceProcessing,
            )
        }
    }
}

@Composable
private fun TextComposerRow(
    draftText: String,
    onDraftChange: (String) -> Unit,
    canSubmit: Boolean,
    showMicToggle: Boolean,
    isVoiceQuotaBlocked: Boolean,
    onSend: () -> Unit,
    onSwitchToVoice: () -> Unit,
) {
    val capsuleShape = RoundedCornerShape(28.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(capsuleShape)
            .background(KelinColor.backgroundBase.copy(alpha = 0.9f))
            .border(1.dp, Color.White.copy(alpha = 0.1f), capsuleShape)
            .padding(ChatVoiceLayout.composerChromePadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showMicToggle) {
            Box(
                modifier = Modifier
                    .size(ChatVoiceLayout.composerControl)
                    .alpha(if (isVoiceQuotaBlocked) 0.4f else 1f)
                    .clip(CircleShape)
                    .background(KelinColor.surfaceSecondary)
                    .semantics { contentDescription = "切换到语音输入" }
                    .clickable(enabled = !isVoiceQuotaBlocked, role = Role.Button, onClick = onSwitchToVoice)
                    .testTag(ChatVoiceTags.SWITCH_TO_VOICE),
                contentAlignment = Alignment.Center,
            ) {
                MicIcon(color = KelinColor.textSecondary, modifier = Modifier.size(20.dp))
            }
        }

        OutlinedTextField(
            value = draftText,
            onValueChange = onDraftChange,
            placeholder = {
                Text(
                    text = "说点什么...",
                    color = KelinColor.textSecondary.copy(alpha = 0.5f),
                    fontSize = KelinTypography.body.size,
                )
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = KelinColor.textPrimary,
                unfocusedTextColor = KelinColor.textPrimary,
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent,
                focusedContainerColor = KelinColor.surfacePrimary,
                unfocusedContainerColor = KelinColor.surfacePrimary,
                cursorColor = KelinColor.accent,
            ),
            shape = CircleShape,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = ChatVoiceLayout.composerInnerHeight)
                .testTag(ChatPanelTags.DRAFT),
            maxLines = 4,
        )

        Box(
            modifier = Modifier
                .size(ChatVoiceLayout.composerControl)
                .clip(CircleShape)
                .background(if (canSubmit) KelinColor.accent else KelinColor.accent.copy(alpha = 0.45f))
                .semantics { contentDescription = "发送" }
                .clickable(enabled = canSubmit, role = Role.Button, onClick = onSend)
                .testTag(ChatPanelTags.SEND),
            contentAlignment = Alignment.Center,
        ) {
            SendArrowUpIcon(
                color = if (canSubmit) KelinColor.onPrimary else KelinColor.onPrimary.copy(alpha = 0.45f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun VoiceComposerRow(
    voicePhase: VoiceComposerPhase,
    onSwitchToText: () -> Unit,
    onVoiceHoldStart: () -> Unit,
    onVoiceHoldUpdate: (Double, Float) -> Unit,
    onVoiceHoldEnd: (Boolean, Double) -> Unit,
    onVoiceTap: () -> Unit,
    onCancelProcessing: () -> Unit,
) {
    val isRecording = voicePhase.isRecording
    val isProcessing = voicePhase.isProcessing
    val willCancel = voicePhase.willCancel
    val modeButtonShape = RoundedCornerShape(ChatVoiceLayout.voiceModeButtonCornerRadius)
    val holdShape = RoundedCornerShape(ChatVoiceLayout.voiceHoldCornerRadius)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(ChatVoiceLayout.voiceModeButtonWidth)
                .height(ChatVoiceLayout.voiceHoldHeight)
                .alpha(if (isRecording) 0.4f else 1f)
                .clip(modeButtonShape)
                .background(KelinColor.surfacePrimary)
                .border(1.dp, Color.White.copy(alpha = 0.05f), modeButtonShape)
                .semantics { contentDescription = "切换至键盘输入" }
                .clickable(enabled = !isRecording, role = Role.Button, onClick = onSwitchToText)
                .testTag(ChatVoiceTags.SWITCH_TO_TEXT),
            contentAlignment = Alignment.Center,
        ) {
            KeyboardIcon(color = KelinColor.textSecondary, modifier = Modifier.size(22.dp))
        }

        if (isProcessing) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(ChatVoiceLayout.voiceHoldHeight)
                    .clip(holdShape)
                    .background(KelinColor.surfaceSecondary)
                    .padding(horizontal = KelinSpacing.standard)
                    .testTag(ChatVoiceTags.PROCESSING_HOTSPOT),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = KelinColor.accent,
                    strokeWidth = 2.dp,
                )
                Text(
                    text = VoiceComposerPresentation.processingLabel(voicePhase).orEmpty(),
                    color = KelinColor.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .heightIn(min = KelinSize.minimumTouchTarget)
                        .clickable(role = Role.Button, onClick = onCancelProcessing)
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "取消",
                        color = KelinColor.textSecondary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        } else {
            VoiceHoldHotspot(
                isRecording = isRecording,
                willCancel = willCancel,
                shape = holdShape,
                onHoldStart = onVoiceHoldStart,
                onHoldUpdate = onVoiceHoldUpdate,
                onHoldEnd = onVoiceHoldEnd,
                onTap = onVoiceTap,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun VoiceHoldHotspot(
    isRecording: Boolean,
    willCancel: Boolean,
    shape: RoundedCornerShape,
    onHoldStart: () -> Unit,
    onHoldUpdate: (Double, Float) -> Unit,
    onHoldEnd: (Boolean, Double) -> Unit,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = VoiceComposerPresentation.holdLabel(isRecording = isRecording, willCancel = willCancel)
    val density = LocalDensity.current
    val gestureScope = rememberCoroutineScope()
    val startCallback by rememberUpdatedState(onHoldStart)
    val updateCallback by rememberUpdatedState(onVoiceHoldUpdate)
    val endCallback by rememberUpdatedState(onVoiceHoldEnd)
    val tapCallback by rememberUpdatedState(onTap)

    Row(
        modifier = modifier
            .height(ChatVoiceLayout.voiceHoldHeight)
            .clip(shape)
            .background(if (isRecording) KelinColor.accentSurface else KelinColor.surfaceSecondary)
            .border(1.dp, Color.White.copy(alpha = if (isRecording) 0.1f else 0.04f), shape)
            .semantics { contentDescription = label }
            .pointerInput(density) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startMs = System.currentTimeMillis()
                    val startY = down.position.y
                    var latestTranslationDp = 0f
                    var autoSent = false

                    startCallback()

                    val ticker = gestureScope.launch {
                        while (!autoSent) {
                            delay(100L)
                            val elapsedSec = (System.currentTimeMillis() - startMs) / 1000.0
                            updateCallback(elapsedSec, latestTranslationDp)
                            if (VoiceRules.shouldAutoStop(elapsedSec)) {
                                autoSent = true
                                endCallback(false, elapsedSec)
                                break
                            }
                        }
                    }

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            val dyPx = change.position.y - startY
                            latestTranslationDp = with(density) { dyPx.toDp().value }
                            val elapsedSec = (System.currentTimeMillis() - startMs) / 1000.0
                            if (!autoSent) {
                                updateCallback(elapsedSec, latestTranslationDp)
                            }
                            if (!change.pressed) {
                                if (!autoSent) {
                                    val cancelled = VoiceRules.willCancel(latestTranslationDp)
                                    if (VoiceRules.isTap(elapsedSec) && !cancelled) {
                                        tapCallback()
                                    } else {
                                        endCallback(cancelled, elapsedSec)
                                    }
                                }
                                break
                            }
                        }
                    } finally {
                        ticker.cancel()
                    }
                }
            }
            .testTag(ChatVoiceTags.HOLD_HOTSPOT),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isRecording) {
            MicIcon(
                color = if (willCancel) KelinColor.danger else KelinColor.textPrimary,
                filled = true,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            text = label,
            color = if (willCancel) KelinColor.danger else KelinColor.textPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.4.sp,
        )
    }
}

@Composable
private fun ChatBubbleRow(
    message: ChatMessage,
    isPlayingSpeech: Boolean = false,
    onToggleSpeech: (() -> Unit)? = null,
    onRetry: ((UUID) -> Unit)?,
    onCancelQueued: ((UUID) -> Unit)?,
) {
    val isUser = message.role == ChatRole.USER
    val bubbleShape = RoundedCornerShape(
        topStart = if (isUser) KelinRadius.standard else KelinRadius.small,
        topEnd = if (isUser) KelinRadius.small else KelinRadius.standard,
        bottomStart = KelinRadius.standard,
        bottomEnd = KelinRadius.standard,
    )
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
                .padding(horizontal = KelinSpacing.standard, vertical = 14.dp),
        ) {
            Text(
                text = message.content,
                color = KelinColor.textPrimary,
                fontSize = KelinTypography.body.size,
                lineHeight = KelinTypography.body.lineHeight,
            )
        }

        val speechDurationMs = message.speechDurationMs
        if (!isUser && message.status == ChatMessageStatus.GENERATED && speechDurationMs != null) {
            ChatSpiritSpeechBar(
                durationMs = speechDurationMs,
                isPlaying = isPlayingSpeech,
                onTap = { onToggleSpeech?.invoke() },
            )
        }

        if (!isUser && message.sourceRefs.isNotEmpty()) {
            for (ref in message.sourceRefs) {
                val title = ref.title.takeIf { it.isNotBlank() } ?: continue
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(KelinColor.surfaceSecondary.copy(alpha = 0.72f))
                        .border(1.dp, KelinColor.borderSubtle, CircleShape)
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
                    color = KelinColor.textSecondary.copy(alpha = 0.6f),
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
