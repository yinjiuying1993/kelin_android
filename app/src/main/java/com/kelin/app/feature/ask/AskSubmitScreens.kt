package com.kelin.app.feature.ask

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.kelin.app.core.error.AppError
import com.kelin.app.domain.model.AskMatchOutcome
import com.kelin.app.domain.model.AskQuestion
import com.kelin.app.domain.rules.AskQuestionRules
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinConstrainedContentWidth
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography

@Composable
internal fun AskQuestionInputScreen(
    initialText: String,
    isOffline: Boolean,
    onBack: () -> Unit,
    onSubmit: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var draft by remember(initialText) { mutableStateOf(AskPresentation.clampInput(initialText)) }
    val count = AskPresentation.codePointLength(draft)
    val canSubmit = AskPresentation.canSubmitText(draft) && !isOffline

    KelinConstrainedContentWidth(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(KelinColor.backgroundBase)
                .testTag(AskTags.INPUT_SCREEN),
        ) {
            AskPageHeader(title = "发起提问", onBack = onBack)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = KelinSpacing.pageHorizontal)
                    .padding(top = KelinSpacing.compact, bottom = KelinSpacing.section),
                verticalArrangement = Arrangement.spacedBy(KelinSpacing.standard),
            ) {
                if (isOffline) {
                    AskErrorBanner(error = AppError.NetworkUnavailable)
                }
                Text(
                    text = "描述你想请教的问题",
                    color = KelinColor.textPrimary,
                    fontSize = KelinTypography.cardTitle.size,
                    lineHeight = KelinTypography.cardTitle.lineHeight,
                )
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = AskPresentation.clampInput(it) },
                    placeholder = {
                        Text(
                            text = "例如：绿茶用多少度的水泡不容易发苦？",
                            color = KelinColor.textSecondary,
                        )
                    },
                    minLines = 5,
                    maxLines = 10,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = KelinColor.textPrimary,
                        unfocusedTextColor = KelinColor.textPrimary,
                        focusedContainerColor = KelinColor.surfacePrimary,
                        unfocusedContainerColor = KelinColor.surfacePrimary,
                        focusedBorderColor = KelinColor.accent,
                        unfocusedBorderColor = KelinColor.borderSubtle,
                        cursorColor = KelinColor.accent,
                    ),
                    shape = RoundedCornerShape(KelinRadius.standard),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 148.dp)
                        .testTag(AskTags.INPUT_FIELD),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "最多 ${AskQuestionRules.MAX_TEXT_LENGTH} 字",
                        color = KelinColor.textSecondary,
                        fontSize = KelinTypography.label.size,
                    )
                    Text(
                        text = "$count/${AskQuestionRules.MAX_TEXT_LENGTH}",
                        color = if (count >= AskQuestionRules.MAX_TEXT_LENGTH) KelinColor.accentWarm else KelinColor.textSecondary,
                        fontSize = KelinTypography.label.size,
                    )
                }
                AskPrimaryButton(
                    text = "提交问题",
                    enabled = canSubmit,
                    onClick = { onSubmit(draft.trim()) },
                    modifier = Modifier.testTag(AskTags.INPUT_SUBMIT),
                )
            }
        }
    }
}

@Composable
internal fun AskMatchingScreen(
    scope: AskTabScope,
    questionText: String,
    isOffline: Boolean,
    onMatched: (AskQuestion) -> Unit,
    onUnmatched: (String) -> Unit,
    onBackToInput: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val model = remember(scope, questionText) {
        AskMatchModel(
            session = scope.session,
            askService = scope.service,
            isOffline = isOffline,
            clientIds = scope.clientIds,
            accountUserId = scope.accountUserId,
        )
    }
    var retryTick by remember(model) { mutableIntStateOf(0) }
    var isRunning by remember(model, retryTick) { mutableStateOf(true) }
    var revision by remember(model) { mutableIntStateOf(0) }
    revision

    LaunchedEffect(model, retryTick) {
        model.isOffline = isOffline
        isRunning = true
        model.submit(questionText)
        isRunning = false
        revision += 1
        when (val result = model.outcome) {
            is AskMatchOutcome.Matched -> onMatched(result.question)
            is AskMatchOutcome.Unmatched -> onUnmatched(result.questionText)
            null -> Unit
        }
    }

    KelinConstrainedContentWidth(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(KelinColor.backgroundBase)
                .testTag(AskTags.MATCHING_SCREEN),
        ) {
            AskPageHeader(title = "正在匹配精灵", onBack = onBackToInput)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = KelinSpacing.pageHorizontal),
                verticalArrangement = Arrangement.spacedBy(KelinSpacing.standard, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (isRunning) {
                    CircularProgressIndicator(color = KelinColor.accent)
                    Text(
                        text = "正在为你寻找擅长这门手艺的精灵…",
                        color = KelinColor.textPrimary,
                        fontSize = KelinTypography.cardTitle.size,
                    )
                    Text(
                        text = questionText,
                        color = KelinColor.textSecondary,
                        fontSize = KelinTypography.secondary.size,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(KelinRadius.standard))
                            .background(KelinColor.surfacePrimary)
                            .padding(KelinSpacing.standard),
                    )
                } else {
                    val error = model.loadError
                    if (error != null) {
                        AskErrorBanner(
                            error = error,
                            onRetry = { retryTick += 1 },
                        )
                    } else if (model.statusMessage != null) {
                        Text(
                            text = requireNotNull(model.statusMessage),
                            color = KelinColor.textSecondary,
                            fontSize = KelinTypography.body.size,
                        )
                    }
                    AskSecondaryButton(
                        text = "返回修改问题",
                        onClick = onBackToInput,
                    )
                }
            }
        }
    }
}

@Composable
internal fun AskUnmatchedScreen(
    questionText: String,
    onAskAgain: () -> Unit,
    onBackHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    KelinConstrainedContentWidth(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(KelinColor.backgroundBase)
                .testTag(AskTags.UNMATCHED_SCREEN),
        ) {
            AskPageHeader(title = "暂未匹配", onBack = onBackHome)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = KelinSpacing.pageHorizontal),
                verticalArrangement = Arrangement.spacedBy(KelinSpacing.standard, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = AskPresentation.UNMATCHED_TITLE,
                    color = KelinColor.textPrimary,
                    fontSize = KelinTypography.pageTitle.size,
                    lineHeight = KelinTypography.pageTitle.lineHeight,
                )
                Text(
                    text = AskPresentation.UNMATCHED_MESSAGE,
                    color = KelinColor.textSecondary,
                    fontSize = KelinTypography.body.size,
                    lineHeight = KelinTypography.body.lineHeight,
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(KelinRadius.standard))
                        .background(KelinColor.surfacePrimary)
                        .padding(KelinSpacing.standard),
                    verticalArrangement = Arrangement.spacedBy(KelinSpacing.xSmall),
                ) {
                    Text(
                        text = "你的问题",
                        color = KelinColor.textSecondary,
                        fontSize = KelinTypography.label.size,
                    )
                    Text(
                        text = questionText,
                        color = KelinColor.textPrimary,
                        fontSize = KelinTypography.body.size,
                        lineHeight = KelinTypography.body.lineHeight,
                    )
                }
                Spacer(modifier = Modifier.height(KelinSpacing.small))
                AskPrimaryButton(text = "换个问题再问", enabled = true, onClick = onAskAgain)
                AskSecondaryButton(text = "返回问艺", onClick = onBackHome)
            }
        }
    }
}
