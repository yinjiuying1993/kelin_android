package com.kelin.app.feature.ask

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.kelin.app.core.error.AppError
import com.kelin.app.domain.rules.AskRatingChoice
import com.kelin.app.ui.components.KelinRemoteImage
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinConstrainedContentWidth
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
internal fun AskAllQuestionsScreen(
    scope: AskTabScope,
    isOffline: Boolean,
    refreshTick: Int,
    onBack: () -> Unit,
    onOpenDetail: (UUID) -> Unit,
    onOpenReview: (UUID) -> Unit,
    onOpenSpiritProfile: (UUID, String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val model = remember(scope) {
        AskHistoryModel(
            session = scope.session,
            askService = scope.service,
            isOffline = isOffline,
        )
    }
    val coroutineScope = rememberCoroutineScope()
    var retryTick by remember(model) { mutableIntStateOf(0) }
    var isLoading by remember(model) { mutableStateOf(true) }
    var isLoadingMore by remember(model) { mutableStateOf(false) }
    var revision by remember(model) { mutableIntStateOf(0) }
    revision

    LaunchedEffect(model, isOffline, refreshTick, retryTick) {
        model.isOffline = isOffline
        isLoading = true
        model.refresh()
        isLoading = false
        revision += 1
    }

    val items = model.items
    val loadError = model.loadError
    val activeFilter = model.filter

    KelinConstrainedContentWidth(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(KelinColor.backgroundBase)
                .testTag(AskTags.ALL_QUESTIONS_SCREEN),
        ) {
            AskPageHeader(title = "全部问答", onBack = onBack)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = KelinSpacing.pageHorizontal, vertical = KelinSpacing.small),
                horizontalArrangement = Arrangement.spacedBy(KelinSpacing.small),
            ) {
                AskPresentation.filterOptions.forEach { option ->
                    val selected = activeFilter == option.filter
                    Box(
                        modifier = Modifier
                            .heightIn(min = KelinSize.filterChipHeight)
                            .clip(RoundedCornerShape(KelinRadius.small))
                            .background(if (selected) KelinColor.accent else KelinColor.surfacePrimary)
                            .clickable(role = Role.Button) {
                                if (activeFilter == option.filter || isLoading) return@clickable
                                coroutineScope.launch {
                                    model.isOffline = isOffline
                                    isLoading = true
                                    model.setFilter(option.filter)
                                    isLoading = false
                                    revision += 1
                                }
                            }
                            .padding(horizontal = KelinSpacing.compact, vertical = KelinSpacing.xSmall)
                            .testTag("ask_filter_${option.filter.name.lowercase()}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = option.label,
                            color = if (selected) KelinColor.textPrimary else KelinColor.textSecondary,
                            fontSize = KelinTypography.secondary.size,
                        )
                    }
                }
            }

            if (loadError != null) {
                AskErrorBanner(
                    error = loadError,
                    onRetry = { retryTick += 1 },
                    modifier = Modifier.padding(horizontal = KelinSpacing.pageHorizontal, vertical = KelinSpacing.small),
                )
            }

            when {
                isLoading && items.isEmpty() -> {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = KelinColor.accent)
                    }
                }
                items.isEmpty() && loadError == null -> {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth().padding(KelinSpacing.section),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = AskPresentation.EMPTY_HISTORY_TITLE,
                            color = KelinColor.textSecondary,
                            fontSize = KelinTypography.body.size,
                        )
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
                        itemsIndexed(items, key = { index, item -> "${item.id}_$index" }) { index, summary ->
                            val card = AskPresentation.card(summary)
                            AskQuestionCard(
                                card = card,
                                onOpenDetail = { onOpenDetail(card.id) },
                                onOpenSpirit = onOpenSpiritProfile,
                                onOpenReview = if (!card.isRated) {
                                    { onOpenReview(card.id) }
                                } else null,
                            )
                            if (index == items.lastIndex && model.hasMore && !isLoadingMore && !isOffline) {
                                LaunchedEffect(items.size, model.nextCursor) {
                                    isLoadingMore = true
                                    model.isOffline = isOffline
                                    model.loadMore()
                                    isLoadingMore = false
                                    revision += 1
                                }
                            }
                        }

                        if (model.hasMore) {
                            item(key = "load_more") {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = KelinSpacing.compact),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (isLoadingMore) {
                                        CircularProgressIndicator(color = KelinColor.accent)
                                    } else {
                                        TextButton(
                                            onClick = {
                                                if (isLoadingMore) return@TextButton
                                                coroutineScope.launch {
                                                    isLoadingMore = true
                                                    model.isOffline = isOffline
                                                    model.loadMore()
                                                    isLoadingMore = false
                                                    revision += 1
                                                }
                                            },
                                        ) {
                                            Text("加载更多", color = KelinColor.primaryTint)
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "footer_space") {
                            Spacer(modifier = Modifier.height(KelinSpacing.section))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AskReviewScreen(
    questionId: UUID,
    scope: AskTabScope,
    isOffline: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val model = remember(scope, questionId) {
        AskReviewModel(
            questionId = questionId,
            session = scope.session,
            askService = scope.service,
            isOffline = isOffline,
            clientIds = scope.clientIds,
            accountUserId = scope.accountUserId,
        )
    }
    val coroutineScope = rememberCoroutineScope()
    var retryTick by remember(model) { mutableIntStateOf(0) }
    var isLoading by remember(model) { mutableStateOf(true) }
    var isSubmitting by remember(model) { mutableStateOf(false) }
    var revision by remember(model) { mutableIntStateOf(0) }
    revision

    LaunchedEffect(model, isOffline, retryTick) {
        model.isOffline = isOffline
        isLoading = true
        model.load()
        isLoading = false
        revision += 1
    }

    val question = model.question
    val lockedRating = model.lockedRating
    val submitError = model.submitError

    KelinConstrainedContentWidth(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(KelinColor.backgroundBase)
                .testTag(AskTags.REVIEW_SCREEN),
        ) {
            AskPageHeader(title = "评价这次问艺", onBack = onBack)

            when {
                isLoading && question == null -> {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = KelinColor.accent)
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
                        if (submitError != null) {
                            AskErrorBanner(
                                error = submitError,
                                onRetry = if (submitError != AppError.NotFound) {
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
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = KelinSpacing.pageHorizontal)
                            .padding(top = KelinSpacing.compact, bottom = KelinSpacing.section),
                        verticalArrangement = Arrangement.spacedBy(KelinSpacing.standard),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(KelinRadius.standard))
                                .background(KelinColor.surfacePrimary)
                                .padding(KelinSpacing.standard),
                            verticalArrangement = Arrangement.spacedBy(KelinSpacing.xSmall),
                        ) {
                            Text(
                                text = AskPresentation.spiritMetaLine(question.spiritName, question.official, question.rankName),
                                color = KelinColor.textSecondary,
                                fontSize = KelinTypography.secondary.size,
                            )
                            Text(
                                text = question.question,
                                color = KelinColor.textPrimary,
                                fontSize = KelinTypography.body.size,
                                lineHeight = KelinTypography.body.lineHeight,
                            )
                        }

                        if (submitError != null) {
                            AskErrorBanner(error = submitError)
                        }

                        if (lockedRating != null) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(KelinRadius.standard))
                                    .background(KelinColor.surfaceSecondary)
                                    .padding(KelinSpacing.standard),
                                verticalArrangement = Arrangement.spacedBy(KelinSpacing.xSmall),
                            ) {
                                Text(
                                    text = "已评价：$lockedRating",
                                    color = KelinColor.success,
                                    fontSize = KelinTypography.cardTitle.size,
                                )
                                Text(
                                    text = "评价提交后已锁定，不可重复修改。",
                                    color = KelinColor.textSecondary,
                                    fontSize = KelinTypography.secondary.size,
                                )
                            }
                        }

                        Text(
                            text = "这次回答对你有帮助吗？",
                            color = KelinColor.textPrimary,
                            fontSize = KelinTypography.cardTitle.size,
                        )

                        AskRatingChoice.entries.forEach { choice ->
                            val selected = model.selection == choice
                            val enabled = lockedRating == null && !isSubmitting
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = KelinSize.settingsRowHeight)
                                    .clip(RoundedCornerShape(KelinRadius.standard))
                                    .background(if (selected) KelinColor.accentSurface else KelinColor.surfacePrimary)
                                    .border(
                                        width = 1.dp,
                                        color = if (selected) KelinColor.accent else KelinColor.borderSubtle,
                                        shape = RoundedCornerShape(KelinRadius.standard),
                                    )
                                    .clickable(enabled = enabled, role = Role.RadioButton) {
                                        model.selection = choice
                                        revision += 1
                                    }
                                    .padding(horizontal = KelinSpacing.standard)
                                    .testTag("ask_rating_${choice.name.lowercase()}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = choice.wireName,
                                    color = KelinColor.textPrimary,
                                    fontSize = KelinTypography.body.size,
                                )
                                if (selected) {
                                    Text(
                                        text = if (lockedRating != null) "已锁定" else "已选",
                                        color = KelinColor.primaryTint,
                                        fontSize = KelinTypography.label.size,
                                    )
                                }
                            }
                        }

                        if (lockedRating == null) {
                            AskPrimaryButton(
                                text = if (isSubmitting) "正在提交评价…" else "提交评价",
                                enabled = model.canSubmit && !isSubmitting,
                                onClick = {
                                    if (isSubmitting) return@AskPrimaryButton
                                    coroutineScope.launch {
                                        isSubmitting = true
                                        try {
                                            model.isOffline = isOffline
                                            model.submit()
                                        } finally {
                                            isSubmitting = false
                                            revision += 1
                                        }
                                    }
                                },
                                modifier = Modifier.testTag(AskTags.REVIEW_SUBMIT),
                            )
                        } else {
                            AskSecondaryButton(text = "返回", onClick = onBack)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AskSpiritProfileScreen(
    spiritId: UUID,
    spiritName: String,
    official: Boolean,
    scope: AskTabScope,
    isOffline: Boolean,
    onBack: () -> Unit,
    onOpenSpiritChat: ((UUID, String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val model = remember(scope, spiritId, official) {
        AskSpiritProfileModel(
            spiritId = spiritId,
            session = scope.session,
            askService = scope.service,
            isOffline = isOffline,
            official = official,
        )
    }
    var retryTick by remember(model) { mutableIntStateOf(0) }
    var isLoading by remember(model) { mutableStateOf(true) }
    var chatNotice by remember(model) { mutableStateOf<String?>(null) }
    var revision by remember(model) { mutableIntStateOf(0) }
    revision

    LaunchedEffect(model, isOffline, retryTick) {
        model.isOffline = isOffline
        isLoading = true
        model.load()
        isLoading = false
        revision += 1
    }

    val profile = model.profile
    val loadError = model.loadError

    KelinConstrainedContentWidth(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(KelinColor.backgroundBase)
                .testTag(AskTags.SPIRIT_PROFILE_SCREEN),
        ) {
            AskPageHeader(title = profile?.name ?: spiritName, onBack = onBack)

            when {
                isLoading && profile == null -> {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = KelinColor.accent)
                    }
                }
                profile == null -> {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = KelinSpacing.pageHorizontal),
                        verticalArrangement = Arrangement.spacedBy(KelinSpacing.standard, Alignment.CenterVertically),
                    ) {
                        if (loadError != null) {
                            AskErrorBanner(
                                error = loadError,
                                onRetry = if (loadError != AppError.NotFound) {
                                    { retryTick += 1 }
                                } else null,
                            )
                        }
                        AskSecondaryButton(text = "返回", onClick = onBack)
                    }
                }
                else -> {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = KelinSpacing.pageHorizontal)
                            .padding(top = KelinSpacing.compact, bottom = KelinSpacing.section),
                        verticalArrangement = Arrangement.spacedBy(KelinSpacing.standard),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(KelinRadius.large))
                                .background(KelinColor.surfacePrimary)
                                .border(1.dp, KelinColor.borderSubtle, RoundedCornerShape(KelinRadius.large))
                                .padding(KelinSpacing.standard),
                            verticalArrangement = Arrangement.spacedBy(KelinSpacing.small),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(KelinSpacing.standard),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AskSpiritProfileAvatar(
                                    avatarUrl = profile.avatarUrl,
                                    spiritName = profile.name,
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(KelinSpacing.xSmall),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = profile.name,
                                            color = KelinColor.textPrimary,
                                            fontSize = KelinTypography.pageTitle.size,
                                            lineHeight = KelinTypography.pageTitle.lineHeight,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (official) {
                                            AskStatusBadge(label = "官方精灵", isRated = true)
                                        }
                                    }
                                    Text(
                                        text = "已帮助 ${profile.helpCount} 次",
                                        color = KelinColor.textSecondary,
                                        fontSize = KelinTypography.secondary.size,
                                    )
                                }
                            }
                            if (model.showsChatButton) {
                                AskPrimaryButton(
                                    text = "和它私聊",
                                    enabled = !isOffline,
                                    onClick = {
                                        if (onOpenSpiritChat != null) {
                                            onOpenSpiritChat(profile.id, profile.name)
                                        } else {
                                            chatNotice = AskPresentation.SPIRIT_CHAT_UNAVAILABLE
                                        }
                                    },
                                    modifier = Modifier.testTag(AskTags.SPIRIT_CHAT_BUTTON),
                                )
                                chatNotice?.let { notice ->
                                    Text(
                                        text = notice,
                                        color = KelinColor.textSecondary,
                                        fontSize = KelinTypography.secondary.size,
                                    )
                                }
                            }
                        }

                        Text(
                            text = "公开技能",
                            color = KelinColor.textSecondary,
                            fontSize = KelinTypography.secondary.size,
                        )

                        if (profile.skills.isEmpty()) {
                            Text(
                                text = "暂未公开技能。",
                                color = KelinColor.textSecondary,
                                fontSize = KelinTypography.body.size,
                            )
                        } else {
                            profile.skills.forEach { skill ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(KelinRadius.standard))
                                        .background(KelinColor.surfacePrimary)
                                        .padding(KelinSpacing.standard),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = skill.title,
                                        color = KelinColor.textPrimary,
                                        fontSize = KelinTypography.body.size,
                                        modifier = Modifier.weight(1f),
                                    )
                                    skill.rankName?.let { rank ->
                                        Text(
                                            text = rank,
                                            color = KelinColor.primaryTint,
                                            fontSize = KelinTypography.label.size,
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
private fun AskSpiritProfileAvatar(
    avatarUrl: String?,
    spiritName: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(64.dp)
            .clip(CircleShape)
            .background(KelinColor.surfaceSecondary)
            .border(1.dp, KelinColor.accent.copy(alpha = 0.35f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        KelinRemoteImage(
            url = avatarUrl,
            contentDescription = "${spiritName}的头像",
            modifier = Modifier.fillMaxSize(),
            placeholder = {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                KelinColor.accent.copy(alpha = 0.45f),
                                KelinColor.accentSurface.copy(alpha = 0.2f),
                                Color.Transparent,
                            ),
                        ),
                        radius = size.minDimension * 0.48f,
                    )
                    drawCircle(
                        color = KelinColor.accentSurface,
                        radius = size.minDimension * 0.28f,
                        center = Offset(size.width * 0.5f, size.height * 0.52f),
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 3.dp.toPx(),
                        center = Offset(size.width * 0.41f, size.height * 0.49f),
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 3.dp.toPx(),
                        center = Offset(size.width * 0.59f, size.height * 0.49f),
                    )
                }
            },
        )
    }
}
