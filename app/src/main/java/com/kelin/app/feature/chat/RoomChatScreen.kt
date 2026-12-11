package com.kelin.app.feature.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.domain.model.ChatMessageStatus
import com.kelin.app.domain.model.ChatMutationError
import com.kelin.app.domain.model.RoomHostUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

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
) {
    val update by model.updates.collectAsState()
    update // Read the model again after a queue, history, or draft transition.
    val offline = roomState !is RoomHostUiState.Ready || roomState.isRefreshing

    LaunchedEffect(model, historyOnly, offline) {
        model.isOffline = offline
        model.restore(replayQueued = !historyOnly)
    }

    Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onBack) { Text("返回") }
            if (!historyOnly) TextButton(onClick = onOpenHistory) { Text("历史消息") }
        }
        Text(if (historyOnly) "历史消息" else "和它说话", style = MaterialTheme.typography.titleLarge)
        if (offline) {
            Text("离线 · 只显示本机缓存")
            TextButton(onClick = onReconnect) { Text("重新连接") }
        }
        model.historyError?.let { error ->
            Text(error.copy(), color = MaterialTheme.colorScheme.error)
            if (!offline) TextButton(onClick = { scope.launch { model.restore(replayQueued = false) } }) { Text("重新加载历史") }
        }
        if (!historyOnly) model.mutationError?.let { error ->
            Text(error.copy(), color = MaterialTheme.colorScheme.error)
            if (error == ChatMutationError.Conflict && !offline) {
                TextButton(onClick = onReconnect) { Text("同步房间") }
            }
        }
        if (model.usesStubProvider) Text("联调样例回复", color = MaterialTheme.colorScheme.tertiary)

        Column(Modifier.weight(1f)) {
            if (model.loadingHistory) Text("正在加载历史消息…")
            if (model.messages.isEmpty() && !model.loadingHistory && model.historyError == null) {
                Text(if (offline) "本机还没有缓存的消息。" else "还没有消息。")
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
            )
            if (historyOnly && !offline && model.nextCursor != null) {
                TextButton(
                    onClick = { scope.launch { model.loadMoreHistory() } },
                    enabled = !model.loadingHistory,
                ) { Text("加载更早的消息") }
            }
            if (!historyOnly && !offline && model.allowsNormalChat && !model.isGenerating) {
                if (model.messages.any { it.status == ChatMessageStatus.QUEUED } && model.mutationError != null) {
                    TextButton(onClick = { scope.launch { model.resumeQueued() } }) { Text("重试待发送消息") }
                }
                model.messages.lastOrNull { it.status == ChatMessageStatus.FAILED }?.let { failed ->
                    TextButton(onClick = { scope.launch { model.retry(failed.clientId) } }) { Text("重试失败消息") }
                }
            }
        }
    }
}

private fun ChatMutationError.copy(): String = when (this) {
    ChatMutationError.InvalidInput -> "这条消息无法发送，请检查内容。"
    ChatMutationError.NotAllowed -> "现在不能发送普通对话。"
    ChatMutationError.QueueFull -> "待发送队列已满。"
    ChatMutationError.OfflineBlocked, ChatMutationError.NetworkUnavailable -> "暂时连不上，待发消息会保留。"
    ChatMutationError.Conflict -> "房间已更新，请同步后再试。"
    ChatMutationError.StorageUnavailable -> "暂时无法访问本机消息缓存。"
    ChatMutationError.Unknown -> "消息暂时不可用。"
    is ChatMutationError.Service -> ErrorCopy.app(error).message
}
