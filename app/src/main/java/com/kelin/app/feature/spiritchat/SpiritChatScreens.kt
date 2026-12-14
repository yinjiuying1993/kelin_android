package com.kelin.app.feature.spiritchat

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.core.session.SessionSnapshotReader
import com.kelin.app.data.spiritchat.SpiritChatService
import com.kelin.app.data.spiritchat.SpiritChatSocket
import com.kelin.app.data.spiritchat.SpiritChatSocketListener
import com.kelin.app.domain.model.SpiritChatMessage
import com.kelin.app.domain.model.SpiritChatThreadSummary
import com.kelin.app.domain.rules.SpiritChatSendRules
import com.kelin.app.domain.rules.V3SpiritGateCopy
import com.kelin.app.domain.rules.V3SpiritGateRules
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinConstrainedContentWidth
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography
import kotlinx.coroutines.launch
import java.util.UUID

internal data class SpiritChatScope(
    val session: SessionSnapshotReader,
    val service: SpiritChatService,
    val socket: SpiritChatSocket,
)

object SpiritChatTags {
    const val LIST_SCREEN: String = "spirit_chat_list"
    const val CHAT_SCREEN: String = "spirit_chat_conversation"
    const val COMPOSER_INPUT: String = "spirit_chat_input"
    const val COMPOSER_SEND: String = "spirit_chat_send"
}

@Composable
internal fun SpiritChatHostScreen(
    scope: SpiritChatScope,
    isOffline: Boolean,
    initialPeerSpiritId: UUID? = null,
    initialPeerName: String = "",
    onBack: () -> Unit,
    onSpiritMissing: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasSpirit = V3SpiritGateRules.hasSpirit(scope.session.snapshot)
    if (!hasSpirit) {
        val copy = V3SpiritGateCopy.askBlocked
        KelinConstrainedContentWidth(modifier = modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(KelinColor.backgroundBase)
                    .padding(KelinSpacing.pageHorizontal),
                verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(copy.title, color = KelinColor.textPrimary, fontSize = KelinTypography.pageTitle.size)
                Text(copy.message, color = KelinColor.textSecondary, fontSize = KelinTypography.body.size)
                TextButton(onClick = onSpiritMissing) { Text(copy.recoveryActionTitle ?: "开始孵化") }
            }
        }
        return
    }

    var activePeer by remember(scope, initialPeerSpiritId) {
        mutableStateOf(initialPeerSpiritId?.let { it to initialPeerName })
    }

    DisposableEffect(scope.socket, isOffline) {
        if (!isOffline) {
            scope.socket.connect()
        }
        onDispose {
            scope.socket.disconnect()
        }
    }

    val peer = activePeer
    if (peer != null) {
        val handleBack = {
            if (initialPeerSpiritId != null) {
                onBack()
            } else {
                activePeer = null
            }
        }
        BackHandler(onBack = handleBack)
        SpiritChatScreen(
            peerSpiritId = peer.first,
            initialDisplayName = peer.second,
            scope = scope,
            isOffline = isOffline,
            onBack = handleBack,
            modifier = modifier,
        )
    } else {
        BackHandler(onBack = onBack)
        SpiritChatListScreen(
            scope = scope,
            isOffline = isOffline,
            onBack = onBack,
            onOpenThread = { summary -> activePeer = summary.spiritId to summary.displayName },
            modifier = modifier,
        )
    }
}

@Composable
internal fun SpiritChatListScreen(
    scope: SpiritChatScope,
    isOffline: Boolean,
    onBack: () -> Unit,
    onOpenThread: (SpiritChatThreadSummary) -> Unit,
    modifier: Modifier = Modifier,
) {
    val model = remember(scope) {
        SpiritChatListModel(
            session = scope.session,
            service = scope.service,
            socket = scope.socket,
            isOffline = isOffline,
        )
    }
    val update by model.updates.collectAsState()
    update
    val coroutineScope = rememberCoroutineScope()
    var confirmClear by remember { mutableStateOf<SpiritChatThreadSummary?>(null) }

    DisposableEffect(model, scope.socket) {
        model.attachSocket()
        val reconnectListener = object : SpiritChatSocketListener {
            override fun onConnected(isReconnect: Boolean) {
                if (isReconnect) {
                    coroutineScope.launch { model.onGapFill() }
                }
            }
        }
        scope.socket.addListener(reconnectListener)
        onDispose {
            scope.socket.removeListener(reconnectListener)
            model.detachSocket()
        }
    }

    LaunchedEffect(model, isOffline) {
        model.isOffline = isOffline
        model.load()
    }

    confirmClear?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmClear = null },
            title = { Text("删除这场对话？") },
            text = { Text("将隐藏与「${target.displayName}」的私聊记录。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        model.clearThread(target.threadId)
                        confirmClear = null
                    },
                ) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = null }) { Text("取消") }
            },
        )
    }

    KelinConstrainedContentWidth(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(KelinColor.backgroundBase)
                .testTag(SpiritChatTags.LIST_SCREEN),
        ) {
            SpiritChatHeader(
                title = if (model.unreadTotal > 0) "精灵私聊 (${model.unreadTotal})" else "精灵私聊",
                onBack = onBack,
            )

            if (model.suspended) {
                Text(
                    text = "已在其他设备连接私聊，当前连接已暂停。",
                    color = KelinColor.accentWarm,
                    fontSize = KelinTypography.secondary.size,
                    modifier = Modifier.padding(horizontal = KelinSpacing.pageHorizontal, vertical = KelinSpacing.small),
                )
            }

            model.loadError?.let { error ->
                val copy = ErrorCopy.app(error)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = KelinSpacing.pageHorizontal, vertical = KelinSpacing.small)
                        .clip(RoundedCornerShape(KelinRadius.small))
                        .background(KelinColor.surfaceSecondary)
                        .padding(KelinSpacing.compact),
                ) {
                    Text(copy.message, color = KelinColor.danger, fontSize = KelinTypography.secondary.size)
                    TextButton(onClick = { coroutineScope.launch { model.load() } }) {
                        Text(copy.recoveryActionTitle ?: "重试", color = KelinColor.primaryTint)
                    }
                }
            }

            when {
                model.isLoading && model.items.isEmpty() -> {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = KelinColor.accent)
                    }
                }
                model.items.isEmpty() && model.loadError == null -> {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth().padding(KelinSpacing.section),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("还没有精灵私聊", color = KelinColor.textSecondary, fontSize = KelinTypography.body.size)
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = KelinSpacing.pageHorizontal),
                        verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
                    ) {
                        itemsIndexed(model.items, key = { _, item -> item.threadId.toString() }) { index, item ->
                            SpiritChatThreadRow(
                                item = item,
                                onOpen = { onOpenThread(item) },
                                onRequestClear = { confirmClear = item },
                            )
                            if (index == model.items.lastIndex && model.hasMore && !model.isLoadingMore && !isOffline) {
                                LaunchedEffect(model.items.size, model.nextCursor) {
                                    model.loadMore()
                                }
                            }
                        }
                        if (model.isLoadingMore) {
                            item(key = "loading_more") {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(KelinSpacing.compact),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(color = KelinColor.accent)
                                }
                            }
                        }
                        item(key = "list_spacer") { Spacer(modifier = Modifier.height(KelinSpacing.section)) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SpiritChatScreen(
    peerSpiritId: UUID,
    initialDisplayName: String,
    scope: SpiritChatScope,
    isOffline: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val model = remember(scope, peerSpiritId) {
        SpiritChatModel(
            peerSpiritId = peerSpiritId,
            session = scope.session,
            service = scope.service,
            socket = scope.socket,
            initialDisplayName = initialDisplayName,
            isOffline = isOffline,
        )
    }
    val update by model.updates.collectAsState()
    update
    val coroutineScope = rememberCoroutineScope()

    DisposableEffect(model, scope.socket) {
        model.isVisible = true
        model.attachSocket()
        val reconnectListener = object : SpiritChatSocketListener {
            override fun onConnected(isReconnect: Boolean) {
                if (isReconnect) {
                    coroutineScope.launch { model.onGapFill() }
                } else {
                    model.sendReadIfVisible()
                }
            }
        }
        scope.socket.addListener(reconnectListener)
        onDispose {
            model.isVisible = false
            scope.socket.removeListener(reconnectListener)
            model.detachSocket()
        }
    }

    LaunchedEffect(model, isOffline) {
        model.isOffline = isOffline
        model.load()
    }

    KelinConstrainedContentWidth(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(KelinColor.backgroundBase)
                .testTag(SpiritChatTags.CHAT_SCREEN),
        ) {
            SpiritChatHeader(
                title = model.displayName.ifBlank { initialDisplayName.ifBlank { "精灵私聊" } },
                onBack = onBack,
            )

            if (model.suspended) {
                Text(
                    text = "已在其他设备连接私聊，当前连接已暂停。",
                    color = KelinColor.accentWarm,
                    fontSize = KelinTypography.secondary.size,
                    modifier = Modifier.padding(horizontal = KelinSpacing.pageHorizontal, vertical = KelinSpacing.xSmall),
                )
            }

            when {
                model.missing -> {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth().padding(KelinSpacing.section),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = SpiritChatModel.MISSING_COPY,
                            color = KelinColor.textSecondary,
                            fontSize = KelinTypography.body.size,
                        )
                    }
                }
                model.isLoading && model.messages.isEmpty() -> {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = KelinColor.accent)
                    }
                }
                else -> {
                    model.loadError?.let { error ->
                        val copy = ErrorCopy.app(error)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = KelinSpacing.pageHorizontal, vertical = KelinSpacing.xSmall),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(copy.message, color = KelinColor.danger, fontSize = KelinTypography.secondary.size)
                            TextButton(onClick = { coroutineScope.launch { model.load() } }) {
                                Text("重试", color = KelinColor.primaryTint)
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = KelinSpacing.pageHorizontal),
                        verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
                    ) {
                        if (model.hasMore) {
                            item(key = "load_older") {
                                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    if (model.isLoadingOlder) {
                                        CircularProgressIndicator(color = KelinColor.accent)
                                    } else {
                                        TextButton(onClick = { coroutineScope.launch { model.loadOlder() } }) {
                                            Text(
                                                text = if (model.olderFailed != null) "加载更早消息失败，点击重试" else "加载更早的消息",
                                                color = KelinColor.primaryTint,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        items(
                            items = model.messages,
                            key = { msg -> msg.id?.toString() ?: msg.pendingClientId?.toString() ?: "${msg.seq}_${msg.text}" },
                        ) { message ->
                            SpiritChatBubble(message = message)
                        }

                        item(key = "chat_bottom_space") { Spacer(modifier = Modifier.height(KelinSpacing.small)) }
                    }

                    SpiritChatComposer(
                        draft = model.draftText,
                        onDraftChange = model::updateDraft,
                        canSend = model.canSend,
                        peerAvailable = model.peerAvailable,
                        isOffline = isOffline,
                        errorMessage = model.sendErrorMessage,
                        onSend = { model.send() },
                    )
                }
            }
        }
    }
}

@Composable
private fun SpiritChatHeader(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = KelinSize.pageHeaderHeight)
            .padding(horizontal = KelinSpacing.pageHorizontal, vertical = KelinSpacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "返回",
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.body.size,
            modifier = Modifier
                .clip(RoundedCornerShape(KelinRadius.small))
                .clickable(role = Role.Button, onClick = onBack)
                .padding(horizontal = KelinSpacing.small, vertical = KelinSpacing.xSmall),
        )
        Text(
            text = title,
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.pageTitle.size,
            lineHeight = KelinTypography.pageTitle.lineHeight,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(start = KelinSpacing.small),
        )
    }
}

@Composable
private fun SpiritChatThreadRow(
    item: SpiritChatThreadSummary,
    onOpen: () -> Unit,
    onRequestClear: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(KelinRadius.standard))
            .background(KelinColor.surfacePrimary)
            .border(1.dp, KelinColor.borderSubtle, RoundedCornerShape(KelinRadius.standard))
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(KelinSpacing.standard),
        verticalArrangement = Arrangement.spacedBy(KelinSpacing.xSmall),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (item.peerAvailable) item.displayName else "${item.displayName}（暂不可用）",
                color = KelinColor.textPrimary,
                fontSize = KelinTypography.cardTitle.size,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (item.unread > 0) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(KelinRadius.small))
                        .background(KelinColor.accent)
                        .padding(horizontal = KelinSpacing.small, vertical = 2.dp),
                ) {
                    Text(
                        text = item.unread.toString(),
                        color = KelinColor.textPrimary,
                        fontSize = KelinTypography.label.size,
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = item.text,
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.secondary.size,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onRequestClear) {
                Text("删除", color = KelinColor.textSecondary, fontSize = KelinTypography.label.size)
            }
        }
    }
}

@Composable
private fun SpiritChatBubble(message: SpiritChatMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.mine) Arrangement.End else Arrangement.Start,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 310.dp)
                .clip(RoundedCornerShape(KelinRadius.standard))
                .background(if (message.mine) KelinColor.accentSurface else KelinColor.surfaceSecondary)
                .padding(KelinSpacing.compact),
            verticalArrangement = Arrangement.spacedBy(KelinSpacing.xSmall),
        ) {
            Text(
                text = message.text,
                color = KelinColor.textPrimary,
                fontSize = KelinTypography.body.size,
                lineHeight = KelinTypography.body.lineHeight,
            )
            if (message.isPending) {
                Text(
                    text = "发送中…",
                    color = KelinColor.textSecondary,
                    fontSize = KelinTypography.label.size,
                )
            }
        }
    }
}

@Composable
private fun SpiritChatComposer(
    draft: String,
    onDraftChange: (String) -> Unit,
    canSend: Boolean,
    peerAvailable: Boolean,
    isOffline: Boolean,
    errorMessage: String?,
    onSend: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(KelinColor.surfacePrimary)
            .padding(horizontal = KelinSpacing.pageHorizontal, vertical = KelinSpacing.compact),
        verticalArrangement = Arrangement.spacedBy(KelinSpacing.xSmall),
    ) {
        if (!peerAvailable) {
            Text(
                text = "对方精灵暂时无法接收消息。",
                color = KelinColor.accentWarm,
                fontSize = KelinTypography.secondary.size,
            )
        }
        errorMessage?.let { msg ->
            Text(text = msg, color = KelinColor.danger, fontSize = KelinTypography.secondary.size)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(KelinSpacing.small),
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = onDraftChange,
                enabled = peerAvailable && !isOffline,
                placeholder = {
                    Text(
                        text = when {
                            !peerAvailable -> "对方暂不可用"
                            isOffline -> "离线状态暂不能发送"
                            else -> "发一句私聊…"
                        },
                        color = KelinColor.textSecondary,
                    )
                },
                maxLines = 4,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = KelinColor.textPrimary,
                    unfocusedTextColor = KelinColor.textPrimary,
                    disabledTextColor = KelinColor.textSecondary,
                    focusedContainerColor = KelinColor.backgroundBase,
                    unfocusedContainerColor = KelinColor.backgroundBase,
                    disabledContainerColor = KelinColor.backgroundBase,
                    focusedBorderColor = KelinColor.accent,
                    unfocusedBorderColor = KelinColor.borderSubtle,
                    cursorColor = KelinColor.accent,
                ),
                shape = RoundedCornerShape(KelinRadius.small),
                modifier = Modifier
                    .weight(1f)
                    .testTag(SpiritChatTags.COMPOSER_INPUT),
            )
            Button(
                onClick = onSend,
                enabled = canSend,
                shape = RoundedCornerShape(KelinRadius.small),
                colors = ButtonDefaults.buttonColors(
                    containerColor = KelinColor.accent,
                    contentColor = KelinColor.textPrimary,
                    disabledContainerColor = KelinColor.surfaceSecondary,
                    disabledContentColor = KelinColor.textSecondary,
                ),
                modifier = Modifier.testTag(SpiritChatTags.COMPOSER_SEND),
            ) {
                Text("发送")
            }
        }
        Text(
            text = "${SpiritChatSendRules.codePointLength(draft)}/${SpiritChatSendRules.MAX_TEXT_LENGTH}",
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.label.size,
        )
    }
}
