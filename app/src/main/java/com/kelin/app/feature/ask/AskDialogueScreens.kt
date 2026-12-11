package com.kelin.app.feature.ask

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.kelin.app.core.error.AppError
import com.kelin.app.domain.model.AskQuestion
import com.kelin.app.domain.model.AskTurn
import com.kelin.app.domain.model.AskTurnRole
import com.kelin.app.domain.rules.AskQuestionRules
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinConstrainedContentWidth
import com.kelin.app.ui.theme.KelinRadius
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

    KelinConstrainedContentWidth(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(KelinColor.backgroundBase)
                .testTag(AskTags.DIALOGUE_SCREEN),
        ) {
            val reviewLabel = if (question?.rated == true) "查看评价" else "去评价"
            AskPageHeader(
                title = title,
                onBack = onBack,
                trailingAction = question?.let { reviewLabel to { onOpenReview(it.id) } },
            )

            when {
                isLoading && question == null -> {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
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
                                } else null,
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
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = KelinSpacing.pageHorizontal),
                        verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
                    ) {
                        item(key = "header_card") {
                            AskDialogueSpiritCard(
                                question = question,
                                onOpenSpirit = question.spiritId?.let { id ->
                                    { onOpenSpiritProfile(id, question.spiritName, question.official) }
                                },
                            )
                        }

                        if (followError != null) {
                            item(key = "error_banner") {
                                AskErrorBanner(
                                    error = followError,
                                    onRetry = if (followError != AppError.AskClosed && followError !is AppError.InvalidInput) {
                                        { retryTick += 1 }
                                    } else null,
                                )
                            }
                        }

                        items(turns) { turn ->
                            AskTurnBubble(turn = turn)
                        }

                        if (isSending) {
                            item(key = "sending_indicator") {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = KelinSpacing.xSmall),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(KelinSpacing.small),
                                ) {
                                    CircularProgressIndicator(
                                        color = KelinColor.accent,
                                        strokeWidth = 2.dp,
                                    )
                                    Text(
                                        text = "${question.spiritName}正在思索回复…",
                                        color = KelinColor.textSecondary,
                                        fontSize = KelinTypography.secondary.size,
                                    )
                                }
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
                                .background(KelinColor.surfacePrimary)
                                .padding(horizontal = KelinSpacing.pageHorizontal, vertical = KelinSpacing.compact),
                            verticalArrangement = Arrangement.spacedBy(KelinSpacing.small),
                        ) {
                            Text(
                                text = if (question.rated && question.rating != null) {
                                    "已完成评价（${question.rating}），不能再追问。"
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
                    } else {
                        val canSend = model.canSendFollowUp && !isSending && AskPresentation.canSubmitText(draft)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(KelinColor.surfacePrimary)
                                .padding(horizontal = KelinSpacing.pageHorizontal, vertical = KelinSpacing.compact),
                            verticalArrangement = Arrangement.spacedBy(KelinSpacing.xSmall),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(KelinSpacing.small),
                            ) {
                                OutlinedTextField(
                                    value = draft,
                                    onValueChange = { draft = AskPresentation.clampInput(it) },
                                    enabled = !isSending && !isOffline,
                                    placeholder = {
                                        Text(
                                            text = if (isOffline) "离线状态暂不能追问" else "继续追问…",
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
                                        .testTag(AskTags.FOLLOW_INPUT),
                                )
                                Button(
                                    onClick = {
                                        val toSend = draft.trim()
                                        if (toSend.isEmpty() || isSending) return@Button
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
                                    },
                                    enabled = canSend,
                                    shape = RoundedCornerShape(KelinRadius.small),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = KelinColor.accent,
                                        contentColor = KelinColor.textPrimary,
                                        disabledContainerColor = KelinColor.surfaceSecondary,
                                        disabledContentColor = KelinColor.textSecondary,
                                    ),
                                    modifier = Modifier.testTag(AskTags.FOLLOW_SEND),
                                ) {
                                    Text("追问")
                                }
                            }
                            Text(
                                text = "${AskPresentation.codePointLength(draft)}/${AskQuestionRules.MAX_TEXT_LENGTH}",
                                color = KelinColor.textSecondary,
                                fontSize = KelinTypography.label.size,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AskDialogueSpiritCard(
    question: AskQuestion,
    onOpenSpirit: (() -> Unit)?,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(KelinRadius.standard))
            .background(KelinColor.surfacePrimary)
            .border(1.dp, KelinColor.borderSubtle, RoundedCornerShape(KelinRadius.standard))
            .padding(KelinSpacing.standard),
        verticalArrangement = Arrangement.spacedBy(KelinSpacing.xSmall),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = AskPresentation.spiritMetaLine(question.spiritName, question.official, question.rankName),
                color = if (onOpenSpirit != null) KelinColor.primaryTint else KelinColor.textPrimary,
                fontSize = KelinTypography.cardTitle.size,
                lineHeight = KelinTypography.cardTitle.lineHeight,
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (onOpenSpirit != null) {
                            Modifier.clickable(role = Role.Button, onClick = onOpenSpirit)
                        } else {
                            Modifier
                        },
                    ),
            )
            AskStatusBadge(
                label = question.rating?.takeIf { question.rated } ?: "待评价",
                isRated = question.rated,
            )
        }
        question.skillTitle?.takeIf { it.isNotBlank() }?.let { skill ->
            Text(
                text = "匹配技能：$skill",
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.secondary.size,
            )
        }
        if (onOpenSpirit != null) {
            Text(
                text = "点击精灵名查看公开档案",
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.label.size,
            )
        }
    }
}

@Composable
private fun AskTurnBubble(turn: AskTurn) {
    val isUser = turn.role == AskTurnRole.USER
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 310.dp)
                .clip(RoundedCornerShape(KelinRadius.standard))
                .background(if (isUser) KelinColor.accentSurface else KelinColor.surfaceSecondary)
                .padding(KelinSpacing.compact),
            verticalArrangement = Arrangement.spacedBy(KelinSpacing.xSmall),
        ) {
            Text(
                text = if (isUser) "我" else "精灵",
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.label.size,
            )
            Text(
                text = turn.text,
                color = KelinColor.textPrimary,
                fontSize = KelinTypography.body.size,
                lineHeight = KelinTypography.body.lineHeight,
            )
        }
    }
}
