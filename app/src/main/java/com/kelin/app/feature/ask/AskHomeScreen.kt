package com.kelin.app.feature.ask

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinConstrainedContentWidth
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

    KelinConstrainedContentWidth(
        modifier = modifier
            .fillMaxSize()
            .background(KelinColor.backgroundBase),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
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
                    .padding(top = 8.dp, bottom = KelinSpacing.section),
                verticalArrangement = Arrangement.spacedBy(KelinSpacing.section),
            ) {
                if (loadError != null) {
                    AskErrorBanner(
                        error = loadError,
                        onRetry = { retryTick += 1 },
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (recent.isNotEmpty() || isLoading) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "最近提问",
                                color = KelinColor.textPrimary,
                                fontSize = KelinTypography.cardTitle.size,
                                fontWeight = FontWeight.Medium,
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = "近 ${recent.size} 条沉思记录",
                                color = KelinColor.textSecondary,
                                fontSize = KelinTypography.label.size,
                            )
                        }
                    }

                    when {
                        isLoading && recent.isEmpty() -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = KelinSpacing.largeSection),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(color = KelinColor.accent)
                            }
                        }
                        recent.isEmpty() && loadError == null -> {
                            AskEmptyOrbitState()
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
                                    } else {
                                        null
                                    },
                                )
                            }
                        }
                    }
                }

                // Secondary action block matching iOS AskView
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AskPrimaryButton(
                        text = "问艺",
                        enabled = !isOffline,
                        onClick = onComposeQuestion,
                        modifier = Modifier.testTag(AskTags.HOME_COMPOSE),
                    )
                    Text(
                        text = "把心中的困惑，交由通晓本事的精灵接应",
                        color = KelinColor.textSecondary.copy(alpha = 0.6f),
                        fontSize = KelinTypography.secondary.size,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Spacer(modifier = Modifier.height(KelinSpacing.small))
            }
        }
    }
}
