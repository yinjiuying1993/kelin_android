package com.kelin.app.feature.ask

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kelin.app.core.error.AppError
import com.kelin.app.domain.model.AskQuestion
import com.kelin.app.domain.model.AskTurn
import com.kelin.app.domain.model.AskTurnRole
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinConstrainedContentWidth
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
internal fun AskDialogueScreen(
    title: String,
    questionId: UUID,
    initialQuestion: AskQuestion?,
    scope: AskTabScope,
    isOffline: Boolean,
    refreshTick: Int,
    onBack: () -> Unit,
    onOpenReview: (UUID) -> Unit,
    onOpenSpiritProfile: (UUID, String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val model = remember(scope, questionId) {
        AskQuestionDetailModel(
            questionId = questionId,
            session = scope.session,
            askService = scope.service,
            isOffline = isOffline,
            clientIds = scope.clientIds,
            accountUserId = scope.accountUserId,
            initialQuestion = initialQuestion,
        )
    }
    val coroutineScope = rememberCoroutineScope()
    var retryTick by remember(model) { mutableIntStateOf(0) }
    var isLoading by remember(model) { mutableStateOf(initialQuestion == null) }
    var isSending by remember(model) { mutableStateOf(false) }
    var pendingTurnText by remember(model) { mutableStateOf<String?>(null) }
    var draft by remember(model) { mutableStateOf("") }
    var revision by remember(model) { mutableIntStateOf(0) }
    revision

    LaunchedEffect(model, isOffline, refreshTick, retryTick) {
        model.isOffline = isOffline
        isLoading = model.question == null
        model.load()
        isLoading = false
        revision += 1
    }

    val question = model.question
    val followError = model.followError
    val turns = remember(question, pendingTurnText, isSending, revision) {
        val base = question?.turns.orEmpty()
        val pending = pendingTurnText?.takeIf { isSending }
        if (pending != null && base.lastOrNull()?.let { it.role == AskTurnRole.USER && it.text == pending } != true) {
            base + AskTurn(AskTurnRole.USER, pending)
        } else {
            base
        }
    }

    KelinConstrainedContentWidth(
        modifier = modifier
            .fillMaxSize()
            .background(KelinColor.backgroundBase)
            .imePadding(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            KelinColor.accent.copy(alpha = 0.08f),
                            KelinColor.surfacePrimary.copy(alpha = 0.35f),
                            Color.Transparent,
                        ),
                    ),
                )
                .testTag(AskTags.DIALOGUE_SCREEN),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header matching iOS AskAnswerView (centered spirit name + skill/rank subtitle)
                if (question != null) {
                    val onSpirit = question.spiritId?.let { id ->
                        { onOpenSpiritProfile(id, question.spiritName, question.official) }
                    }
                    AskDialogueHeader(
                        question = question,
                        onBack = onBack,
                        onOpenSpirit = onSpirit,
                    )
                } else {
                    AskPageHeader(title = title, onBack = onBack)
                }

                when {
                    isLoading && question == null -> {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
                            ) {
                                CircularProgressIndicator(color = KelinColor.accent)
                                Text(
                                    text = "正在加载问答详情…",
                                    color = KelinColor.textSecondary,
                                    fontSize = KelinTypography.secondary.size,
                                )
                            }
                        }
                    }
                    question == null -> {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = KelinSpacing.pageHorizontal),
                            verticalArrangement = Arrangement.spacedBy(KelinSpacing.standard, Alignment.CenterVertically),
                        ) {
                            if (followError != null) {
                                AskErrorBanner(
                                    error = followError,
                                    onRetry = if (followError != AppError.NotFound) {
                                        { retryTick += 1 }
                                    } else {
                                        null
                                    },
                                )
                            } else if (model.statusMessage != null) {
                                Text(
                                    text = requireNotNull(model.statusMessage),
                                    color = KelinColor.textSecondary,
                                    fontSize = KelinTypography.body.size,
                                )
                            }
                            AskSecondaryButton(text = "返回", onClick = onBack)
                        }
                    }
                    else -> {
                        val firstSpiritIndex = turns.indexOfFirst { it.role == AskTurnRole.SPIRIT }
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentPadding = PaddingValues(
                                horizontal = KelinSpacing.pageHorizontal,
                                vertical = 16.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            item(key = "scene_badge") {
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (question.rated) {
                                            "历史归档 · ${question.rating ?: "已评价"}"
                                        } else {
                                            "问艺契约 · 静谧作答"
                                        },
                                        color = KelinColor.textSecondary,
                                        fontSize = KelinTypography.label.size,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(KelinColor.surfaceSecondary.copy(alpha = 0.6f))
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }

                            if (followError != null) {
                                item(key = "error_banner") {
                                    AskErrorBanner(
                                        error = followError,
                                        onRetry = if (followError != AppError.AskClosed && followError !is AppError.InvalidInput) {
                                            { retryTick += 1 }
                                        } else {
                                            null
                                        },
                                    )
                                }
                            }

                            itemsIndexed(turns) { index, turn ->
                                if (turn.role == AskTurnRole.USER) {
                                    AskUserBubble(text = turn.text, isFirst = index == 0)
                                } else {
                                    AskSpiritBubble(
                                        question = question,
                                        text = turn.text,
                                        isFirstSpirit = index == firstSpiritIndex,
                                        onOpenSpirit = question.spiritId?.let { id ->
                                            { onOpenSpiritProfile(id, question.spiritName, question.official) }
                                        },
                                    )
                                }
                            }

                            if (isSending) {
                                item(key = "sending_indicator") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        CircularProgressIndicator(
                                            color = KelinColor.accent,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = "${question.spiritName}正在思索回复…",
                                            color = KelinColor.textSecondary,
                                            fontSize = KelinTypography.secondary.size,
                                        )
                                    }
                                }
                            }

                            if (!question.rated) {
                                item(key = "review_cta") {
                                    AskReviewPromptCard(onReview = { onOpenReview(question.id) })
                                }
                            }

                            item(key = "bottom_spacer") {
                                Spacer(modifier = Modifier.height(KelinSpacing.small))
                            }
                        }

                        if (question.rated || model.followClosed) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(KelinColor.backgroundBase.copy(alpha = 0.94f)),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(KelinColor.surfaceSecondary.copy(alpha = 0.4f)),
                                )
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = KelinSpacing.pageHorizontal, vertical = KelinSpacing.compact),
                                    verticalArrangement = Arrangement.spacedBy(KelinSpacing.small),
                                ) {
                                    Text(
                                        text = if (question.rated && question.rating != null) {
                                            "本次评价已归档为「${question.rating}」，不再支持继续追问。"
                                        } else {
                                            "这场问艺已结束，不能再追问。"
                                        },
                                        color = KelinColor.textSecondary,
                                        fontSize = KelinTypography.secondary.size,
                                    )
                                    AskSecondaryButton(
                                        text = if (question.rated) "查看评价" else "去评价",
                                        onClick = { onOpenReview(question.id) },
                                    )
                                }
                            }
                        } else {
                            val canSend = model.canSendFollowUp && !isSending && AskPresentation.canSubmitText(draft)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(KelinColor.backgroundBase.copy(alpha = 0.92f)),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(KelinColor.surfaceSecondary.copy(alpha = 0.4f)),
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = KelinSpacing.pageHorizontal, vertical = 10.dp),
                                    verticalAlignment = Alignment.Bottom,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 40.dp)
                                            .clip(RoundedCornerShape(20.dp))
                                            .background(KelinColor.surfaceSecondary)
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.CenterStart,
                                    ) {
                                        BasicTextField(
                                            value = draft,
                                            onValueChange = { draft = AskPresentation.clampInput(it) },
                                            enabled = !isSending && !isOffline,
                                            maxLines = 4,
                                            textStyle = TextStyle(
                                                color = KelinColor.textPrimary,
                                                fontSize = KelinTypography.body.size,
                                                lineHeight = KelinTypography.body.lineHeight,
                                            ),
                                            cursorBrush = SolidColor(KelinColor.accent),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag(AskTags.FOLLOW_INPUT),
                                            decorationBox = { inner ->
                                                Box {
                                                    if (draft.isEmpty()) {
                                                        Text(
                                                            text = if (isOffline) {
                                                                "离线状态暂不能追问"
                                                            } else {
                                                                "继续向${question.spiritName}追问..."
                                                            },
                                                            color = KelinColor.textSecondary.copy(alpha = 0.7f),
                                                            fontSize = KelinTypography.body.size,
                                                        )
                                                    }
                                                    inner()
                                                }
                                            },
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (canSend) KelinColor.accent else KelinColor.accent.copy(alpha = 0.4f),
                                            )
                                            .clickable(enabled = canSend, role = Role.Button) {
                                                val toSend = draft.trim()
                                                if (toSend.isEmpty() || isSending) return@clickable
                                                draft = ""
                                                pendingTurnText = toSend
                                                isSending = true
                                                coroutineScope.launch {
                                                    try {
                                                        model.isOffline = isOffline
                                                        model.sendFollowUp(toSend)
                                                        if (model.followError != null && !model.followClosed) {
                                                            draft = toSend
                                                        }
                                                    } finally {
                                                        pendingTurnText = null
                                                        isSending = false
                                                        revision += 1
                                                    }
                                                }
                                            }
                                            .testTag(AskTags.FOLLOW_SEND),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "↑",
                                            color = KelinColor.textPrimary,
                                            fontSize = KelinTypography.pageTitle.size,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AskDialogueHeader(
    question: AskQuestion,
    onBack: () -> Unit,
    onOpenSpirit: (() -> Unit)?,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .background(KelinColor.backgroundBase.opacityCompat(0.92f))
            .padding(horizontal = KelinSpacing.pageHorizontal, vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .heightIn(min = KelinSize.minimumTouchTarget)
                .clip(RoundedCornerShape(KelinRadius.small))
                .clickable(role = Role.Button, onClick = onBack)
                .padding(end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "‹",
                color = KelinColor.textPrimary,
                fontSize = KelinTypography.pageTitle.size,
            )
            Text(
                text = "返回",
                color = KelinColor.textPrimary,
                fontSize = KelinTypography.body.size,
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .then(
                    if (onOpenSpirit != null) {
                        Modifier.clickable(role = Role.Button, onClick = onOpenSpirit)
                    } else {
                        Modifier
                    },
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = question.spiritName,
                    color = KelinColor.textPrimary,
                    fontSize = KelinTypography.cardTitle.size,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "为你解答",
                    color = KelinColor.textSecondary,
                    fontSize = KelinTypography.secondary.size,
                )
            }
            val rankText = question.rankName?.takeIf { it.isNotBlank() } ?: if (question.official) "官方精灵" else "门边学徒"
            val subtitle = if (!question.skillTitle.isNullOrBlank()) {
                "《${question.skillTitle}》· $rankText"
            } else {
                rankText
            }
            Text(
                text = subtitle,
                color = KelinColor.accentWarm.copy(alpha = 0.9f),
                fontSize = KelinTypography.label.size,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun Color.opacityCompat(alpha: Float): Color = copy(alpha = alpha)

@Composable
private fun AskUserBubble(text: String, isFirst: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 40.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val shape = RoundedCornerShape(
            topStart = 16.dp,
            topEnd = 16.dp,
            bottomEnd = 4.dp,
            bottomStart = 16.dp,
        )
        Text(
            text = text,
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.body.size,
            lineHeight = KelinTypography.body.lineHeight,
            modifier = Modifier
                .clip(shape)
                .background(KelinColor.accentSurface)
                .border(1.dp, KelinColor.accent.copy(alpha = 0.2f), shape)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        )
        if (isFirst) {
            Text(
                text = "已送达",
                color = KelinColor.textSecondary.copy(alpha = 0.6f),
                fontSize = KelinTypography.label.size,
                modifier = Modifier.padding(end = 4.dp),
            )
        }
    }
}

@Composable
private fun AskSpiritBubble(
    question: AskQuestion,
    text: String,
    isFirstSpirit: Boolean,
    onOpenSpirit: (() -> Unit)?,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(KelinColor.surfaceSecondary)
                .border(1.dp, KelinColor.accent.copy(alpha = 0.3f), CircleShape)
                .then(
                    if (onOpenSpirit != null) {
                        Modifier.clickable(role = Role.Button, onClick = onOpenSpirit)
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "✦",
                color = KelinColor.primaryTint.copy(alpha = 0.9f),
                fontSize = KelinTypography.cardTitle.size,
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = if (onOpenSpirit != null) {
                    Modifier.clickable(role = Role.Button, onClick = onOpenSpirit)
                } else {
                    Modifier
                },
            ) {
                Text(
                    text = question.spiritName,
                    color = KelinColor.textPrimary,
                    fontSize = KelinTypography.secondary.size,
                    fontWeight = FontWeight.Medium,
                )
                val rank = question.rankName?.takeIf { it.isNotBlank() } ?: if (question.official) "官方精灵" else null
                if (rank != null) {
                    Text(
                        text = rank,
                        color = KelinColor.accentWarm,
                        fontSize = KelinTypography.label.size,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(KelinColor.accentSurface)
                            .border(1.dp, KelinColor.accentWarm.copy(alpha = 0.2f), CircleShape)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }

            val bubbleShape = RoundedCornerShape(
                topStart = 4.dp,
                topEnd = 16.dp,
                bottomEnd = 16.dp,
                bottomStart = 16.dp,
            )
            Text(
                text = text,
                color = KelinColor.textPrimary,
                fontSize = KelinTypography.body.size,
                lineHeight = KelinTypography.body.lineHeight,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(bubbleShape)
                    .background(KelinColor.surfacePrimary)
                    .border(1.dp, KelinColor.surfaceSecondary.copy(alpha = 0.4f), bubbleShape)
                    .padding(16.dp),
            )

            if (isFirstSpirit && !question.skillTitle.isNullOrBlank()) {
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(KelinColor.accentWarm, CircleShape),
                    )
                    Text(
                        text = "出自本事《${question.skillTitle}》",
                        color = KelinColor.textSecondary.copy(alpha = 0.7f),
                        fontSize = KelinTypography.label.size,
                    )
                }
            }
        }
    }
}

@Composable
private fun AskReviewPromptCard(onReview: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 46.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(KelinColor.surfacePrimary.copy(alpha = 0.8f))
            .border(1.dp, KelinColor.accent.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onReview)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(KelinColor.accentSurface)
                .border(1.dp, KelinColor.accent.copy(alpha = 0.2f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "评",
                color = KelinColor.accent,
                fontSize = KelinTypography.secondary.size,
                fontWeight = FontWeight.Medium,
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "结束本次解答并评价",
                color = KelinColor.textPrimary,
                fontSize = KelinTypography.secondary.size,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = "去评定本次心境得分，提交后本次提问即收存归档",
                color = KelinColor.textSecondary.copy(alpha = 0.7f),
                fontSize = KelinTypography.label.size,
            )
        }
        Text(
            text = "›",
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.cardTitle.size,
        )
    }
}
