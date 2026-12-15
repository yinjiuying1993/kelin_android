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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kelin.app.core.error.AppError
import com.kelin.app.domain.model.AskHistoryFilter
import com.kelin.app.domain.rules.AskRatingChoice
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

    KelinConstrainedContentWidth(
        modifier = modifier
            .fillMaxSize()
            .background(KelinColor.backgroundBase),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .testTag(AskTags.ALL_QUESTIONS_SCREEN),
        ) {
            AskPageHeader(title = "全部问答", onBack = onBack)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = KelinSpacing.pageHorizontal, vertical = 10.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "全部问答",
                    color = KelinColor.textPrimary,
                    fontSize = KelinTypography.pageTitle.size,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = "已加载 ${items.size} 条求教沉思",
                    color = KelinColor.textSecondary,
                    fontSize = KelinTypography.label.size,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = KelinSpacing.pageHorizontal)
                    .padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AskPresentation.filterOptions.forEach { option ->
                    val selected = activeFilter == option.filter
                    Row(
                        modifier = Modifier
                            .height(KelinSize.filterChipHeight)
                            .clip(CircleShape)
                            .background(if (selected) KelinColor.accentSurface else KelinColor.surfacePrimary)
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
                            .padding(horizontal = 12.dp)
                            .testTag("ask_filter_${option.filter.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (selected && option.filter == AskHistoryFilter.ALL) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(KelinColor.accent, CircleShape),
                            )
                        }
                        Text(
                            text = option.label,
                            color = if (selected) KelinColor.accent else KelinColor.textSecondary,
                            fontSize = KelinTypography.label.size,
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
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = KelinColor.accent)
                    }
                }
                items.isEmpty() && loadError == null -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(KelinSpacing.section),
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
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        itemsIndexed(items, key = { index, item -> "${item.id}_$index" }) { index, summary ->
                            val card = AskPresentation.card(summary)
                            AskQuestionCard(
                                card = card,
                                onOpenDetail = { onOpenDetail(card.id) },
                                onOpenSpirit = onOpenSpiritProfile,
                                onOpenReview = if (!card.isRated) {
                                    { onOpenReview(card.id) }
                                } else {
                                    null
                                },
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
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = KelinSpacing.compact),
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
                                            Text("加载更多", color = KelinColor.accent)
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "footer_note") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 24.dp, bottom = KelinSpacing.section),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 32.dp, height = 4.dp)
                                        .clip(CircleShape)
                                        .background(KelinColor.surfaceSecondary),
                                )
                                Text(
                                    text = "点击任意记录进入提问详情 · 仅展示由通晓本事的精灵接纳解答的往期记录",
                                    color = KelinColor.textSecondary.copy(alpha = 0.7f),
                                    fontSize = KelinTypography.label.size,
                                    textAlign = TextAlign.Center,
                                )
                            }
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

    KelinConstrainedContentWidth(
        modifier = modifier
            .fillMaxSize()
            .background(KelinColor.backgroundBase),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .testTag(AskTags.REVIEW_SCREEN),
        ) {
            AskPageHeader(title = "评价", onBack = onBack)

            when {
                isLoading && question == null -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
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
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = KelinSpacing.pageHorizontal)
                            .padding(top = KelinSpacing.section, bottom = KelinSpacing.standard),
                        verticalArrangement = Arrangement.spacedBy(KelinSpacing.section),
                    ) {
                        // Snapshot card matching iOS AskReviewView
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(KelinRadius.standard))
                                .background(KelinColor.surfacePrimary),
                        ) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .offset(x = 24.dp, y = 24.dp)
                                    .size(96.dp)
                                    .background(
                                        Brush.radialGradient(
                                            colors = listOf(
                                                KelinColor.accent.copy(alpha = 0.14f),
                                                Color.Transparent,
                                            ),
                                        ),
                                        shape = CircleShape,
                                    ),
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(KelinSpacing.standard),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "提问摘要",
                                        color = KelinColor.accentWarm,
                                        fontSize = KelinTypography.label.size,
                                    )
                                    Spacer(Modifier.weight(1f))
                                    Text(
                                        text = if (lockedRating != null) "已归档" else "解答完毕 · 待心契归档",
                                        color = KelinColor.textSecondary,
                                        fontSize = KelinTypography.label.size,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(KelinColor.surfaceSecondary)
                                            .padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                                Text(
                                    text = "「${question.question}」",
                                    color = KelinColor.textPrimary,
                                    fontSize = KelinTypography.body.size,
                                    lineHeight = KelinTypography.body.lineHeight,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val meta = buildString {
                                    append(question.spiritName)
                                    if (!question.skillTitle.isNullOrBlank()) {
                                        append(" · 《${question.skillTitle}》")
                                    }
                                    question.rankName?.takeIf { it.isNotBlank() }?.let {
                                        append(" · $it")
                                    }
                                }
                                Text(
                                    text = meta,
                                    color = KelinColor.textSecondary,
                                    fontSize = KelinTypography.secondary.size,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        if (submitError != null) {
                            AskErrorBanner(error = submitError)
                        }

                        if (lockedRating != null) {
                            Text(
                                text = "本次评价已归档为「$lockedRating」",
                                color = KelinColor.textSecondary,
                                fontSize = KelinTypography.secondary.size,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(KelinRadius.small))
                                    .background(KelinColor.surfaceSecondary.copy(alpha = 0.6f))
                                    .padding(KelinSpacing.standard),
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(KelinSpacing.standard)) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "对${question.spiritName}的解答满意吗？",
                                        color = KelinColor.textPrimary,
                                        fontSize = KelinTypography.cardTitle.size,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    if (lockedRating == null) {
                                        Text(
                                            text = "*",
                                            color = KelinColor.danger,
                                            fontSize = KelinTypography.label.size,
                                        )
                                    }
                                }
                                Text(
                                    text = "评价将记入精灵历练，一次提问仅可评价一次",
                                    color = KelinColor.textSecondary,
                                    fontSize = KelinTypography.secondary.size,
                                )
                            }

                            // Horizontal 3-choice rating row matching iOS AskReviewView
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                AskRatingChoice.entries.forEach { choice ->
                                    val selected = model.selection == choice
                                    val enabled = lockedRating == null && !isSubmitting
                                    val iconText = when (choice) {
                                        AskRatingChoice.UNSATISFIED -> "○"
                                        AskRatingChoice.SATISFIED -> "◉"
                                        AskRatingChoice.VERY_SATISFIED -> "★"
                                    }
                                    val iconColor = when {
                                        !selected -> KelinColor.textSecondary
                                        choice == AskRatingChoice.VERY_SATISFIED -> KelinColor.accentWarm
                                        choice == AskRatingChoice.SATISFIED -> KelinColor.accent
                                        else -> KelinColor.textPrimary
                                    }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(80.dp)
                                            .clip(RoundedCornerShape(KelinRadius.small))
                                            .background(if (selected) KelinColor.accentSurface else KelinColor.surfaceSecondary)
                                            .then(
                                                if (selected) {
                                                    Modifier.border(
                                                        1.dp,
                                                        KelinColor.accent.copy(alpha = 0.45f),
                                                        RoundedCornerShape(KelinRadius.small),
                                                    )
                                                } else {
                                                    Modifier
                                                },
                                            )
                                            .clickable(enabled = enabled, role = Role.RadioButton) {
                                                model.selection = choice
                                                revision += 1
                                            }
                                            .testTag("ask_rating_${choice.name.lowercase()}"),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                                    ) {
                                        Text(
                                            text = iconText,
                                            color = iconColor,
                                            fontSize = KelinTypography.pageTitle.size,
                                        )
                                        Text(
                                            text = choice.wireName,
                                            color = if (selected) KelinColor.textPrimary else KelinColor.textSecondary,
                                            fontSize = KelinTypography.label.size,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Bottom sticky submit block matching iOS AskReviewView
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(KelinColor.backgroundBase),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(Color.White.copy(alpha = 0.06f)),
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = KelinSpacing.pageHorizontal)
                                .padding(top = 8.dp, bottom = KelinSpacing.standard),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (lockedRating == null) {
                                AskPrimaryButton(
                                    text = if (isSubmitting) "正在归档契约…" else "提交并结束本次答疑",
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
                                AskSecondaryButton(text = "返回问艺", onClick = onBack)
                            }
                            Text(
                                text = "提交后本次对话将收录至全部问答历史，不再支持继续追问",
                                color = KelinColor.textSecondary,
                                fontSize = KelinTypography.label.size,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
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

    KelinConstrainedContentWidth(
        modifier = modifier
            .fillMaxSize()
            .background(KelinColor.backgroundBase),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .testTag(AskTags.SPIRIT_PROFILE_SCREEN),
        ) {
            AskPageHeader(title = "精灵详情", onBack = onBack)

            when {
                isLoading && profile == null -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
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
                                } else {
                                    null
                                },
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
                            .padding(bottom = KelinSpacing.section),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // Hero section matching iOS AskSpiritDetailView
                        Spacer(Modifier.height(12.dp))
                        AskSpiritSeedVisual()
                        Spacer(Modifier.height(20.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = profile.name,
                                color = KelinColor.textPrimary,
                                fontSize = KelinTypography.largeTitle.size,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "✦",
                                color = KelinColor.accent,
                                fontSize = KelinTypography.cardTitle.size,
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (official) "官方精灵" else "通晓本事的寄灵",
                            color = KelinColor.textSecondary,
                            fontSize = KelinTypography.secondary.size,
                        )

                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(KelinColor.surfaceSecondary)
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(KelinColor.accent, CircleShape),
                            )
                            Text(
                                text = "帮过 ${profile.helpCount} 次",
                                color = KelinColor.textPrimary,
                                fontSize = KelinTypography.label.size,
                            )
                        }

                        // Public skills section
                        Spacer(Modifier.height(24.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 4.dp, height = 14.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(KelinColor.accent),
                                )
                                Text(
                                    text = "公开技能",
                                    color = KelinColor.textPrimary,
                                    fontSize = KelinTypography.cardTitle.size,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = "${profile.skills.size} 项已就绪",
                                color = KelinColor.textSecondary,
                                fontSize = KelinTypography.label.size,
                            )
                        }

                        Spacer(Modifier.height(12.dp))
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (profile.skills.isEmpty()) {
                                Text(
                                    text = "还没有对外的本事",
                                    color = KelinColor.textSecondary,
                                    fontSize = KelinTypography.body.size,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(KelinRadius.standard))
                                        .background(KelinColor.surfacePrimary)
                                        .padding(KelinSpacing.standard),
                                )
                            } else {
                                profile.skills.forEach { skill ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(KelinRadius.standard))
                                            .background(KelinColor.surfacePrimary)
                                            .padding(KelinSpacing.standard),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(KelinColor.accentSurface),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = "艺",
                                                color = KelinColor.accentCold,
                                                fontSize = KelinTypography.secondary.size,
                                                fontWeight = FontWeight.Medium,
                                            )
                                        }
                                        Text(
                                            text = skill.title,
                                            color = KelinColor.textPrimary,
                                            fontSize = KelinTypography.cardTitle.size,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        skill.rankName?.takeIf { it.isNotBlank() }?.let { rank ->
                                            Text(
                                                text = rank,
                                                color = KelinColor.accentWarm,
                                                fontSize = KelinTypography.label.size,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(KelinColor.accentSurface)
                                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (model.showsChatButton) {
                            Spacer(Modifier.height(KelinSpacing.largeSection))
                            AskPrimaryButton(
                                text = "对话",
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
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = notice,
                                    color = KelinColor.textSecondary,
                                    fontSize = KelinTypography.secondary.size,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
