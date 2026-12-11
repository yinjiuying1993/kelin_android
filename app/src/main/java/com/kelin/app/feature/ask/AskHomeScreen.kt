package com.kelin.app.feature.ask

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinConstrainedContentWidth
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography
import java.util.UUID

@Composable
internal fun AskHomeScreen(
    model: AskHistoryModel,
    isOffline: Boolean,
    refreshTick: Int,
    onComposeQuestion: () -> Unit,
    onOpenAllQuestions: () -> Unit,
    onOpenDetail: (UUID) -> Unit,
    onOpenReview: (UUID) -> Unit,
    onOpenSpiritProfile: (UUID, String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var retryTick by remember(model) { mutableIntStateOf(0) }
    var isLoading by remember(model) { mutableStateOf(true) }
    var revision by remember(model) { mutableIntStateOf(0) }
    revision

    LaunchedEffect(model, isOffline, refreshTick, retryTick) {
        model.isOffline = isOffline
        isLoading = true
        model.refreshRecent()
        isLoading = false
        revision += 1
    }

    val recent = model.recent
    val loadError = model.loadError

    KelinConstrainedContentWidth(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(KelinColor.backgroundBase)
                .testTag(AskTags.HOME_SCREEN),
        ) {
            AskPageHeader(
                title = AskPresentation.PAGE_TITLE,
                trailingAction = "全部问答" to onOpenAllQuestions,
                trailingTag = AskTags.HOME_ALL_HISTORY,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = KelinSpacing.pageHorizontal)
                    .padding(bottom = KelinSpacing.section),
                verticalArrangement = Arrangement.spacedBy(KelinSpacing.standard),
            ) {
                if (loadError != null) {
                    AskErrorBanner(
                        error = loadError,
                        onRetry = { retryTick += 1 },
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(KelinRadius.large))
                        .background(KelinColor.surfacePrimary)
                        .border(1.dp, KelinColor.borderSubtle, RoundedCornerShape(KelinRadius.large))
                        .padding(KelinSpacing.standard),
                    verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
                ) {
                    Text(
                        text = "向精灵请教一门手艺",
                        color = KelinColor.textPrimary,
                        fontSize = KelinTypography.cardTitle.size,
                        lineHeight = KelinTypography.cardTitle.lineHeight,
                    )
                    Text(
                        text = "输入你的问题，由服务端为你匹配擅长这门手艺的精灵并作答。",
                        color = KelinColor.textSecondary,
                        fontSize = KelinTypography.secondary.size,
                        lineHeight = KelinTypography.secondary.lineHeight,
                    )
                    AskPrimaryButton(
                        text = "发起提问",
                        enabled = !isOffline,
                        onClick = onComposeQuestion,
                        modifier = Modifier.testTag(AskTags.HOME_COMPOSE),
                    )
                }

                Text(
                    text = "最近提问",
                    color = KelinColor.textSecondary,
                    fontSize = KelinTypography.secondary.size,
                    lineHeight = KelinTypography.secondary.lineHeight,
                )

                when {
                    isLoading && recent.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = KelinSpacing.largeSection),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
                            ) {
                                CircularProgressIndicator(color = KelinColor.accent)
                                Text(
                                    text = "正在加载最近提问…",
                                    color = KelinColor.textSecondary,
                                    fontSize = KelinTypography.secondary.size,
                                )
                            }
                        }
                    }
                    recent.isEmpty() && loadError == null -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(KelinRadius.standard))
                                .background(KelinColor.surfacePrimary)
                                .padding(KelinSpacing.section)
                                .testTag(AskTags.HOME_EMPTY),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(KelinSpacing.small),
                        ) {
                            Text(
                                text = AskPresentation.EMPTY_HOME_TITLE,
                                color = KelinColor.textPrimary,
                                fontSize = KelinTypography.cardTitle.size,
                                lineHeight = KelinTypography.cardTitle.lineHeight,
                            )
                            Text(
                                text = AskPresentation.EMPTY_HOME_MESSAGE,
                                color = KelinColor.textSecondary,
                                fontSize = KelinTypography.secondary.size,
                                lineHeight = KelinTypography.secondary.lineHeight,
                            )
                        }
                    }
                    else -> {
                        recent.forEach { summary ->
                            val card = AskPresentation.card(summary)
                            AskQuestionCard(
                                card = card,
                                onOpenDetail = { onOpenDetail(card.id) },
                                onOpenSpirit = onOpenSpiritProfile,
                                onOpenReview = if (!card.isRated) {
                                    { onOpenReview(card.id) }
                                } else null,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(KelinSpacing.small))
            }
        }
    }
}
