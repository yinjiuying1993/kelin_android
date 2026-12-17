package com.kelin.app.feature.chat

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.domain.model.ChatComposerMode
import com.kelin.app.domain.model.ChatMessageStatus
import com.kelin.app.domain.model.ChatMutationError
import com.kelin.app.domain.model.RoomHostUiState
import com.kelin.app.domain.model.SpiritStatus
import com.kelin.app.feature.room.KelinScreenBackground
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinConstrainedContentWidth
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal object RoomChatPresentationRules {
    const val OFFLINE_BANNER = "连不上，消息会先留在本地"
    const val EMPTY_TITLE = "还没有对话"
    const val EMPTY_BODY = "想说的话，从这里开始。"

    fun screenTitle(historyOnly: Boolean, spiritName: String?): String = when {
        historyOnly -> "历史消息"
        !spiritName.isNullOrBlank() -> spiritName
        else -> "和它说话"
    }

    fun statusLabel(status: ChatMessageStatus): String? = when (status) {
        ChatMessageStatus.QUEUED -> "待发送"
        ChatMessageStatus.SENDING -> "发送中…"
        ChatMessageStatus.FAILED -> "发送失败，轻触重试"
        ChatMessageStatus.ACCEPTED -> null
        ChatMessageStatus.GENERATED -> null
    }

    fun errorCopy(error: ChatMutationError): String = when (error) {
        ChatMutationError.InvalidInput -> "这条消息无法发送，请检查内容。"
        ChatMutationError.NotAllowed -> "现在不能发送普通对话。"
        ChatMutationError.QueueFull -> "排队已满，请稍候"
        ChatMutationError.OfflineBlocked, ChatMutationError.NetworkUnavailable -> OFFLINE_BANNER
        ChatMutationError.Conflict -> "房间已更新，请同步后再试。"
        ChatMutationError.StorageUnavailable -> "暂时无法访问本机消息缓存。"
        ChatMutationError.Unknown -> "消息暂时不可用。"
        is ChatMutationError.Service -> ErrorCopy.app(error.error).message
    }
}

@Composable
internal fun RoomChatScreen(
    model: ChatFeatureModel,
    historyOnly: Boolean,
    roomState: RoomHostUiState,
    scope: CoroutineScope,
    onBack: () -> Unit,
    onOpenHistory: () -> Unit,
    onReconnect: () -> Unit,
    modifier: Modifier = Modifier,
    spiritName: String? = null,
    onRecall: (() -> Unit)? = null,
    onOpenSocial: (() -> Unit)? = null,
) {
    val update by model.updates.collectAsState()
    update // Read the model again after a queue, history, voice, or draft transition.
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val offline = roomState !is RoomHostUiState.Ready || roomState.isRefreshing
    val isAway = model.presenceStatus == SpiritStatus.AWAY
    val transcribeJobHolder = remember { mutableStateOf<Job?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            model.beginVoiceHold()
        } else {
            model.onMicrophonePermissionDenied()
        }
    }

    DisposableEffect(lifecycleOwner, model) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                transcribeJobHolder.value?.cancel()
                transcribeJobHolder.value = null
                model.handleSceneBackground()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            transcribeJobHolder.value?.cancel()
            transcribeJobHolder.value = null
            model.handleSceneBackground()
        }
    }

    LaunchedEffect(model, historyOnly, offline) {
        model.isOffline = offline
        model.restore(replayQueued = !historyOnly)
    }

    KelinScreenBackground(modifier = modifier) {
        KelinConstrainedContentWidth {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .padding(horizontal = KelinSpacing.pageHorizontal, vertical = KelinSpacing.small),
                verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = KelinSize.pageHeaderHeight),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
                ) {
                    ChatHeaderButton(
                        label = "房间",
                        enabled = !model.blocksChatChrome,
                        onClick = onBack,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = RoomChatPresentationRules.screenTitle(historyOnly, spiritName),
                            color = KelinColor.textPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (model.usesStubProvider) {
                            Text(
                                text = "Stub",
                                color = KelinColor.textSecondary.copy(alpha = 0.55f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        val ttsQuotaText = model.ttsQuotaText
                        if (!historyOnly && model.hasVoiceCapability && !ttsQuotaText.isNullOrBlank()) {
                            Text(
                                text = ttsQuotaText,
                                color = KelinColor.textSecondary.copy(alpha = 0.75f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                    if (!historyOnly) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (model.hasVoiceCapability) {
                                ChatHeaderTtsButton(
                                    isPlaying = model.isTtsPlaying,
                                    isMuted = model.blocksChatChrome,
                                    isQuotaBlocked = model.effectiveTtsQuotaBlocked,
                                    onClick = { scope.launch { model.toggleHeaderTts() } },
                                )
                            }
                            ChatHeaderButton(
                                label = "历史",
                                enabled = !model.blocksChatChrome,
                                onClick = onOpenHistory,
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.height(1.dp))
                    }
                }

                if (offline) {
                    ChatBannerRow(
                        text = RoomChatPresentationRules.OFFLINE_BANNER,
                        isError = false,
                        actionLabel = "重连",
                        onAction = onReconnect,
                    )
                }

                model.historyError?.let { error ->
                    ChatBannerRow(
                        text = RoomChatPresentationRules.errorCopy(error),
                        isError = true,
                        actionLabel = if (!offline) "重新加载" else null,
                        onAction = { scope.launch { model.restore(replayQueued = false) } },
                    )
                }

                if (!historyOnly) {
                    model.mutationError?.let { error ->
                        ChatBannerRow(
                            text = RoomChatPresentationRules.errorCopy(error),
                            isError = true,
                            actionLabel = if (error == ChatMutationError.Conflict && !offline) "同步房间" else null,
                            onAction = onReconnect,
                        )
                    }
                }

                if (model.loadingHistory && model.messages.isEmpty()) {
                    Text(
                        text = "正在加载历史消息…",
                        color = KelinColor.textSecondary,
                        fontSize = KelinTypography.secondary.size,
                    )
                }

                if (model.messages.isEmpty() && !model.loadingHistory && model.historyError == null && !model.isGenerating) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = KelinSpacing.section),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(KelinSpacing.small),
                    ) {
                        Text(
                            text = RoomChatPresentationRules.EMPTY_TITLE,
                            color = KelinColor.textPrimary,
                            fontSize = KelinTypography.cardTitle.size,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = RoomChatPresentationRules.EMPTY_BODY,
                            color = KelinColor.textSecondary,
                            fontSize = KelinTypography.body.size,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                ChatPanel(
                    messages = model.messages,
                    draftText = model.draftText,
                    onDraftChange = { model.draftText = it },
                    canSubmit = model.localReady && model.canSubmit && model.draftText.isNotBlank() && !offline,
                    isGenerating = !historyOnly && model.isGenerating,
                    queueIsFull = !historyOnly && model.queueIsFull,
                    presenceLine = model.presenceLine.takeUnless { historyOnly },
                    allowsNormalChat = !historyOnly && model.allowsNormalChat,
                    showRecallGuide = !historyOnly && model.shouldShowRecallGuideInsteadOfComposer,
                    onSend = { scope.launch { model.submitDraft() } },
                    modifier = Modifier.weight(1f),
                    scrollMessages = true,
                    canLoadMore = !offline && model.nextCursor != null,
                    loadingHistory = model.loadingHistory,
                    onLoadMore = { scope.launch { model.loadMoreHistory() } },
                    onRetryMessage = if (!historyOnly && !offline) {
                        { clientId -> scope.launch { model.retry(clientId) } }
                    } else null,
                    onCancelQueued = if (!historyOnly) {
                        { clientId -> scope.launch { model.cancelQueued(clientId) } }
                    } else null,
                    onRecall = onRecall,
                    showAwaySocialAction = !historyOnly && isAway,
                    onOpenSocial = onOpenSocial,
                    composerMode = if (historyOnly) ChatComposerMode.TEXT else model.composerMode,
                    voicePhase = model.voicePhase,
                    hasVoiceCapability = !historyOnly && model.hasVoiceCapability,
                    isVoiceQuotaBlocked = model.isVoiceQuotaBlocked,
                    playingSpeechMessageId = model.playingSpeechMessageId.takeIf { model.isTtsPlaying },
                    onToggleSpeechBar = if (!historyOnly && model.hasVoiceCapability) {
                        { messageId -> scope.launch { model.toggleSpeechBar(messageId) } }
                    } else null,
                    onSwitchToVoice = { model.setComposerMode(ChatComposerMode.VOICE) },
                    onSwitchToText = { model.setComposerMode(ChatComposerMode.TEXT) },
                    onVoiceHoldStart = {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO,
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) {
                            model.beginVoiceHold()
                        } else {
                            model.onMicrophonePermissionRequesting()
                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    onVoiceHoldUpdate = { durationSec, dyDp ->
                        model.updateVoiceHold(durationSeconds = durationSec, verticalTranslationDp = dyDp)
                    },
                    onVoiceHoldEnd = { cancelled, durationSec ->
                        transcribeJobHolder.value?.cancel()
                        transcribeJobHolder.value = scope.launch {
                            model.finishVoiceHoldAndTranscribe(
                                cancelled = cancelled,
                                durationSeconds = durationSec,
                            )
                        }
                    },
                    onVoiceTap = { model.handleVoiceTap() },
                    onCancelVoiceProcessing = {
                        transcribeJobHolder.value?.cancel()
                        transcribeJobHolder.value = null
                        model.cancelVoiceProcessing()
                    },
                    showsMicrophonePermissionPrompt = !historyOnly && model.showsMicrophonePermissionPrompt,
                    voiceStatusMessage = model.voiceStatusMessage.takeUnless { historyOnly },
                    onDismissMicrophonePermissionPrompt = { model.dismissMicrophonePermissionPrompt() },
                    onOpenMicrophoneSettings = {
                        val intent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null),
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(intent) }
                    },
                )

                if (!historyOnly && !offline && model.allowsNormalChat && !model.isGenerating) {
                    if (model.messages.any { it.status == ChatMessageStatus.QUEUED } && model.mutationError != null) {
                        ChatHeaderButton(
                            label = "重试待发送消息",
                            onClick = { scope.launch { model.resumeQueued() } },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(KelinSpacing.small))
            }
        }
    }
}

@Composable
private fun ChatHeaderButton(
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .heightIn(min = KelinSize.minimumTouchTarget)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(RoundedCornerShape(KelinRadius.small))
            .background(KelinColor.surfaceSecondary.copy(alpha = 0.72f))
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(KelinRadius.small))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.secondary.size,
        )
    }
}

@Composable
private fun ChatBannerRow(
    text: String,
    isError: Boolean,
    actionLabel: String?,
    onAction: () -> Unit,
) {
    val shape = RoundedCornerShape(KelinRadius.small)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (isError) KelinColor.danger.copy(alpha = 0.14f) else KelinColor.accentWarm.copy(alpha = 0.14f),
            )
            .border(
                1.dp,
                if (isError) KelinColor.danger.copy(alpha = 0.35f) else KelinColor.accentWarm.copy(alpha = 0.35f),
                shape,
            )
            .padding(horizontal = KelinSpacing.compact, vertical = KelinSpacing.small),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            color = if (isError) KelinColor.danger else KelinColor.accentWarm,
            fontSize = KelinTypography.secondary.size,
            modifier = Modifier.weight(1f),
        )
        if (actionLabel != null) {
            Text(
                text = actionLabel,
                color = KelinColor.accent,
                fontSize = KelinTypography.secondary.size,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clickable(role = Role.Button, onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}
