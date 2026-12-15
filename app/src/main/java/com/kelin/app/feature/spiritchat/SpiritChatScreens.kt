package com.kelin.app.feature.spiritchat

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelin.app.core.session.SessionSnapshotReader
import com.kelin.app.data.spiritchat.SpiritChatService
import com.kelin.app.data.spiritchat.SpiritChatSocket
import com.kelin.app.data.spiritchat.SpiritChatSocketListener
import com.kelin.app.domain.model.SpiritChatMessage
import com.kelin.app.domain.model.SpiritChatThreadSummary
import com.kelin.app.domain.rules.SpiritChatSendRules
import com.kelin.app.domain.rules.SpiritChatTimeRules
import com.kelin.app.domain.rules.SpiritChatTranscriptItem
import com.kelin.app.domain.rules.SpiritChatTranscriptRules
import com.kelin.app.domain.rules.SpiritChatUnreadRules
import com.kelin.app.domain.rules.V3SpiritGateRules
import com.kelin.app.feature.ask.AskSpiritProfileScreen
import com.kelin.app.feature.ask.AskTabScope
import com.kelin.app.ui.components.KelinPageHeader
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
    const val PEER_HEADER_BUTTON: String = "spirit_chat_peer_header"
    const val EMPTY_MARK: String = "spirit_chat_empty_mark"
    const val LIST_FOOTER: String = "spirit_chat_list_footer"
}

@Composable
internal fun SpiritChatHostScreen(
    scope: SpiritChatScope,
    isOffline: Boolean,
    initialPeerSpiritId: UUID? = null,
    initialPeerName: String = "",
    askScope: AskTabScope? = null,
    onBack: () -> Unit,
    onSpiritMissing: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasSpirit = V3SpiritGateRules.hasSpirit(scope.session.snapshot)
    if (!hasSpirit) {
        BackHandler(onBack = onBack)
        SpiritChatUnavailableScreen(
            onBack = onBack,
            onSpiritMissing = onSpiritMissing,
            modifier = modifier,
        )
        return
    }

    var activePeer by remember(scope, initialPeerSpiritId) {
        mutableStateOf(initialPeerSpiritId?.let { it to initialPeerName })
    }
    var viewingPeerProfile by remember(scope, initialPeerSpiritId) {
        mutableStateOf<Pair<UUID, String>?>(null)
    }

    DisposableEffect(scope.socket, isOffline) {
        if (!isOffline) {
            scope.socket.connect()
        }
        onDispose {
            scope.socket.disconnect()
        }
    }

    val peerProfile = viewingPeerProfile
    if (peerProfile != null && askScope != null) {
        BackHandler { viewingPeerProfile = null }
        AskSpiritProfileScreen(
            spiritId = peerProfile.first,
            spiritName = peerProfile.second,
            official = false,
            scope = askScope,
            isOffline = isOffline,
            onBack = { viewingPeerProfile = null },
            onOpenSpiritChat = { _, _ -> viewingPeerProfile = null },
            modifier = modifier,
        )
        return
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
        val handleOpenPeer: (String) -> Unit = { resolvedName ->
            if (initialPeerSpiritId != null) {
                onBack()
            } else if (askScope != null) {
                viewingPeerProfile = peer.first to resolvedName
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
            onOpenPeer = handleOpenPeer,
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
private fun SpiritChatUnavailableScreen(
    onBack: () -> Unit,
    onSpiritMissing: () -> Unit,
    modifier: Modifier = Modifier,
) {
    KelinConstrainedContentWidth(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(KelinColor.backgroundBase),
        ) {
            KelinPageHeader(
                title = "消息",
                backTitle = "房间",
                onBack = onBack,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = KelinSpacing.pageHorizontal),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = "还不能看消息",
                    color = KelinColor.textPrimary,
                    fontSize = KelinTypography.pageTitle.size,
                    lineHeight = KelinTypography.pageTitle.lineHeight,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "和别的精灵说话，要先有自己的伙伴。",
                    color = KelinColor.textSecondary,
                    fontSize = KelinTypography.secondary.size,
                    lineHeight = KelinTypography.secondary.lineHeight,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .widthIn(max = 280.dp)
                        .padding(top = 10.dp),
                )
                TextButton(
                    onClick = onSpiritMissing,
                    modifier = Modifier.padding(top = KelinSpacing.compact),
                ) {
                    Text(
                        text = "去孵化",
                        color = KelinColor.accent,
                        fontSize = KelinTypography.body.size,
                    )
                }
            }
        }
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
    var pendingDelete by remember { mutableStateOf<SpiritChatThreadSummary?>(null) }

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

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = KelinColor.surfacePrimary,
            titleContentColor = KelinColor.textPrimary,
            textContentColor = KelinColor.textSecondary,
            title = {
                Text(
                    text = "删除这场聊天？只从你这里消失。",
                    fontSize = KelinTypography.cardTitle.size,
                    lineHeight = KelinTypography.cardTitle.lineHeight,
                    fontWeight = FontWeight.Medium,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        model.clearThread(target.threadId, confirmed = true)
                        pendingDelete = null
                    },
                ) {
                    Text("删除", color = KelinColor.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("取消", color = KelinColor.textSecondary)
                }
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
            KelinPageHeader(
                title = "消息",
                backTitle = "房间",
                onBack = onBack,
            )

            if (model.suspended) {
                Text(
                    text = "已在其他设备连接私聊，当前连接已暂停。",
                    color = KelinColor.accentWarm,
                    fontSize = KelinTypography.secondary.size,
                    modifier = Modifier.padding(
                        horizontal = KelinSpacing.pageHorizontal,
                        vertical = KelinSpacing.small,
                    ),
                )
            }

            when {
                model.isLoading && model.items.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = KelinColor.accent)
                    }
                }
                model.items.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = KelinSpacing.pageHorizontal),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        SpiritChatEmptyMark(
                            modifier = Modifier.testTag(SpiritChatTags.EMPTY_MARK),
                        )
                        Text(
                            text = if (model.loadError != null) "这次没有读到" else "暂无消息",
                            color = KelinColor.textPrimary,
                            fontSize = KelinTypography.pageTitle.size,
                            lineHeight = KelinTypography.pageTitle.lineHeight,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 20.dp),
                        )
                        if (model.loadError != null) {
                            TextButton(
                                onClick = { coroutineScope.launch { model.load() } },
                                modifier = Modifier.padding(top = KelinSpacing.small),
                            ) {
                                Text("重试", color = KelinColor.accent, fontSize = KelinTypography.body.size)
                            }
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(
                            start = KelinSpacing.pageHorizontal,
                            end = KelinSpacing.pageHorizontal,
                            top = 5.dp,
                            bottom = KelinSpacing.section,
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        itemsIndexed(
                            items = model.items,
                            key = { _, item -> item.threadId.toString() },
                        ) { index, item ->
                            SwipeToRevealDeleteRow(
                                onRequestDelete = { pendingDelete = item },
                            ) {
                                SpiritChatThreadRow(
                                    item = item,
                                    onOpen = { onOpenThread(item) },
                                )
                            }
                            if (index == model.items.lastIndex && model.hasMore && !model.isLoadingMore && !isOffline) {
                                LaunchedEffect(model.items.size, model.nextCursor) {
                                    model.loadMore()
                                }
                            }
                        }
                        if (model.isLoadingMore) {
                            item(key = "loading_more") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(KelinSpacing.compact),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(
                                        color = KelinColor.accent,
                                        modifier = Modifier.size(24.dp),
                                        strokeWidth = 2.dp,
                                    )
                                }
                            }
                        }
                        item(key = "list_footer") {
                            SpiritChatListFooter(
                                modifier = Modifier.testTag(SpiritChatTags.LIST_FOOTER),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpiritChatThreadRow(
    item: SpiritChatThreadSummary,
    onOpen: () -> Unit,
) {
    val hasUnread = SpiritChatUnreadRules.hasUnread(item.unread)
    val badgeText = SpiritChatUnreadRules.badgeText(item.unread)
    val timeLabel = remember(item.createdAt) {
        SpiritChatTimeRules.listTimeLabel(item.createdAt)
    }
    val accessibility = if (item.peerAvailable) {
        "${item.displayName}，${item.text}，$timeLabel"
    } else {
        "${item.displayName}，这只精灵已经不在"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (item.peerAvailable) 1f else 0.8f)
            .clip(RoundedCornerShape(KelinRadius.standard))
            .background(KelinColor.surfacePrimary.copy(alpha = if (item.peerAvailable) 1f else 0.7f))
            .semantics { contentDescription = accessibility }
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(KelinSpacing.standard),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SpiritChatAvatar(
            avatarUrl = item.avatarUrl,
            highlighted = hasUnread,
            size = 48.dp,
            showUnreadDot = hasUnread,
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(if (item.peerAvailable) 2.dp else 4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(KelinSpacing.small),
                ) {
                    Text(
                        text = item.displayName,
                        color = if (item.peerAvailable) KelinColor.textPrimary else KelinColor.textSecondary,
                        fontSize = KelinTypography.cardTitle.size,
                        lineHeight = KelinTypography.cardTitle.lineHeight,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (!item.peerAvailable) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(KelinColor.surfaceSecondary)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = "离散",
                                color = KelinColor.textSecondary.copy(alpha = 0.7f),
                                fontSize = KelinTypography.label.size,
                                lineHeight = KelinTypography.label.lineHeight,
                                maxLines = 1,
                            )
                        }
                    }
                }
                if (timeLabel.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(KelinSpacing.small))
                    Text(
                        text = timeLabel,
                        color = if (hasUnread) KelinColor.accent else KelinColor.textSecondary.copy(alpha = 0.6f),
                        fontSize = KelinTypography.secondary.size,
                        lineHeight = KelinTypography.secondary.lineHeight,
                        fontWeight = if (hasUnread) FontWeight.Medium else FontWeight.Normal,
                        maxLines = 1,
                    )
                }
            }

            if (item.peerAvailable) {
                Text(
                    text = item.text,
                    color = KelinColor.textSecondary,
                    fontSize = KelinTypography.secondary.size,
                    lineHeight = KelinTypography.secondary.lineHeight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    SpiritBrokenHeartIcon(tint = KelinColor.danger.copy(alpha = 0.9f))
                    Text(
                        text = "这只精灵已经不在",
                        color = KelinColor.danger.copy(alpha = 0.9f),
                        fontSize = KelinTypography.secondary.size,
                        lineHeight = KelinTypography.secondary.lineHeight,
                        maxLines = 1,
                    )
                }
            }
        }

        if (badgeText != null) {
            SpiritChatUnreadPill(text = badgeText)
        }
    }
}

@Composable
private fun SpiritChatListFooter(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = KelinSpacing.largeSection, bottom = KelinSpacing.standard),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(KelinSpacing.small),
    ) {
        Box(
            modifier = Modifier
                .size(4.dp)
                .clip(CircleShape)
                .background(KelinColor.accent.copy(alpha = 0.4f)),
        )
        Text(
            text = "只字片语 · 刻印在此",
            color = KelinColor.textSecondary.copy(alpha = 0.4f),
            fontSize = KelinTypography.label.size,
            lineHeight = KelinTypography.label.lineHeight,
            letterSpacing = 4.sp,
        )
    }
}

@Composable
internal fun SpiritChatScreen(
    peerSpiritId: UUID,
    initialDisplayName: String,
    scope: SpiritChatScope,
    isOffline: Boolean,
    onBack: () -> Unit,
    onOpenPeer: (String) -> Unit = { onBack() },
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
    val listState = rememberLazyListState()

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

    val resolvedPeerName = model.displayName.ifBlank { initialDisplayName.ifBlank { "精灵" } }
    val transcriptItems = remember(model.messages) {
        SpiritChatTranscriptRules.items(model.messages)
    }
    val canCompose = model.peerAvailable && !model.missing && !model.isLoading &&
        (model.loadError == null || model.messages.isNotEmpty()) && !isOffline && !model.suspended

    KelinConstrainedContentWidth(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(KelinColor.backgroundBase)
                .imePadding()
                .testTag(SpiritChatTags.CHAT_SCREEN),
        ) {
            SpiritChatConversationHeader(
                peerName = resolvedPeerName,
                peerAvailable = model.peerAvailable,
                missing = model.missing,
                onBack = onBack,
                onOpenPeer = { onOpenPeer(resolvedPeerName) },
            )

            if (model.suspended) {
                Text(
                    text = "已在其他设备连接私聊，当前连接已暂停。",
                    color = KelinColor.accentWarm,
                    fontSize = KelinTypography.secondary.size,
                    modifier = Modifier.padding(
                        horizontal = KelinSpacing.pageHorizontal,
                        vertical = KelinSpacing.xSmall,
                    ),
                )
            }

            when {
                model.isLoading && model.messages.isEmpty() && !model.missing -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = KelinColor.accent)
                    }
                }
                model.missing -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(KelinSpacing.section),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = SpiritChatModel.MISSING_COPY,
                            color = KelinColor.textSecondary,
                            fontSize = KelinTypography.body.size,
                            lineHeight = KelinTypography.body.lineHeight,
                        )
                    }
                }
                model.loadError != null && model.messages.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(KelinSpacing.section),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(KelinSpacing.small, Alignment.CenterVertically),
                    ) {
                        Text(
                            text = "这次没有取到。重试",
                            color = KelinColor.textSecondary,
                            fontSize = KelinTypography.body.size,
                        )
                        TextButton(onClick = { coroutineScope.launch { model.load() } }) {
                            Text("重试", color = KelinColor.accent, fontSize = KelinTypography.body.size)
                        }
                    }
                }
                model.messages.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(KelinSpacing.section),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "还没有说过话",
                            color = KelinColor.textPrimary,
                            fontSize = KelinTypography.pageTitle.size,
                            lineHeight = KelinTypography.pageTitle.lineHeight,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(
                            horizontal = KelinSpacing.pageHorizontal,
                            vertical = KelinSpacing.standard,
                        ),
                        verticalArrangement = Arrangement.spacedBy(KelinSpacing.small),
                    ) {
                        if (model.hasMore || model.isLoadingOlder || model.olderFailed != null) {
                            item(key = "load_older") {
                                SpiritChatOlderRow(
                                    isLoadingOlder = model.isLoadingOlder,
                                    olderFailed = model.olderFailed != null,
                                    hasMore = model.hasMore && !isOffline,
                                    onLoadOlder = { coroutineScope.launch { model.loadOlder() } },
                                )
                            }
                        }

                        items(
                            items = transcriptItems,
                            key = { it.key },
                        ) { item ->
                            when (item) {
                                is SpiritChatTranscriptItem.Day -> {
                                    Text(
                                        text = item.label,
                                        color = KelinColor.textSecondary,
                                        fontSize = KelinTypography.label.size,
                                        lineHeight = KelinTypography.label.lineHeight,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = KelinSpacing.xSmall),
                                    )
                                }
                                is SpiritChatTranscriptItem.Time -> {
                                    Text(
                                        text = item.label,
                                        color = KelinColor.textSecondary.copy(alpha = 0.7f),
                                        fontSize = KelinTypography.label.size,
                                        lineHeight = KelinTypography.label.lineHeight,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                is SpiritChatTranscriptItem.Message -> {
                                    SpiritChatBubble(
                                        message = item.message,
                                        peerAvatarUrl = model.avatarUrl,
                                        ownAvatarUrl = model.ownAvatarUrl,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!model.missing) {
                SpiritChatComposer(
                    draft = model.draftText,
                    onDraftChange = model::updateDraft,
                    canCompose = canCompose,
                    canSend = model.canSend && canCompose,
                    isOffline = isOffline,
                    errorMessage = model.sendErrorMessage,
                    onSend = { model.send() },
                )
            }
        }
    }
}

@Composable
private fun SpiritChatConversationHeader(
    peerName: String,
    peerAvailable: Boolean,
    missing: Boolean,
    onBack: () -> Unit,
    onOpenPeer: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(KelinColor.backgroundBase.copy(alpha = 0.92f))
            .padding(bottom = KelinSpacing.compact),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        KelinPageHeader(
            onBack = onBack,
            backTitle = "返回",
            titleContent = {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(KelinColor.surfacePrimary)
                        .semantics { contentDescription = "$peerName，查看精灵" }
                        .clickable(role = Role.Button, onClick = onOpenPeer)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag(SpiritChatTags.PEER_HEADER_BUTTON),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(KelinColor.accent),
                    )
                    Text(
                        text = peerName,
                        color = KelinColor.textPrimary,
                        fontSize = KelinTypography.cardTitle.size,
                        lineHeight = KelinTypography.cardTitle.lineHeight,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 180.dp),
                    )
                }
            },
        )
        if (!peerAvailable && !missing) {
            Text(
                text = "这只精灵已经不在",
                color = KelinColor.danger.copy(alpha = 0.9f),
                fontSize = KelinTypography.secondary.size,
                lineHeight = KelinTypography.secondary.lineHeight,
            )
        }
    }
}

@Composable
private fun SpiritChatOlderRow(
    isLoadingOlder: Boolean,
    olderFailed: Boolean,
    hasMore: Boolean,
    onLoadOlder: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = KelinSpacing.xSmall),
        contentAlignment = Alignment.Center,
    ) {
        when {
            isLoadingOlder -> {
                Text(
                    text = "正在取更早的文字",
                    color = KelinColor.textSecondary,
                    fontSize = KelinTypography.secondary.size,
                )
            }
            olderFailed -> {
                Text(
                    text = "这次没有取到。重试",
                    color = KelinColor.textSecondary,
                    fontSize = KelinTypography.secondary.size,
                    modifier = Modifier
                        .clip(RoundedCornerShape(KelinRadius.small))
                        .clickable(role = Role.Button, onClick = onLoadOlder)
                        .padding(horizontal = KelinSpacing.small, vertical = KelinSpacing.xSmall),
                )
            }
            hasMore -> {
                LaunchedEffect(Unit) { onLoadOlder() }
                Spacer(modifier = Modifier.height(1.dp))
            }
        }
    }
}

@Composable
private fun SpiritChatBubble(
    message: SpiritChatMessage,
    peerAvatarUrl: String?,
    ownAvatarUrl: String?,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = if (message.mine) Arrangement.End else Arrangement.Start,
    ) {
        if (message.mine) {
            Spacer(modifier = Modifier.width(48.dp))
        } else {
            SpiritChatAvatar(
                avatarUrl = peerAvatarUrl,
                highlighted = false,
                size = 28.dp,
            )
            Spacer(modifier = Modifier.width(KelinSpacing.small))
        }

        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .clip(RoundedCornerShape(KelinRadius.standard))
                .background(if (message.mine) KelinColor.accentSurface else KelinColor.surfacePrimary)
                .padding(horizontal = 12.dp, vertical = 10.dp),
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
                    lineHeight = KelinTypography.label.lineHeight,
                )
            }
        }

        if (message.mine) {
            Spacer(modifier = Modifier.width(KelinSpacing.small))
            SpiritChatAvatar(
                avatarUrl = ownAvatarUrl,
                highlighted = false,
                size = 28.dp,
            )
        } else {
            Spacer(modifier = Modifier.width(48.dp))
        }
    }
}

@Composable
private fun SpiritChatComposer(
    draft: String,
    onDraftChange: (String) -> Unit,
    canCompose: Boolean,
    canSend: Boolean,
    isOffline: Boolean,
    errorMessage: String?,
    onSend: () -> Unit,
) {
    val length = SpiritChatSendRules.codePointLength(draft)
    val footerNotice = when {
        length > SpiritChatSendRules.MAX_TEXT_LENGTH -> "最多 500 字"
        errorMessage != null -> errorMessage
        isOffline -> "离线状态暂不能发送"
        else -> null
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(KelinColor.backgroundBase)
            .padding(
                start = KelinSpacing.pageHorizontal,
                end = KelinSpacing.pageHorizontal,
                top = KelinSpacing.small,
                bottom = KelinSpacing.compact,
            ),
        verticalArrangement = Arrangement.spacedBy(KelinSpacing.small),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(KelinRadius.standard))
                .background(KelinColor.surfacePrimary.copy(alpha = if (canCompose) 1f else 0.55f))
                .padding(KelinSpacing.compact),
            verticalArrangement = Arrangement.spacedBy(KelinSpacing.small),
        ) {
            BasicTextField(
                value = draft,
                onValueChange = onDraftChange,
                enabled = canCompose,
                maxLines = 4,
                textStyle = TextStyle(
                    color = KelinColor.textPrimary,
                    fontSize = KelinTypography.body.size,
                    lineHeight = KelinTypography.body.lineHeight,
                ),
                cursorBrush = SolidColor(KelinColor.accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(SpiritChatTags.COMPOSER_INPUT),
                decorationBox = { innerTextField ->
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (draft.isEmpty()) {
                            Text(
                                text = "输入文字...",
                                color = KelinColor.textSecondary.copy(alpha = 0.6f),
                                fontSize = KelinTypography.body.size,
                                lineHeight = KelinTypography.body.lineHeight,
                            )
                        }
                        innerTextField()
                    }
                },
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "$length/${SpiritChatSendRules.MAX_TEXT_LENGTH}",
                    color = KelinColor.textSecondary,
                    fontSize = KelinTypography.label.size,
                    lineHeight = KelinTypography.label.lineHeight,
                )
                Spacer(modifier = Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .alpha(if (canSend) 1f else 0.45f)
                        .height(KelinSize.minimumTouchTarget)
                        .clip(RoundedCornerShape(KelinRadius.small))
                        .background(KelinColor.accent)
                        .clickable(enabled = canSend, role = Role.Button, onClick = onSend)
                        .padding(horizontal = 20.dp)
                        .testTag(SpiritChatTags.COMPOSER_SEND),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "发送",
                        color = KelinColor.textPrimary,
                        fontSize = KelinTypography.cardTitle.size,
                        lineHeight = KelinTypography.cardTitle.lineHeight,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }

        if (footerNotice != null) {
            Text(
                text = footerNotice,
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.secondary.size,
                lineHeight = KelinTypography.secondary.lineHeight,
                modifier = Modifier.padding(horizontal = KelinSpacing.xSmall),
            )
        }
    }
}
