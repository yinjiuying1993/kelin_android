package com.kelin.app.feature.ask

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelin.app.core.error.AppError
import com.kelin.app.domain.model.AskMatchOutcome
import com.kelin.app.domain.model.AskQuestion
import com.kelin.app.domain.rules.AskQuestionRules
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinConstrainedContentWidth
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography
import kotlinx.coroutines.delay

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

    KelinConstrainedContentWidth(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        KelinColor.backgroundBase,
                        KelinColor.backgroundCenter,
                        KelinColor.backgroundEdge,
                    ),
                ),
            )
            .imePadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .testTag(AskTags.INPUT_SCREEN),
        ) {
            AskPageHeader(title = "提问", onBack = onBack)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = KelinSpacing.pageHorizontal)
                    .padding(top = KelinSpacing.standard, bottom = KelinSpacing.standard),
                verticalArrangement = Arrangement.spacedBy(KelinSpacing.section),
            ) {
                if (isOffline) {
                    AskErrorBanner(error = AppError.NetworkUnavailable)
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(KelinColor.accent, CircleShape),
                    )
                    Text(
                        text = "把要解决的事写下来",
                        color = KelinColor.textPrimary,
                        fontSize = KelinTypography.cardTitle.size,
                        fontWeight = FontWeight.Medium,
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(KelinRadius.standard))
                        .background(KelinColor.surfacePrimary)
                        .padding(KelinSpacing.standard),
                ) {
                    BasicTextField(
                        value = draft,
                        onValueChange = { draft = AskPresentation.clampInput(it) },
                        textStyle = TextStyle(
                            color = KelinColor.textPrimary,
                            fontSize = KelinTypography.body.size,
                            lineHeight = KelinTypography.body.lineHeight,
                        ),
                        cursorBrush = SolidColor(KelinColor.accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 180.dp)
                            .testTag(AskTags.INPUT_FIELD),
                        decorationBox = { inner ->
                            Box(contentAlignment = Alignment.TopStart) {
                                if (draft.isEmpty()) {
                                    Text(
                                        text = "写清遇到了什么事、想怎样解决。提交后将由通晓本事的精灵接纳作答…",
                                        color = KelinColor.textSecondary.copy(alpha = 0.7f),
                                        fontSize = KelinTypography.body.size,
                                        lineHeight = KelinTypography.body.lineHeight,
                                    )
                                }
                                inner()
                            }
                        },
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "凝思入卷",
                            color = KelinColor.textSecondary,
                            fontSize = KelinTypography.label.size,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "$count / ${AskQuestionRules.MAX_TEXT_LENGTH}",
                            color = if (count >= AskQuestionRules.MAX_TEXT_LENGTH) {
                                KelinColor.accentWarm
                            } else {
                                KelinColor.textSecondary.copy(alpha = 0.75f)
                            },
                            fontSize = KelinTypography.secondary.size,
                        )
                    }
                }

                // 问艺心契 rules card matching iOS AskQuestionView
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(KelinRadius.standard))
                        .background(KelinColor.surfacePrimary.copy(alpha = 0.7f))
                        .padding(KelinSpacing.standard),
                    verticalArrangement = Arrangement.spacedBy(KelinSpacing.standard),
                ) {
                    Text(
                        text = "✦ 问艺心契",
                        color = KelinColor.textPrimary,
                        fontSize = KelinTypography.cardTitle.size,
                        fontWeight = FontWeight.Medium,
                    )
                    RuleRow("1", "一次只寻访一只掌握对应本事的契合精灵作答，避免嘈杂干扰。")
                    RuleRow("2", "若无匹配技能的精灵，系统将如实告知接不住，不作勉强。")
                    RuleRow("3", "作答后可由您进行心境评分（不满意 / 满意 / 非常满意）并留下字条。")
                }

                // Privacy bar matching iOS AskQuestionView
                Text(
                    text = "提问仅用于匹配技能库与作答，绝不公开您的私人生活、精确位置与房间对话记录。",
                    color = KelinColor.textSecondary,
                    fontSize = KelinTypography.label.size,
                    lineHeight = KelinTypography.label.lineHeight,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(KelinRadius.small))
                        .background(KelinColor.surfaceSecondary.copy(alpha = 0.4f))
                        .padding(horizontal = KelinSpacing.standard, vertical = 10.dp),
                )
            }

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
                    AskPrimaryButton(
                        text = "提交问题",
                        enabled = canSubmit,
                        onClick = { onSubmit(draft.trim()) },
                        modifier = Modifier.testTag(AskTags.INPUT_SUBMIT),
                    )
                    Text(
                        text = "点提交后开始寻访精灵 · 一次只准备一只",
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

@Composable
private fun RuleRow(index: String, text: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = "$index.",
            color = KelinColor.accent,
            fontSize = KelinTypography.secondary.size,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = text,
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.secondary.size,
            lineHeight = KelinTypography.secondary.lineHeight,
        )
    }
}

private val matchingFluxLines = listOf(
    "正在辨认你的问题意象…",
    "正在巡访通晓本事的精灵…",
    "静候最契合的一位接应…",
)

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
    var fluxIndex by remember { mutableIntStateOf(0) }
    revision

    LaunchedEffect(Unit) {
        while (true) {
            delay(3200)
            fluxIndex = (fluxIndex + 1) % matchingFluxLines.size
        }
    }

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

    val infinite = rememberInfiniteTransition(label = "ask_matching_orbit")
    val outerAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(32000, easing = LinearEasing)),
        label = "match_outer",
    )
    val innerAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = -360f,
        animationSpec = infiniteRepeatable(tween(20000, easing = LinearEasing)),
        label = "match_inner",
    )
    val pulseAlpha by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(tween(1200), RepeatMode.Reverse),
        label = "match_pulse",
    )

    KelinConstrainedContentWidth(
        modifier = modifier
            .fillMaxSize()
            .background(KelinColor.backgroundBase),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .testTag(AskTags.MATCHING_SCREEN),
        ) {
            AskPageHeader(title = "寻访中", onBack = onBackToInput)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = KelinSpacing.pageHorizontal)
                    .padding(top = KelinSpacing.standard, bottom = KelinSpacing.standard),
                verticalArrangement = Arrangement.spacedBy(KelinSpacing.section),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Question card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(KelinRadius.standard))
                        .background(KelinColor.surfacePrimary)
                        .padding(KelinSpacing.standard),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(KelinColor.accentSurface)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .alpha(pulseAlpha)
                                    .background(KelinColor.accent, CircleShape),
                            )
                            Text(
                                text = "问艺寻访",
                                color = KelinColor.primaryTint,
                                fontSize = KelinTypography.label.size,
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "方才提问",
                            color = KelinColor.textSecondary,
                            fontSize = KelinTypography.secondary.size,
                        )
                    }
                    Text(
                        text = questionText,
                        color = KelinColor.textPrimary,
                        fontSize = KelinTypography.body.size,
                        lineHeight = KelinTypography.body.lineHeight,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                val error = model.loadError
                if (!isRunning && error != null) {
                    AskErrorBanner(
                        error = error,
                        onRetry = { retryTick += 1 },
                    )
                } else if (!isRunning && model.statusMessage != null) {
                    Text(
                        text = requireNotNull(model.statusMessage),
                        color = KelinColor.accentWarm,
                        fontSize = KelinTypography.secondary.size,
                    )
                }

                // Matching orb stage
                Box(
                    modifier = Modifier.size(200.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(190.dp)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        KelinColor.accent.copy(alpha = 0.16f),
                                        Color.Transparent,
                                    ),
                                ),
                                shape = CircleShape,
                            ),
                    )
                    DashedOrbitRing(
                        diameter = 164.dp,
                        color = KelinColor.accent.copy(alpha = 0.18f),
                        dash = floatArrayOf(6f, 8f),
                        modifier = Modifier.rotate(outerAngle),
                    )
                    DashedOrbitRing(
                        diameter = 124.dp,
                        color = KelinColor.accent.copy(alpha = 0.24f),
                        dash = floatArrayOf(20f, 0f),
                        modifier = Modifier.rotate(innerAngle),
                    )
                    Box(
                        modifier = Modifier
                            .size(112.dp)
                            .clip(CircleShape)
                            .background(KelinColor.surfaceSecondary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(KelinColor.accentSurface.copy(alpha = 0.8f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "✦",
                                    color = KelinColor.primaryTint,
                                    fontSize = KelinTypography.pageTitle.size,
                                )
                            }
                            Text(
                                text = "感应中",
                                color = KelinColor.textSecondary.copy(alpha = 0.7f),
                                fontSize = KelinTypography.label.size,
                                letterSpacing = 2.sp,
                            )
                        }
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "匹配中 · 正在找有这门本事的精灵",
                        color = KelinColor.textPrimary,
                        fontSize = KelinTypography.pageTitle.size,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "一次只寻访一只 · 绝不嘈杂打扰",
                        color = KelinColor.textSecondary,
                        fontSize = KelinTypography.secondary.size,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = matchingFluxLines[fluxIndex],
                        color = KelinColor.primaryTint.copy(alpha = 0.9f),
                        fontSize = KelinTypography.secondary.size,
                        textAlign = TextAlign.Center,
                    )
                }

                // Principle card matching iOS AskMatchingView
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(KelinRadius.standard))
                        .background(KelinColor.surfacePrimary)
                        .padding(KelinSpacing.standard),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "寻访心契",
                        color = KelinColor.textPrimary,
                        fontSize = KelinTypography.body.size,
                        fontWeight = FontWeight.Medium,
                    )
                    PrincipleBullet("若无匹配技能的精灵，系统将如实告知接不住，不作敷衍勉强。")
                    PrincipleBullet("匹配成功后，它将即刻接引并在静谧长夜为你解答。")
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(KelinColor.backgroundBase)
                    .padding(horizontal = KelinSpacing.pageHorizontal)
                    .padding(top = 8.dp, bottom = KelinSpacing.standard),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (!isRunning && (model.loadError != null || model.statusMessage != null)) {
                    AskSecondaryButton(text = "返回修改问题", onClick = onBackToInput)
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(KelinSize.primaryButtonHeight)
                            .clip(RoundedCornerShape(KelinRadius.small))
                            .background(KelinColor.accentSurface),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (isRunning) "寻访中…" else "处理中…",
                            color = KelinColor.textPrimary.copy(alpha = 0.7f),
                            fontSize = KelinTypography.cardTitle.size,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
                Text(
                    text = "匹配和作答完成前，问题不可修改",
                    color = KelinColor.textSecondary.copy(alpha = 0.6f),
                    fontSize = KelinTypography.label.size,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun PrincipleBullet(text: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 7.dp)
                .size(4.dp)
                .background(KelinColor.textSecondary.copy(alpha = 0.5f), CircleShape),
        )
        Text(
            text = text,
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.secondary.size,
            lineHeight = KelinTypography.secondary.lineHeight,
        )
    }
}

@Composable
internal fun AskUnmatchedScreen(
    questionText: String,
    onAskAgain: () -> Unit,
    onBackHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    KelinConstrainedContentWidth(
        modifier = modifier
            .fillMaxSize()
            .background(KelinColor.backgroundBase),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .testTag(AskTags.UNMATCHED_SCREEN),
        ) {
            AskPageHeader(title = "寻访结果", onBack = onBackHome)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = KelinSpacing.pageHorizontal)
                    .padding(top = KelinSpacing.section),
                verticalArrangement = Arrangement.spacedBy(KelinSpacing.section),
            ) {
                Text(
                    text = "暂时没有精灵能接住这个问题",
                    color = KelinColor.textPrimary,
                    fontSize = KelinTypography.pageTitle.size,
                    lineHeight = KelinTypography.pageTitle.lineHeight,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = "系统已如实记录本次寻访结果。你可以稍后再问，或调整提问方式；我们不会自动换另一只精灵重试。",
                    color = KelinColor.textSecondary,
                    fontSize = KelinTypography.body.size,
                    lineHeight = KelinTypography.body.lineHeight,
                )
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "你的提问",
                        color = KelinColor.textSecondary,
                        fontSize = KelinTypography.label.size,
                    )
                    Text(
                        text = questionText,
                        color = KelinColor.textPrimary,
                        fontSize = KelinTypography.body.size,
                        lineHeight = KelinTypography.body.lineHeight,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(KelinRadius.standard))
                            .background(KelinColor.surfacePrimary)
                            .padding(KelinSpacing.standard),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = KelinSpacing.pageHorizontal)
                    .padding(bottom = KelinSpacing.section),
                verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
            ) {
                AskPrimaryButton(text = "返回问艺", enabled = true, onClick = onBackHome)
                AskSecondaryButton(text = "换个问题再问", onClick = onAskAgain)
            }
        }
    }
}
