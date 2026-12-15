package com.kelin.app.feature.social

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.kelin.app.domain.model.Friend
import com.kelin.app.domain.model.Postcard
import com.kelin.app.domain.model.VisitCardBox
import com.kelin.app.domain.model.VisitCardDetail
import com.kelin.app.domain.model.VisitCardRow
import com.kelin.app.domain.rules.VisitCardRules
import com.kelin.app.feature.room.KelinScreenBackground
import com.kelin.app.ui.components.KelinRemoteImage
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinConstrainedContentWidth
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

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
    val context = LocalContext.current
    val mediaHelper = remember(context) { FootprintsVoiceMediaHelper(context) }
    var subView by remember { mutableStateOf(FootprintsSubView.MAIN) }
    var pendingDeleteFriend by remember { mutableStateOf<Friend?>(null) }
    var playingRemoteUrl by remember { mutableStateOf<String?>(null) }

    DisposableEffect(mediaHelper) {
        onDispose { mediaHelper.stopAll() }
    }

    LaunchedEffect(subView) {
        mediaHelper.stopAll()
        playingRemoteUrl = null
    }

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

    val toggleRemoteVoice: (String) -> Unit = { rawUrl ->
        val resolved = controller.rewriteMediaUrl(rawUrl) ?: rawUrl
        if (playingRemoteUrl == resolved && mediaHelper.isPlaying) {
            mediaHelper.stopPlayback()
            playingRemoteUrl = null
        } else {
            playingRemoteUrl = resolved
            scope.launch {
                mediaHelper.playRemoteUrl(
                    url = resolved,
                    onCompleted = { playingRemoteUrl = null },
                    onError = { playingRemoteUrl = null },
                )
            }
        }
    }

    KelinScreenBackground(modifier = modifier) {
        KelinConstrainedContentWidth {
            when (subView) {
                FootprintsSubView.MAIN -> FootprintsMainContent(
                    state = state,
                    isOffline = isOffline,
                    playingVoiceUrl = playingRemoteUrl,
                    rewriteUrl = controller::rewriteMediaUrl,
                    onBack = onBack,
                    onOpenManage = { subView = FootprintsSubView.MANAGE_FRIENDS },
                    onOpenLetterCard = { subView = FootprintsSubView.LETTER_CARD },
                    onSelectBox = { box -> scope.launch { controller.selectBox(box, isOffline = isOffline) } },
                    onOpenCard = { cardId -> scope.launch { controller.openCard(cardId, isOffline = isOffline) } },
                    onCloseDetail = { controller.closeDetail() },
                    onOpenReply = { subView = FootprintsSubView.REPLY_CARD },
                    onOpenPostcard = { postcardId -> scope.launch { controller.openPostcard(postcardId, isOffline = isOffline) } },
                    onMarkPostcardRead = { postcardId -> scope.launch { controller.markPostcardRead(postcardId, isOffline = isOffline) } },
                    onClosePostcard = { controller.closePostcard() },
                    onPlayVoice = toggleRemoteVoice,
                )
                FootprintsSubView.LETTER_CARD -> LetterCardEditor(
                    initialText = state.outgoingDraftText,
                    initialMedia = state.outgoingDraftMedia,
                    mediaHelper = mediaHelper,
                    rewriteUrl = controller::rewriteMediaUrl,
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
                    onSave = { submission ->
                        scope.launch {
                            if (controller.saveOutgoingDraft(submission, isOffline = isOffline)) {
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
                            mediaHelper = mediaHelper,
                            rewriteUrl = controller::rewriteMediaUrl,
                            isSubmitting = state.isReplying,
                            bannerMessage = state.bannerMessage,
                            onBack = { subView = FootprintsSubView.MAIN },
                            onSubmit = { submission ->
                                scope.launch {
                                    if (controller.submitReply(detail.row.id, submission, isOffline = isOffline)) {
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
    playingVoiceUrl: String?,
    rewriteUrl: (String?) -> String?,
    onBack: () -> Unit,
    onOpenManage: () -> Unit,
    onOpenLetterCard: () -> Unit,
    onSelectBox: (VisitCardBox) -> Unit,
    onOpenCard: (UUID) -> Unit,
    onCloseDetail: () -> Unit,
    onOpenReply: () -> Unit,
    onOpenPostcard: (UUID) -> Unit,
    onMarkPostcardRead: (UUID) -> Unit,
    onClosePostcard: () -> Unit,
    onPlayVoice: (String) -> Unit,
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

        // Selected postcard detail panel if open
        state.selectedPostcard?.let { postcard ->
            PostcardDetailPanel(
                postcard = postcard,
                onClose = onClosePostcard,
                onMarkRead = { onMarkPostcardRead(postcard.id) },
            )
        }

        // Selected detail card inline panel if open
        state.selectedDetail?.let { detail ->
            VisitCardDetailPanel(
                detail = detail,
                box = state.selectedBox,
                playingVoiceUrl = playingVoiceUrl,
                rewriteUrl = rewriteUrl,
                onClose = onCloseDetail,
                onReply = onOpenReply,
                onPlayVoice = onPlayVoice,
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
        ) {
            // Postcards list section
            if (state.postcards.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = FootprintsPresentationRules.POSTCARDS_SECTION_TITLE,
                        color = KelinColor.textSecondary,
                        fontSize = KelinTypography.label.size,
                        fontWeight = FontWeight.Medium,
                    )
                    val unreadCount = state.postcards.count { it.isUnread }
                    if (unreadCount > 0) {
                        Text(
                            text = "${unreadCount} 张未读",
                            color = KelinColor.accent,
                            fontSize = KelinTypography.label.size,
                        )
                    }
                }
                for (postcard in state.postcards) {
                    PostcardRowItem(
                        postcard = postcard,
                        onClick = { onOpenPostcard(postcard.id) },
                    )
                }
            }

            if (state.isLoading && state.visibleCards.isEmpty()) {
                Text(
                    text = "正在同步足迹…",
                    color = KelinColor.textSecondary,
                    fontSize = KelinTypography.secondary.size,
                )
            } else if (state.visibleCards.isEmpty() && state.postcards.isEmpty()) {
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
                        playingVoiceUrl = playingVoiceUrl,
                        rewriteUrl = rewriteUrl,
                        onClick = { onOpenCard(card.id) },
                        onPlayVoice = onPlayVoice,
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
private fun PostcardRowItem(
    postcard: Postcard,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(KelinRadius.standard)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(KelinColor.surfacePrimary)
            .border(
                1.dp,
                if (postcard.isUnread) KelinColor.accent.copy(alpha = 0.45f) else KelinColor.borderSubtle,
                shape,
            )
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
                if (postcard.isUnread) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(KelinColor.accent),
                    )
                }
                Text(
                    text = postcard.senderTitle.ifBlank { "远方明信片" },
                    color = KelinColor.textPrimary,
                    fontSize = KelinTypography.body.size,
                    fontWeight = FontWeight.SemiBold,
                )
                val badge = postcard.sender?.let { FootprintsPresentationRules.stageBadge(it.stage) }
                    ?: if (postcard.npc != null) "浅浅偶遇" else null
                if (badge != null) {
                    Text(
                        text = badge,
                        color = KelinColor.textSecondary,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(KelinColor.surfaceSecondary)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            Text(
                text = if (postcard.isUnread) "未读 · ${postcard.createdAt.take(10)}" else "已读",
                color = if (postcard.isUnread) KelinColor.accent else KelinColor.textTertiary,
                fontSize = KelinTypography.label.size,
            )
        }
        Text(
            text = postcard.text,
            color = if (postcard.isUnread) KelinColor.textPrimary else KelinColor.textSecondary,
            fontSize = KelinTypography.secondary.size,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PostcardDetailPanel(
    postcard: Postcard,
    onClose: () -> Unit,
    onMarkRead: () -> Unit,
) {
    val shape = RoundedCornerShape(KelinRadius.standard)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(KelinColor.surfaceSecondary)
            .border(1.dp, KelinColor.accent.copy(alpha = 0.4f), shape)
            .padding(KelinSpacing.standard),
        verticalArrangement = Arrangement.spacedBy(KelinSpacing.small),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${postcard.senderTitle.ifBlank { "明信片" }} · 明信片",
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
            text = postcard.text,
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.body.size,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "天气：${postcard.visit.publicContext.weather} · ${postcard.createdAt.take(10)}",
                color = KelinColor.textTertiary,
                fontSize = KelinTypography.label.size,
            )
            if (postcard.isUnread) {
                FootprintsPillButton(label = "标为已读", onClick = onMarkRead)
            } else {
                Text(
                    text = "已读",
                    color = KelinColor.textSecondary,
                    fontSize = KelinTypography.label.size,
                )
            }
        }
    }
}

@Composable
private fun VisitCardRowItem(
    card: VisitCardRow,
    playingVoiceUrl: String?,
    rewriteUrl: (String?) -> String?,
    onClick: () -> Unit,
    onPlayVoice: (String) -> Unit,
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
        verticalArrangement = Arrangement.spacedBy(8.dp),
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
                Text(
                    text = FootprintsPresentationRules.stageBadge(card.peer.stage),
                    color = KelinColor.textSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(KelinColor.surfaceSecondary)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            Text(
                text = if (card.official) "浅浅偶遇" else card.occurredAt.take(10),
                color = KelinColor.textTertiary,
                fontSize = KelinTypography.label.size,
            )
        }
        val preview = VisitCardRules.letterText(card).ifBlank { "它来看你了。" }
        Text(
            text = preview,
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.secondary.size,
        )
        if (card.voiceUrl != null || card.voiceSeconds != null || card.voiceKey != null) {
            val resolvedUrl = rewriteUrl(card.voiceUrl)
            VisitVoiceMemoRow(
                durationSeconds = card.voiceSeconds ?: 0,
                title = card.voiceTitle.orEmpty(),
                isPlaying = resolvedUrl != null && playingVoiceUrl == resolvedUrl,
                canPlay = !card.voiceUrl.isNullOrBlank(),
                onPlayClick = { card.voiceUrl?.let(onPlayVoice) },
            )
        }
        if (card.imageUrl != null || card.imageKey != null) {
            VisitTokenRow(
                imageUrl = rewriteUrl(card.imageUrl),
                title = card.imageTitle?.takeIf { it.isNotBlank() } ?: "信物",
                subtitle = card.imageCaption?.takeIf { it.isNotBlank() } ?: "远方配图",
            )
        }
    }
}

@Composable
private fun VisitVoiceMemoRow(
    durationSeconds: Int,
    title: String,
    isPlaying: Boolean,
    canPlay: Boolean,
    onPlayClick: () -> Unit,
) {
    val shape = RoundedCornerShape(KelinRadius.small)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(KelinColor.surfaceSecondary)
            .clickable(enabled = canPlay, role = Role.Button, onClick = onPlayClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(if (canPlay) KelinColor.accent else KelinColor.surfacePrimary),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (isPlaying) "■" else "▶",
                color = KelinColor.backgroundBase,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        VoiceWaveBars(heights = listOf(8, 16, 12, 20, 8, 14, 8), active = isPlaying || canPlay)
        Text(
            text = "${VisitCardRules.formatVoiceClock(durationSeconds)} $title".trim(),
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.label.size,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "致语",
            color = KelinColor.accentCold,
            fontSize = KelinTypography.label.size,
        )
    }
}

@Composable
private fun VisitTokenRow(
    imageUrl: String?,
    title: String,
    subtitle: String,
) {
    val shape = RoundedCornerShape(KelinRadius.small)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(KelinColor.surfaceSecondary.copy(alpha = 0.45f))
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        KelinRemoteImage(
            url = imageUrl,
            contentDescription = title,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(8.dp)),
            placeholder = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    KelinColor.accentCold.copy(alpha = 0.55f),
                                    KelinColor.accent.copy(alpha = 0.35f),
                                    KelinColor.surfaceSecondary,
                                ),
                            ),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "◆",
                        color = KelinColor.textPrimary.copy(alpha = 0.9f),
                        fontSize = 16.sp,
                    )
                }
            },
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                color = KelinColor.accentWarm,
                fontSize = KelinTypography.label.size,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.secondary.size,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun VoiceWaveBars(
    heights: List<Int>,
    active: Boolean,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        for (h in heights) {
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height(h.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(KelinColor.accent.copy(alpha = if (active) 0.85f else 0.35f)),
            )
        }
    }
}

@Composable
private fun VisitCardDetailPanel(
    detail: VisitCardDetail,
    box: VisitCardBox,
    playingVoiceUrl: String?,
    rewriteUrl: (String?) -> String?,
    onClose: () -> Unit,
    onReply: () -> Unit,
    onPlayVoice: (String) -> Unit,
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
        if (detail.row.voiceUrl != null || detail.row.voiceSeconds != null) {
            val resolved = rewriteUrl(detail.row.voiceUrl)
            VisitVoiceMemoRow(
                durationSeconds = detail.row.voiceSeconds ?: 0,
                title = detail.row.voiceTitle.orEmpty(),
                isPlaying = resolved != null && playingVoiceUrl == resolved,
                canPlay = !detail.row.voiceUrl.isNullOrBlank(),
                onPlayClick = { detail.row.voiceUrl?.let(onPlayVoice) },
            )
        }
        if (detail.row.imageUrl != null || detail.row.imageKey != null) {
            VisitTokenRow(
                imageUrl = rewriteUrl(detail.row.imageUrl),
                title = detail.row.imageTitle?.takeIf { it.isNotBlank() } ?: "信物",
                subtitle = detail.row.imageCaption?.takeIf { it.isNotBlank() } ?: "远方配图",
            )
        }
        detail.reply?.let { reply ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(KelinRadius.small))
                    .background(KelinColor.surfacePrimary.copy(alpha = 0.65f))
                    .padding(KelinSpacing.compact),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "对方灵体带回的温声",
                    color = KelinColor.accent,
                    fontSize = KelinTypography.label.size,
                    fontWeight = FontWeight.Medium,
                )
                reply.body?.takeIf { it.isNotBlank() }?.let { replyBody ->
                    Text(
                        text = replyBody,
                        color = KelinColor.textPrimary,
                        fontSize = KelinTypography.secondary.size,
                    )
                }
                if (reply.voiceUrl != null || reply.voiceSeconds != null) {
                    val resolved = rewriteUrl(reply.voiceUrl)
                    VisitVoiceMemoRow(
                        durationSeconds = reply.voiceSeconds ?: 0,
                        title = reply.voiceTitle.orEmpty(),
                        isPlaying = resolved != null && playingVoiceUrl == resolved,
                        canPlay = !reply.voiceUrl.isNullOrBlank(),
                        onPlayClick = { reply.voiceUrl?.let(onPlayVoice) },
                    )
                }
                if (reply.imageUrl != null || reply.imageKey != null) {
                    VisitTokenRow(
                        imageUrl = rewriteUrl(reply.imageUrl),
                        title = reply.imageTitle?.takeIf { it.isNotBlank() } ?: "回赠信物",
                        subtitle = reply.imageCaption?.takeIf { it.isNotBlank() } ?: "远方配图",
                    )
                }
            }
        }
        if (canReply) {
            FootprintsPillButton(label = "回一张卡", onClick = onReply)
        }
    }
}

@Composable
private fun LetterCardEditor(
    initialText: String,
    initialMedia: OutgoingDraftMediaState,
    mediaHelper: FootprintsVoiceMediaHelper,
    rewriteUrl: (String?) -> String?,
    isSaving: Boolean,
    bannerMessage: String?,
    onBack: () -> Unit,
    onClear: () -> Unit,
    onSave: (LetterDraftSubmission) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var text by remember(initialText) { mutableStateOf(initialText) }
    var voiceTitle by remember(initialMedia.voiceTitle) { mutableStateOf(initialMedia.voiceTitle) }
    var imageTitle by remember(initialMedia.imageTitle) { mutableStateOf(initialMedia.imageTitle) }
    var imageCaption by remember(initialMedia.imageCaption) { mutableStateOf(initialMedia.imageCaption) }

    var existingVoiceKey by remember(initialMedia.voiceKey) { mutableStateOf(initialMedia.voiceKey) }
    var recordedVoiceBytes by remember { mutableStateOf<ByteArray?>(null) }
    var voiceDuration by remember(initialMedia.voiceSeconds) {
        mutableDoubleStateOf(initialMedia.voiceSeconds.toDouble())
    }
    var isRecording by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var voiceMessage by remember { mutableStateOf<String?>(null) }

    var existingImageKey by remember(initialMedia.imageKey) { mutableStateOf(initialMedia.imageKey) }
    var existingImageUrl by remember(initialMedia.imageUrl) { mutableStateOf(initialMedia.imageUrl) }
    var pickedPhotoJpeg by remember { mutableStateOf<ByteArray?>(null) }
    val pickedPhotoBitmap = remember(pickedPhotoJpeg) {
        pickedPhotoJpeg?.let(FootprintsImagePrep::decodeImageBitmap)
    }

    val startRecorderNow: () -> Unit = {
        mediaHelper.stopPlayback()
        isPlaying = false
        recordedVoiceBytes = null
        existingVoiceKey = null
        voiceDuration = 0.0
        voiceMessage = null
        val started = mediaHelper.startRecording("letter-voice")
        if (started) {
            isRecording = true
        } else {
            voiceMessage = "这次没有录上"
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            startRecorderNow()
        } else {
            voiceMessage = "需要麦克风才能留下私语"
        }
    }

    val requestOrStartRecord: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            startRecorderNow()
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val jpeg = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                }.getOrNull()?.let(FootprintsImagePrep::toJpegBytes)
            }
            if (jpeg != null) {
                pickedPhotoJpeg = jpeg
                existingImageKey = null
            } else {
                voiceMessage = "这张图不能带去"
            }
        }
    }

    LaunchedEffect(isRecording) {
        while (isRecording) {
            val elapsed = mediaHelper.currentRecordingSeconds()
            voiceDuration = elapsed
            if (elapsed >= VisitCardRules.MAX_VOICE_SECONDS) {
                val clip = mediaHelper.stopRecording(capped = true)
                isRecording = false
                if (clip != null) {
                    recordedVoiceBytes = clip.bytes
                    voiceDuration = clip.durationSeconds
                    voiceMessage = "已满 30 秒，松手时已截停"
                } else {
                    voiceMessage = "再留久一点"
                }
                break
            }
            delay(120)
        }
    }

    val canSubmit = (text.trim().isNotEmpty() ||
        recordedVoiceBytes != null ||
        !existingVoiceKey.isNullOrBlank() ||
        pickedPhotoJpeg != null ||
        !existingImageKey.isNullOrBlank()) &&
        text.trim().length <= FootprintsPresentationRules.NOTE_LIMIT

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
            FootprintsPillButton(
                label = "返回",
                onClick = {
                    mediaHelper.stopAll()
                    onBack()
                },
            )
            Text("留言卡", color = KelinColor.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            FootprintsPillButton(
                label = "清空",
                onClick = {
                    mediaHelper.stopAll()
                    isRecording = false
                    isPlaying = false
                    text = ""
                    voiceTitle = ""
                    imageTitle = ""
                    imageCaption = ""
                    recordedVoiceBytes = null
                    existingVoiceKey = null
                    voiceDuration = 0.0
                    pickedPhotoJpeg = null
                    existingImageKey = null
                    onClear()
                },
            )
        }

        bannerMessage?.let { FootprintsBanner(text = it) }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(KelinSpacing.standard),
        ) {
            // Banner pill
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(KelinColor.surfaceSecondary.copy(alpha = 0.55f))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(KelinColor.accentWarm),
                    )
                    Text(
                        text = "它出门时会把这张卡留下。",
                        color = KelinColor.textSecondary,
                        fontSize = KelinTypography.secondary.size,
                    )
                }
            }

            // Note card
            val cardShape = RoundedCornerShape(KelinRadius.standard)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(KelinColor.surfacePrimary)
                    .border(1.dp, KelinColor.borderSubtle, cardShape)
                    .padding(KelinSpacing.standard),
                verticalArrangement = Arrangement.spacedBy(KelinSpacing.small),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "心绪纸条",
                        color = KelinColor.textPrimary,
                        fontSize = KelinTypography.cardTitle.size,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "待装入",
                        color = KelinColor.accentWarm,
                        fontSize = KelinTypography.label.size,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(KelinColor.surfaceSecondary)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { next ->
                        text = if (next.length > FootprintsPresentationRules.NOTE_LIMIT) {
                            next.take(FootprintsPresentationRules.NOTE_LIMIT)
                        } else {
                            next
                        }
                    },
                    placeholder = { Text("写一句想让它带去的话", color = KelinColor.textTertiary) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = KelinColor.textPrimary,
                        unfocusedTextColor = KelinColor.textPrimary,
                        focusedBorderColor = KelinColor.accent,
                        unfocusedBorderColor = KelinColor.borderSubtle,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 110.dp),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("随身便签", color = KelinColor.textTertiary, fontSize = KelinTypography.label.size)
                    Text(
                        text = "${text.length}/${FootprintsPresentationRules.NOTE_LIMIT}",
                        color = KelinColor.textSecondary,
                        fontSize = KelinTypography.label.size,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }

            // Voice card (随行私语)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(KelinColor.surfacePrimary)
                    .border(1.dp, KelinColor.borderSubtle, cardShape)
                    .padding(KelinSpacing.standard),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val hasLocalVoice = recordedVoiceBytes != null
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(KelinColor.surfaceSecondary)
                            .clickable(role = Role.Button) {
                                when {
                                    isRecording -> {
                                        val clip = mediaHelper.stopRecording(capped = false)
                                        isRecording = false
                                        if (clip != null) {
                                            recordedVoiceBytes = clip.bytes
                                            voiceDuration = clip.durationSeconds
                                            voiceMessage = null
                                        } else {
                                            voiceDuration = 0.0
                                            voiceMessage = "再留久一点"
                                        }
                                    }
                                    isPlaying -> {
                                        mediaHelper.stopPlayback()
                                        isPlaying = false
                                    }
                                    hasLocalVoice -> {
                                        val bytes = recordedVoiceBytes ?: return@clickable
                                        isPlaying = true
                                        mediaHelper.playLocalBytes(
                                            bytes = bytes,
                                            onCompleted = { isPlaying = false },
                                            onError = {
                                                isPlaying = false
                                                voiceMessage = "这段私语打不开"
                                            },
                                        )
                                    }
                                    else -> requestOrStartRecord()
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = when {
                                isRecording -> "■"
                                isPlaying -> "❚❚"
                                hasLocalVoice -> "▶"
                                else -> "●"
                            },
                            color = KelinColor.accent,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "随行私语",
                            color = KelinColor.textPrimary,
                            fontSize = KelinTypography.cardTitle.size,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Row(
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
                                text = VisitCardRules.formatVoiceClock(voiceDuration.toInt()),
                                color = KelinColor.textSecondary,
                                fontSize = KelinTypography.label.size,
                                fontFamily = FontFamily.Monospace,
                            )
                            if (!existingVoiceKey.isNullOrBlank() && recordedVoiceBytes == null) {
                                Text(
                                    text = "· 已附着",
                                    color = KelinColor.accentCold,
                                    fontSize = KelinTypography.label.size,
                                )
                            }
                        }
                    }

                    VoiceWaveBars(
                        heights = listOf(8, 14, 20, 26, 16, 22, 12, 18),
                        active = isRecording || isPlaying || hasLocalVoice || !existingVoiceKey.isNullOrBlank(),
                    )

                    Text(
                        text = if (hasLocalVoice || !existingVoiceKey.isNullOrBlank()) "重录" else "录一段",
                        color = KelinColor.textSecondary,
                        fontSize = KelinTypography.secondary.size,
                        modifier = Modifier
                            .clickable(role = Role.Button) { requestOrStartRecord() }
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                    )
                }

                Text(
                    text = voiceMessage ?: "超过 30 秒在松手时截停并提示已满",
                    color = KelinColor.textSecondary,
                    fontSize = KelinTypography.label.size,
                )

                OutlinedTextField(
                    value = voiceTitle,
                    onValueChange = { voiceTitle = it.take(VisitCardRules.TITLE_MAX) },
                    placeholder = { Text("短标题，可空", color = KelinColor.textTertiary) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = KelinColor.textPrimary,
                        unfocusedTextColor = KelinColor.textPrimary,
                        focusedBorderColor = KelinColor.accent,
                        unfocusedBorderColor = KelinColor.borderSubtle,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Photo card (窗边剪影)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(KelinColor.surfacePrimary)
                    .border(1.dp, KelinColor.borderSubtle, cardShape)
                    .padding(KelinSpacing.standard),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color(0xFF2A3350),
                                        KelinColor.accent.copy(alpha = 0.45f),
                                        KelinColor.accentWarm.copy(alpha = 0.35f),
                                    ),
                                ),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (pickedPhotoBitmap != null) {
                            Image(
                                bitmap = pickedPhotoBitmap,
                                contentDescription = "已选剪影",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            KelinRemoteImage(
                                url = rewriteUrl(existingImageUrl),
                                contentDescription = "已附剪影",
                                modifier = Modifier.fillMaxSize(),
                                placeholder = {
                                    Text("◆", color = KelinColor.textPrimary.copy(alpha = 0.85f), fontSize = 18.sp)
                                },
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "窗边剪影",
                            color = KelinColor.textPrimary,
                            fontSize = KelinTypography.cardTitle.size,
                            fontWeight = FontWeight.SemiBold,
                        )
                        val bytes = pickedPhotoJpeg
                        when {
                            bytes != null -> {
                                Text(
                                    text = "剪影.jpg · ${FootprintsImagePrep.formatByteLabel(bytes.size)}",
                                    color = KelinColor.textSecondary,
                                    fontSize = KelinTypography.secondary.size,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "已附着在卡背",
                                    color = KelinColor.accentCold,
                                    fontSize = KelinTypography.label.size,
                                )
                            }
                            !existingImageKey.isNullOrBlank() -> {
                                Text(
                                    text = "已附着在卡背",
                                    color = KelinColor.accentCold,
                                    fontSize = KelinTypography.label.size,
                                )
                            }
                            else -> {
                                Text(
                                    text = "还没有剪影",
                                    color = KelinColor.textSecondary,
                                    fontSize = KelinTypography.secondary.size,
                                )
                            }
                        }
                    }

                    if (pickedPhotoJpeg == null && existingImageKey.isNullOrBlank()) {
                        FootprintsPillButton(
                            label = "添加",
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                        )
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FootprintsPillButton(
                                label = "更换",
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                            )
                            Text(
                                text = "去掉",
                                color = KelinColor.danger,
                                fontSize = KelinTypography.secondary.size,
                                modifier = Modifier
                                    .clickable(role = Role.Button) {
                                        pickedPhotoJpeg = null
                                        existingImageKey = null
                                        existingImageUrl = null
                                    }
                                    .padding(horizontal = 6.dp, vertical = 10.dp),
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = imageTitle,
                    onValueChange = { imageTitle = it.take(VisitCardRules.TITLE_MAX) },
                    placeholder = { Text("信物名，可空", color = KelinColor.textTertiary) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = KelinColor.textPrimary,
                        unfocusedTextColor = KelinColor.textPrimary,
                        focusedBorderColor = KelinColor.accent,
                        unfocusedBorderColor = KelinColor.borderSubtle,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = imageCaption,
                    onValueChange = { imageCaption = it.take(VisitCardRules.IMAGE_CAPTION_MAX) },
                    placeholder = { Text("一句说明，可空", color = KelinColor.textTertiary) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = KelinColor.textPrimary,
                        unfocusedTextColor = KelinColor.textPrimary,
                        focusedBorderColor = KelinColor.accent,
                        unfocusedBorderColor = KelinColor.borderSubtle,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Rule card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(KelinColor.surfaceSecondary.copy(alpha = 0.45f))
                    .padding(KelinSpacing.standard),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "它会根据心情与天气自主探访。这张卡片将悄悄封在它的口袋里，在敲开好友门扉时递交。",
                    color = KelinColor.textPrimary.copy(alpha = 0.9f),
                    fontSize = KelinTypography.secondary.size,
                )
                Text(
                    text = "准备页不做好友选择。去谁家仍由出门规则决定。",
                    color = KelinColor.textSecondary,
                    fontSize = KelinTypography.label.size,
                )
            }

            // Submit block
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .clip(RoundedCornerShape(KelinRadius.small))
                        .background(if (canSubmit && !isSaving) KelinColor.accent else KelinColor.surfaceSecondary)
                        .clickable(enabled = canSubmit && !isSaving, role = Role.Button) {
                            mediaHelper.stopAll()
                            isRecording = false
                            isPlaying = false
                            onSave(
                                LetterDraftSubmission(
                                    body = text,
                                    voiceData = recordedVoiceBytes,
                                    voiceDurationSeconds = voiceDuration,
                                    voiceTitle = voiceTitle,
                                    existingVoiceKey = existingVoiceKey,
                                    imageJpeg = pickedPhotoJpeg,
                                    imageTitle = imageTitle,
                                    imageCaption = imageCaption,
                                    existingImageKey = existingImageKey,
                                ),
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (isSaving) "封入随身口袋中..." else "给它带上",
                        color = KelinColor.textPrimary,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Text(
                    text = "不准备的话，它会留下默认的一句。",
                    color = KelinColor.textTertiary,
                    fontSize = KelinTypography.label.size,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(modifier = Modifier.height(KelinSpacing.standard))
        }
    }
}

@Composable
private fun ReplyCardEditor(
    detail: VisitCardDetail,
    mediaHelper: FootprintsVoiceMediaHelper,
    rewriteUrl: (String?) -> String?,
    isSubmitting: Boolean,
    bannerMessage: String?,
    onBack: () -> Unit,
    onSubmit: (ReplyCardSubmission) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var replyTitle by remember(detail.row.id) { mutableStateOf(detail.row.replyTitle.orEmpty()) }
    var text by remember(detail.row.id) { mutableStateOf(detail.reply?.body.orEmpty()) }
    var existingVoiceKey by remember(detail.row.id) { mutableStateOf(detail.reply?.voiceKey) }
    var recordedVoiceBytes by remember(detail.row.id) { mutableStateOf<ByteArray?>(null) }
    var voiceDuration by remember(detail.row.id) {
        mutableDoubleStateOf((detail.reply?.voiceSeconds ?: 0).toDouble())
    }
    var isRecording by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var voiceMessage by remember { mutableStateOf<String?>(null) }

    var existingImageKey by remember(detail.row.id) { mutableStateOf(detail.reply?.imageKey) }
    var existingImageUrl by remember(detail.row.id) { mutableStateOf(detail.reply?.imageUrl) }
    var pickedPhotoJpeg by remember(detail.row.id) { mutableStateOf<ByteArray?>(null) }
    val pickedPhotoBitmap = remember(pickedPhotoJpeg) {
        pickedPhotoJpeg?.let(FootprintsImagePrep::decodeImageBitmap)
    }

    val startRecorderNow: () -> Unit = {
        mediaHelper.stopPlayback()
        isPlaying = false
        recordedVoiceBytes = null
        existingVoiceKey = null
        voiceDuration = 0.0
        voiceMessage = null
        if (mediaHelper.startRecording("reply-voice")) {
            isRecording = true
        } else {
            voiceMessage = "这次没有录上"
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            startRecorderNow()
        } else {
            voiceMessage = "需要麦克风才能留下耳语"
        }
    }

    val requestOrStartRecord: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            startRecorderNow()
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val jpeg = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                }.getOrNull()?.let(FootprintsImagePrep::toJpegBytes)
            }
            if (jpeg != null) {
                pickedPhotoJpeg = jpeg
                existingImageKey = null
            } else {
                voiceMessage = "这张图不能带去"
            }
        }
    }

    LaunchedEffect(isRecording) {
        while (isRecording) {
            val elapsed = mediaHelper.currentRecordingSeconds()
            voiceDuration = elapsed
            if (elapsed >= VisitCardRules.MAX_VOICE_SECONDS) {
                val clip = mediaHelper.stopRecording(capped = true)
                isRecording = false
                if (clip != null) {
                    recordedVoiceBytes = clip.bytes
                    voiceDuration = clip.durationSeconds
                    voiceMessage = "已满 30 秒，松手时已截停"
                } else {
                    voiceMessage = "再留久一点"
                }
                break
            }
            delay(120)
        }
    }

    val canSubmit = (text.trim().isNotEmpty() ||
        recordedVoiceBytes != null ||
        !existingVoiceKey.isNullOrBlank() ||
        pickedPhotoJpeg != null ||
        !existingImageKey.isNullOrBlank()) &&
        text.trim().length <= FootprintsPresentationRules.NOTE_LIMIT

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
            FootprintsPillButton(
                label = "留言",
                onClick = {
                    mediaHelper.stopAll()
                    onBack()
                },
            )
            Text("回赠卡", color = KelinColor.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            FootprintsPillButton(
                label = "清空",
                onClick = {
                    mediaHelper.stopAll()
                    isRecording = false
                    isPlaying = false
                    text = ""
                    replyTitle = ""
                    recordedVoiceBytes = null
                    existingVoiceKey = null
                    voiceDuration = 0.0
                    pickedPhotoJpeg = null
                    existingImageKey = null
                },
            )
        }

        bannerMessage?.let { FootprintsBanner(text = it) }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
        ) {
            val cardShape = RoundedCornerShape(KelinRadius.standard)
            // Recipient card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(KelinColor.surfacePrimary)
                    .border(1.dp, KelinColor.borderSubtle, cardShape)
                    .padding(KelinSpacing.standard),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("回赠给", color = KelinColor.textSecondary, fontSize = KelinTypography.secondary.size)
                    Text(
                        text = "「${detail.row.peer.title}」",
                        color = KelinColor.textPrimary,
                        fontSize = KelinTypography.cardTitle.size,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = FootprintsPresentationRules.stageBadge(detail.row.peer.stage),
                        color = KelinColor.accentCold,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(KelinColor.surfaceSecondary)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
                Text(
                    text = "它下次出门游弋时，会把这张回赠的卡捎回去。",
                    color = KelinColor.textSecondary,
                    fontSize = KelinTypography.secondary.size,
                )
            }

            // Note row
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(KelinColor.surfacePrimary)
                    .border(1.dp, KelinColor.borderSubtle, cardShape)
                    .padding(KelinSpacing.standard),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = replyTitle,
                    onValueChange = { replyTitle = it.take(VisitCardRules.TITLE_MAX) },
                    placeholder = { Text("回复短名，可空", color = KelinColor.textTertiary) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = KelinColor.textPrimary,
                        unfocusedTextColor = KelinColor.textPrimary,
                        focusedBorderColor = KelinColor.accent,
                        unfocusedBorderColor = KelinColor.borderSubtle,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("写句轻语", color = KelinColor.textSecondary, fontSize = KelinTypography.secondary.size)
                    Text(
                        text = "${text.length}/${FootprintsPresentationRules.NOTE_LIMIT}",
                        color = KelinColor.textTertiary,
                        fontSize = KelinTypography.label.size,
                    )
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(FootprintsPresentationRules.NOTE_LIMIT) },
                    placeholder = { Text("写一句回给它的话...", color = KelinColor.textTertiary) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = KelinColor.textPrimary,
                        unfocusedTextColor = KelinColor.textPrimary,
                        focusedBorderColor = KelinColor.accent,
                        unfocusedBorderColor = KelinColor.borderSubtle,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 100.dp),
                )
            }

            // Voice row (心意微声)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(KelinColor.surfacePrimary)
                    .border(1.dp, KelinColor.borderSubtle, cardShape)
                    .padding(KelinSpacing.standard),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val hasLocalVoice = recordedVoiceBytes != null
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("心意微声", color = KelinColor.textSecondary, fontSize = KelinTypography.secondary.size)
                    if (hasLocalVoice || !existingVoiceKey.isNullOrBlank()) {
                        Text("已附耳语", color = KelinColor.success, fontSize = KelinTypography.label.size)
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(KelinRadius.small))
                        .background(KelinColor.surfaceSecondary)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(KelinColor.accent)
                            .clickable(role = Role.Button) {
                                when {
                                    isRecording -> {
                                        val clip = mediaHelper.stopRecording(capped = false)
                                        isRecording = false
                                        if (clip != null) {
                                            recordedVoiceBytes = clip.bytes
                                            voiceDuration = clip.durationSeconds
                                            voiceMessage = null
                                        } else {
                                            voiceDuration = 0.0
                                            voiceMessage = "再留久一点"
                                        }
                                    }
                                    isPlaying -> {
                                        mediaHelper.stopPlayback()
                                        isPlaying = false
                                    }
                                    hasLocalVoice -> {
                                        val bytes = recordedVoiceBytes ?: return@clickable
                                        isPlaying = true
                                        mediaHelper.playLocalBytes(
                                            bytes = bytes,
                                            onCompleted = { isPlaying = false },
                                            onError = {
                                                isPlaying = false
                                                voiceMessage = "这段耳语打不开"
                                            },
                                        )
                                    }
                                    else -> requestOrStartRecord()
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = when {
                                isRecording -> "■"
                                isPlaying -> "❚❚"
                                hasLocalVoice -> "▶"
                                else -> "●"
                            },
                            color = KelinColor.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    VoiceWaveBars(
                        heights = listOf(12, 20, 8, 22, 16, 12, 18, 10),
                        active = isRecording || isPlaying || hasLocalVoice || !existingVoiceKey.isNullOrBlank(),
                    )
                    Text(
                        text = VisitCardRules.formatVoiceClock(voiceDuration.toInt()),
                        color = KelinColor.textPrimary,
                        fontSize = KelinTypography.label.size,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = if (hasLocalVoice || !existingVoiceKey.isNullOrBlank()) "重录" else "录一段",
                        color = KelinColor.textSecondary,
                        fontSize = KelinTypography.secondary.size,
                        modifier = Modifier
                            .clickable(role = Role.Button) { requestOrStartRecord() }
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                    )
                }
                Text(
                    text = voiceMessage ?: "超过 30 秒在松手时截停并提示已满",
                    color = KelinColor.textTertiary,
                    fontSize = KelinTypography.label.size,
                )
            }

            // Token row (回赠信物)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(KelinColor.surfacePrimary)
                    .border(1.dp, KelinColor.borderSubtle, cardShape)
                    .padding(KelinSpacing.standard),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val hasPhoto = pickedPhotoJpeg != null || !existingImageKey.isNullOrBlank()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("回赠信物", color = KelinColor.textSecondary, fontSize = KelinTypography.secondary.size)
                    Text(
                        text = if (hasPhoto) "1 / 1 件" else "0 / 1 件",
                        color = KelinColor.textTertiary,
                        fontSize = KelinTypography.label.size,
                    )
                }
                if (!hasPhoto) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(KelinRadius.small))
                            .background(KelinColor.surfaceSecondary.copy(alpha = 0.5f))
                            .clickable(role = Role.Button) {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "添上一片信物或照片",
                            color = KelinColor.accent,
                            fontSize = KelinTypography.secondary.size,
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(KelinRadius.small))
                            .background(KelinColor.surfaceSecondary)
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(KelinColor.surfacePrimary),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (pickedPhotoBitmap != null) {
                                Image(
                                    bitmap = pickedPhotoBitmap,
                                    contentDescription = "回赠信物",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                KelinRemoteImage(
                                    url = rewriteUrl(existingImageUrl),
                                    contentDescription = "回赠信物",
                                    modifier = Modifier.fillMaxSize(),
                                    placeholder = {
                                        Text("◆", color = KelinColor.accentWarm, fontSize = 16.sp)
                                    },
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("回赠信物", color = KelinColor.textPrimary, fontSize = KelinTypography.secondary.size)
                            Text(
                                text = pickedPhotoJpeg?.let { "信物.jpg · ${FootprintsImagePrep.formatByteLabel(it.size)}" }
                                    ?: "已附信物",
                                color = KelinColor.textSecondary,
                                fontSize = KelinTypography.label.size,
                            )
                        }
                        FootprintsPillButton(
                            label = "更换",
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                        )
                        Text(
                            text = "去掉",
                            color = KelinColor.danger,
                            fontSize = KelinTypography.secondary.size,
                            modifier = Modifier
                                .clickable(role = Role.Button) {
                                    pickedPhotoJpeg = null
                                    existingImageKey = null
                                    existingImageUrl = null
                                }
                                .padding(horizontal = 4.dp, vertical = 8.dp),
                        )
                    }
                }
            }

            // Rule note
            Text(
                text = "发出后可在对方精灵回家前再改一次。如果对方已经启程返程，卡片将直接封存送达。",
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.secondary.size,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(KelinRadius.small))
                    .background(KelinColor.surfaceSecondary.copy(alpha = 0.5f))
                    .padding(KelinSpacing.compact),
            )

            // Submit block
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .clip(RoundedCornerShape(KelinRadius.small))
                        .background(if (canSubmit && !isSubmitting) KelinColor.accent else KelinColor.surfaceSecondary)
                        .clickable(enabled = canSubmit && !isSubmitting, role = Role.Button) {
                            mediaHelper.stopAll()
                            isRecording = false
                            isPlaying = false
                            onSubmit(
                                ReplyCardSubmission(
                                    body = text,
                                    replyTitle = replyTitle,
                                    voiceData = recordedVoiceBytes,
                                    voiceDurationSeconds = voiceDuration,
                                    existingVoiceKey = existingVoiceKey,
                                    imageJpeg = pickedPhotoJpeg,
                                    existingImageKey = existingImageKey,
                                ),
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (isSubmitting) "正在封存信笺..." else "让它带回去",
                        color = KelinColor.textPrimary,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Text(
                    text = "也可在对方精灵回家前再改一次 · 无需负担回礼",
                    color = KelinColor.textTertiary,
                    fontSize = KelinTypography.secondary.size,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(modifier = Modifier.height(KelinSpacing.standard))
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
