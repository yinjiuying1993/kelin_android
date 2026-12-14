package com.kelin.app.feature.social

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelin.app.domain.model.Friend
import com.kelin.app.domain.model.VisitCardBox
import com.kelin.app.domain.model.VisitCardDetail
import com.kelin.app.domain.model.VisitCardRow
import com.kelin.app.domain.rules.VisitCardRules
import com.kelin.app.feature.room.KelinScreenBackground
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinConstrainedContentWidth
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography
import kotlinx.coroutines.launch

private enum class FootprintsSubView {
    MAIN,
    LETTER_CARD,
    REPLY_CARD,
    MANAGE_FRIENDS,
}

@Composable
internal fun FootprintsScreen(
    controller: FootprintsController,
    isOffline: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by controller.state.collectAsState()
    val scope = rememberCoroutineScope()
    var subView by remember { mutableStateOf(FootprintsSubView.MAIN) }
    var pendingDeleteFriend by remember { mutableStateOf<Friend?>(null) }

    LaunchedEffect(controller, isOffline) {
        controller.refreshAll(isOffline = isOffline)
    }

    pendingDeleteFriend?.let { friend ->
        AlertDialog(
            onDismissRequest = { pendingDeleteFriend = null },
            title = { Text("不再让它们来往？") },
            text = { Text("已有明信片仍会保留。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteFriend = null
                        scope.launch { controller.removeFriend(friend.friendId, isOffline = isOffline) }
                    },
                ) {
                    Text("解除", color = KelinColor.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteFriend = null }) {
                    Text("取消", color = KelinColor.textSecondary)
                }
            },
        )
    }

    KelinScreenBackground(modifier = modifier) {
        KelinConstrainedContentWidth {
            when (subView) {
                FootprintsSubView.MAIN -> FootprintsMainContent(
                    state = state,
                    isOffline = isOffline,
                    onBack = onBack,
                    onOpenManage = { subView = FootprintsSubView.MANAGE_FRIENDS },
                    onOpenLetterCard = { subView = FootprintsSubView.LETTER_CARD },
                    onSelectBox = { box -> scope.launch { controller.selectBox(box, isOffline = isOffline) } },
                    onOpenCard = { cardId -> scope.launch { controller.openCard(cardId, isOffline = isOffline) } },
                    onCloseDetail = { controller.closeDetail() },
                    onOpenReply = { subView = FootprintsSubView.REPLY_CARD },
                )
                FootprintsSubView.LETTER_CARD -> LetterCardEditor(
                    initialText = state.outgoingDraftText,
                    isSaving = state.isSavingDraft,
                    bannerMessage = state.bannerMessage,
                    onBack = { subView = FootprintsSubView.MAIN },
                    onClear = {
                        scope.launch {
                            if (controller.clearOutgoingDraft(isOffline = isOffline)) {
                                subView = FootprintsSubView.MAIN
                            }
                        }
                    },
                    onSave = { text ->
                        scope.launch {
                            if (controller.saveOutgoingDraft(text, isOffline = isOffline)) {
                                subView = FootprintsSubView.MAIN
                            }
                        }
                    },
                )
                FootprintsSubView.REPLY_CARD -> {
                    val detail = state.selectedDetail
                    if (detail == null) {
                        subView = FootprintsSubView.MAIN
                    } else {
                        ReplyCardEditor(
                            detail = detail,
                            isSubmitting = state.isReplying,
                            bannerMessage = state.bannerMessage,
                            onBack = { subView = FootprintsSubView.MAIN },
                            onSubmit = { body ->
                                scope.launch {
                                    if (controller.submitReply(detail.row.id, body, isOffline = isOffline)) {
                                        subView = FootprintsSubView.MAIN
                                    }
                                }
                            },
                        )
                    }
                }
                FootprintsSubView.MANAGE_FRIENDS -> ManageFriendsView(
                    ownInviteCode = controller.ownInviteCode,
                    friends = state.friends,
                    isMutating = state.isMutatingFriend,
                    bannerMessage = state.bannerMessage,
                    onBack = { subView = FootprintsSubView.MAIN },
                    onAddFriend = { code -> scope.launch { controller.addFriend(code, isOffline = isOffline) } },
                    onRequestDelete = { friend -> pendingDeleteFriend = friend },
                )
            }
        }
    }
}

@Composable
private fun FootprintsMainContent(
    state: FootprintsUiState,
    isOffline: Boolean,
    onBack: () -> Unit,
    onOpenManage: () -> Unit,
    onOpenLetterCard: () -> Unit,
    onSelectBox: (VisitCardBox) -> Unit,
    onOpenCard: (java.util.UUID) -> Unit,
    onCloseDetail: () -> Unit,
    onOpenReply: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = KelinSpacing.pageHorizontal, vertical = KelinSpacing.small),
        verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = KelinSize.pageHeaderHeight),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            FootprintsPillButton(label = "房间", onClick = onBack)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(KelinColor.accent),
                )
                Text(
                    text = FootprintsPresentationRules.TITLE,
                    color = KelinColor.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            FootprintsPillButton(label = "往来设置", onClick = onOpenManage)
        }

        if (isOffline) {
            FootprintsBanner(text = "连不上，房间还在")
        }
        state.bannerMessage?.let { msg ->
            FootprintsBanner(text = msg)
        }

        // Two-segment switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(KelinRadius.standard))
                .background(KelinColor.surfaceSecondary.copy(alpha = 0.72f))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SegmentTab(
                label = FootprintsPresentationRules.TAB_INBOX,
                selected = state.selectedBox == VisitCardBox.INBOX,
                showDot = state.hasUnreadInbox,
                onClick = { onSelectBox(VisitCardBox.INBOX) },
                modifier = Modifier.weight(1f),
            )
            SegmentTab(
                label = FootprintsPresentationRules.TAB_OUTBOX,
                selected = state.selectedBox == VisitCardBox.OUTBOX,
                showDot = false,
                onClick = { onSelectBox(VisitCardBox.OUTBOX) },
                modifier = Modifier.weight(1f),
            )
        }

        // Outgoing letter card capsule
        val capsuleShape = RoundedCornerShape(KelinRadius.standard)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(capsuleShape)
                .background(KelinColor.surfacePrimary)
                .border(1.dp, KelinColor.borderSubtle, capsuleShape)
                .clickable(role = Role.Button, onClick = onOpenLetterCard)
                .padding(KelinSpacing.standard),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = FootprintsPresentationRules.OUTGOING_TITLE,
                    color = KelinColor.textPrimary,
                    fontSize = KelinTypography.body.size,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = if (state.outgoingDraftReady) "已备好留言 · 下次出门会自动捎上" else FootprintsPresentationRules.OUTGOING_SUBTITLE,
                    color = KelinColor.textSecondary,
                    fontSize = KelinTypography.secondary.size,
                )
            }
            Text(
                text = "写一张 >",
                color = KelinColor.accent,
                fontSize = KelinTypography.secondary.size,
                fontWeight = FontWeight.Medium,
            )
        }

        // Selected detail card inline panel if open
        state.selectedDetail?.let { detail ->
            VisitCardDetailPanel(
                detail = detail,
                box = state.selectedBox,
                onClose = onCloseDetail,
                onReply = onOpenReply,
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
        ) {
            if (state.isLoading && state.visibleCards.isEmpty()) {
                Text(
                    text = "正在同步足迹…",
                    color = KelinColor.textSecondary,
                    fontSize = KelinTypography.secondary.size,
                )
            } else if (state.visibleCards.isEmpty()) {
                val emptyShape = RoundedCornerShape(KelinRadius.standard)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(emptyShape)
                        .background(KelinColor.surfacePrimary)
                        .border(1.dp, KelinColor.borderSubtle, emptyShape)
                        .padding(KelinSpacing.section),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(KelinSpacing.small),
                ) {
                    Text(
                        text = FootprintsPresentationRules.EMPTY_TITLE,
                        color = KelinColor.textPrimary,
                        fontSize = KelinTypography.cardTitle.size,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = FootprintsPresentationRules.EMPTY_BODY,
                        color = KelinColor.textSecondary,
                        fontSize = KelinTypography.body.size,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                for (card in state.visibleCards) {
                    VisitCardRowItem(
                        card = card,
                        onClick = { onOpenCard(card.id) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(KelinSpacing.small))
            Text(
                text = FootprintsPresentationRules.FOOTER_COPY,
                color = KelinColor.textTertiary,
                fontSize = KelinTypography.label.size,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(KelinSpacing.standard))
        }
    }
}

@Composable
private fun VisitCardRowItem(
    card: VisitCardRow,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(KelinRadius.standard)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(KelinColor.surfacePrimary)
            .border(1.dp, KelinColor.borderSubtle, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(KelinSpacing.standard),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (card.unread) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(KelinColor.accent),
                    )
                }
                Text(
                    text = card.peer.title,
                    color = KelinColor.textPrimary,
                    fontSize = KelinTypography.body.size,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(
                text = if (card.official) "官方来访" else card.occurredAt.take(10),
                color = KelinColor.textTertiary,
                fontSize = KelinTypography.label.size,
            )
        }
        val preview = VisitCardRules.letterText(card).ifBlank { "留下了一张足迹卡片。" }
        Text(
            text = preview,
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.secondary.size,
        )
    }
}

@Composable
private fun VisitCardDetailPanel(
    detail: VisitCardDetail,
    box: VisitCardBox,
    onClose: () -> Unit,
    onReply: () -> Unit,
) {
    val shape = RoundedCornerShape(KelinRadius.standard)
    val canReply = !detail.row.official && VisitCardRules.allowsReply(box, detail.row.replyStatus)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(KelinColor.surfaceSecondary)
            .border(1.dp, KelinColor.accent.copy(alpha = 0.35f), shape)
            .padding(KelinSpacing.standard),
        verticalArrangement = Arrangement.spacedBy(KelinSpacing.small),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${detail.row.peer.title} · 来访详情",
                color = KelinColor.textPrimary,
                fontSize = KelinTypography.body.size,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "收起",
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.secondary.size,
                modifier = Modifier.clickable(role = Role.Button, onClick = onClose),
            )
        }
        Text(
            text = VisitCardRules.letterText(detail.row).ifBlank { "这张卡片没有附带文字。" },
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.body.size,
        )
        detail.reply?.body?.takeIf { it.isNotBlank() }?.let { replyBody ->
            Text(
                text = "回音：$replyBody",
                color = KelinColor.accent,
                fontSize = KelinTypography.secondary.size,
            )
        }
        if (canReply) {
            FootprintsPillButton(label = "回一张卡", onClick = onReply)
        }
    }
}

@Composable
private fun LetterCardEditor(
    initialText: String,
    isSaving: Boolean,
    bannerMessage: String?,
    onBack: () -> Unit,
    onClear: () -> Unit,
    onSave: (String) -> Unit,
) {
    var text by remember(initialText) { mutableStateOf(initialText) }
    val valid = text.trim().isNotEmpty() && text.trim().length <= FootprintsPresentationRules.NOTE_LIMIT

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = KelinSpacing.pageHorizontal, vertical = KelinSpacing.small),
        verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = KelinSize.pageHeaderHeight),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            FootprintsPillButton(label = "返回", onClick = onBack)
            Text("留言卡", color = KelinColor.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            FootprintsPillButton(label = "清空", onClick = onClear)
        }
        bannerMessage?.let { FootprintsBanner(text = it) }
        Text(
            text = "它出门时会把这张卡留下。",
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.secondary.size,
        )
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            placeholder = { Text("写下想捎去的话…", color = KelinColor.textTertiary) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = KelinColor.textPrimary,
                unfocusedTextColor = KelinColor.textPrimary,
                focusedBorderColor = KelinColor.accent,
                unfocusedBorderColor = KelinColor.borderSubtle,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 140.dp),
        )
        Text(
            text = "${text.trim().length}/${FootprintsPresentationRules.NOTE_LIMIT}",
            color = if (text.trim().length > FootprintsPresentationRules.NOTE_LIMIT) KelinColor.danger else KelinColor.textTertiary,
            fontSize = KelinTypography.label.size,
            modifier = Modifier.align(Alignment.End),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .clip(RoundedCornerShape(KelinRadius.standard))
                .background(if (valid && !isSaving) KelinColor.accent else KelinColor.surfaceSecondary)
                .clickable(enabled = valid && !isSaving, role = Role.Button) { onSave(text) },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (isSaving) "保存中…" else "收好留言卡",
                color = KelinColor.textPrimary,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun ReplyCardEditor(
    detail: VisitCardDetail,
    isSubmitting: Boolean,
    bannerMessage: String?,
    onBack: () -> Unit,
    onSubmit: (String) -> Unit,
) {
    var text by remember { mutableStateOf("") }
    val valid = text.trim().isNotEmpty() && text.trim().length <= FootprintsPresentationRules.NOTE_LIMIT

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = KelinSpacing.pageHorizontal, vertical = KelinSpacing.small),
        verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = KelinSize.pageHeaderHeight),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            FootprintsPillButton(label = "留言", onClick = onBack)
            Text("回赠卡", color = KelinColor.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            FootprintsPillButton(label = "清空", onClick = { text = "" })
        }
        bannerMessage?.let { FootprintsBanner(text = it) }
        Text(
            text = "回赠给：${detail.row.peer.title}",
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.secondary.size,
        )
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            placeholder = { Text("写下你的回音…", color = KelinColor.textTertiary) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = KelinColor.textPrimary,
                unfocusedTextColor = KelinColor.textPrimary,
                focusedBorderColor = KelinColor.accent,
                unfocusedBorderColor = KelinColor.borderSubtle,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 140.dp),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .clip(RoundedCornerShape(KelinRadius.standard))
                .background(if (valid && !isSubmitting) KelinColor.accent else KelinColor.surfaceSecondary)
                .clickable(enabled = valid && !isSubmitting, role = Role.Button) { onSubmit(text) },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (isSubmitting) "寄出中…" else "寄出回赠卡",
                color = KelinColor.textPrimary,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun ManageFriendsView(
    ownInviteCode: String,
    friends: List<Friend>,
    isMutating: Boolean,
    bannerMessage: String?,
    onBack: () -> Unit,
    onAddFriend: (String) -> Unit,
    onRequestDelete: (Friend) -> Unit,
) {
    var codeInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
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
            FootprintsPillButton(label = "返回", onClick = onBack)
            Text("往来设置", color = KelinColor.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        }
        bannerMessage?.let { FootprintsBanner(text = it) }

        val cardShape = RoundedCornerShape(KelinRadius.standard)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(KelinColor.surfacePrimary)
                .border(1.dp, KelinColor.borderSubtle, cardShape)
                .padding(KelinSpacing.standard),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("你的灵体邀请码", color = KelinColor.textSecondary, fontSize = KelinTypography.secondary.size)
            Text(
                text = ownInviteCode.ifBlank { "—" },
                color = KelinColor.textPrimary,
                fontSize = KelinTypography.cardTitle.size,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(KelinSpacing.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = codeInput,
                onValueChange = { codeInput = it },
                placeholder = { Text("输入好友邀请码", color = KelinColor.textTertiary) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = KelinColor.textPrimary,
                    unfocusedTextColor = KelinColor.textPrimary,
                    focusedBorderColor = KelinColor.accent,
                    unfocusedBorderColor = KelinColor.borderSubtle,
                ),
                modifier = Modifier.weight(1f),
            )
            FootprintsPillButton(
                label = if (isMutating) "…" else "添加",
                onClick = {
                    if (codeInput.isNotBlank() && !isMutating) {
                        val code = codeInput
                        codeInput = ""
                        onAddFriend(code)
                    }
                },
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(KelinSpacing.small),
        ) {
            if (friends.isEmpty()) {
                Text(
                    text = FootprintsPresentationRules.NO_FRIENDS_COPY,
                    color = KelinColor.textSecondary,
                    fontSize = KelinTypography.body.size,
                )
            } else {
                for (friend in friends) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(KelinColor.surfacePrimary)
                            .border(1.dp, KelinColor.borderSubtle, cardShape)
                            .padding(KelinSpacing.standard),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = friend.spirit.title,
                            color = KelinColor.textPrimary,
                            fontSize = KelinTypography.body.size,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "解除",
                            color = KelinColor.danger,
                            fontSize = KelinTypography.secondary.size,
                            modifier = Modifier.clickable(role = Role.Button) { onRequestDelete(friend) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SegmentTab(
    label: String,
    selected: Boolean,
    showDot: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(KelinRadius.small))
            .background(if (selected) KelinColor.surfacePrimary else Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = if (selected) KelinColor.textPrimary else KelinColor.textSecondary,
            fontSize = KelinTypography.secondary.size,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
        if (showDot) {
            Spacer(modifier = Modifier.size(6.dp))
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(KelinColor.accent),
            )
        }
    }
}

@Composable
private fun FootprintsPillButton(
    label: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .heightIn(min = KelinSize.minimumTouchTarget)
            .clip(RoundedCornerShape(KelinRadius.small))
            .background(KelinColor.surfaceSecondary.copy(alpha = 0.72f))
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(KelinRadius.small))
            .clickable(role = Role.Button, onClick = onClick)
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
private fun FootprintsBanner(text: String) {
    val shape = RoundedCornerShape(KelinRadius.small)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(KelinColor.accentWarm.copy(alpha = 0.14f))
            .border(1.dp, KelinColor.accentWarm.copy(alpha = 0.35f), shape)
            .padding(horizontal = KelinSpacing.compact, vertical = KelinSpacing.small),
    ) {
        Text(
            text = text,
            color = KelinColor.accentWarm,
            fontSize = KelinTypography.secondary.size,
        )
    }
}
