package com.kelin.app.feature.craft

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kelin.app.domain.model.CraftSelfTestLine
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinConstrainedContentWidth
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CraftSelfTestScreen(
    context: CraftSelfTestContext,
    model: CraftSelfTestModel,
    scope: CoroutineScope,
    offline: Boolean,
    onBack: () -> Unit,
    onFinish: () -> Unit,
    onTune: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val updates by model.updates.collectAsState()
    updates

    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(model) {
        model.isOffline = offline
        model.begin()
    }
    LaunchedEffect(offline) { model.isOffline = offline }
    LaunchedEffect(model.lines.size) {
        if (model.lines.isNotEmpty()) {
            listState.animateScrollToItem(model.lines.size + 1)
        }
    }
    BackHandler(onBack = onBack)

    KelinConstrainedContentWidth(
        modifier = modifier
            .fillMaxSize()
            .background(KelinColor.backgroundBase)
            .imePadding()
            .testTag("craft_self_test"),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            CraftPageHeader(
                title = CraftSelfTestPresentation.PAGE_TITLE,
                onBack = onBack,
                backTitle = CraftSelfTestPresentation.BACK_TITLE,
                trailing = {
                    Text(
                        text = CraftSelfTestPresentation.FINISH,
                        color = KelinColor.accent,
                        fontSize = KelinTypography.secondary.size,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(KelinColor.accentSurface.copy(alpha = 0.7f))
                            .clickable(role = Role.Button, onClick = onFinish)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                },
            )

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(
                    horizontal = KelinSpacing.pageHorizontal,
                    vertical = KelinSpacing.small,
                ),
                verticalArrangement = Arrangement.spacedBy(KelinSpacing.section),
            ) {
                item {
                    SandboxBanner(context = context)
                }

                model.statusMessage?.let { status ->
                    item {
                        Text(
                            text = status,
                            color = KelinColor.accentWarm,
                            fontSize = KelinTypography.secondary.size,
                            lineHeight = KelinTypography.secondary.lineHeight,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(KelinRadius.small))
                                .background(KelinColor.surfaceSecondary.copy(alpha = 0.9f))
                                .padding(KelinSpacing.standard)
                                .testTag("craft_self_test_status"),
                        )
                    }
                }

                item {
                    GreetingBlock(
                        spiritName = context.spiritName,
                        quickPrompts = context.quickPrompts,
                        onSelectPrompt = { draft = it },
                    )
                }

                items(model.lines) { line ->
                    when (line) {
                        is CraftSelfTestLine.User -> UserBubble(text = line.text)
                        is CraftSelfTestLine.Reply -> SpiritReplyBubble(
                            spiritName = context.spiritName,
                            body = line.text,
                            onTune = onTune,
                        )
                    }
                }
            }

            // Bottom composer bar matching iOS CraftSelfTestView
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(KelinColor.backgroundBase.copy(alpha = 0.95f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color.Black.copy(alpha = 0.35f)),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = KelinSpacing.pageHorizontal)
                        .padding(top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(
                                    if (model.canSend) KelinColor.success else KelinColor.textSecondary,
                                    CircleShape,
                                ),
                        )
                        Text(
                            text = when {
                                model.isStarting -> CraftSelfTestPresentation.ENGINE_STARTING
                                model.isSending -> CraftSelfTestPresentation.ENGINE_SENDING
                                else -> CraftSelfTestPresentation.ENGINE_READY
                            },
                            color = KelinColor.textSecondary,
                            fontSize = KelinTypography.label.size,
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "↺ ${CraftSelfTestPresentation.CLEAR}",
                        color = KelinColor.textSecondary,
                        fontSize = KelinTypography.label.size,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(role = Role.Button) {
                                scope.launch {
                                    draft = ""
                                    model.restart()
                                }
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .testTag("craft_self_test_clear"),
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = KelinSpacing.pageHorizontal)
                        .padding(bottom = KelinSpacing.standard),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .clip(CircleShape)
                            .background(KelinColor.surfaceSecondary)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        BasicTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            enabled = model.canSend,
                            maxLines = 4,
                            textStyle = TextStyle(
                                color = KelinColor.textPrimary,
                                fontSize = KelinTypography.body.size,
                                lineHeight = KelinTypography.body.lineHeight,
                            ),
                            cursorBrush = SolidColor(KelinColor.accent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("craft_self_test_input"),
                            decorationBox = { inner ->
                                Box {
                                    if (draft.isEmpty()) {
                                        Text(
                                            text = CraftSelfTestPresentation.PLACEHOLDER,
                                            color = KelinColor.textSecondary.copy(alpha = 0.7f),
                                            fontSize = KelinTypography.body.size,
                                        )
                                    }
                                    inner()
                                }
                            },
                        )
                    }

                    val canSubmit = model.canSend && draft.isNotBlank()
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(
                                if (canSubmit) KelinColor.accent else KelinColor.accent.copy(alpha = 0.4f),
                            )
                            .clickable(enabled = canSubmit, role = Role.Button) {
                                val text = draft.trim()
                                draft = ""
                                scope.launch { model.send(text) }
                            }
                            .testTag("craft_self_test_send"),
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SandboxBanner(context: CraftSelfTestContext) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(KelinRadius.standard))
            .background(KelinColor.surfacePrimary.copy(alpha = 0.9f))
            .padding(KelinSpacing.standard),
        horizontalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(KelinColor.accentSurface),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "试",
                color = KelinColor.accentCold,
                fontSize = KelinTypography.label.size,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = CraftSelfTestPresentation.SANDBOX_TITLE,
                    color = KelinColor.textPrimary,
                    fontSize = KelinTypography.label.size,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = CraftSelfTestPresentation.SANDBOX_BADGE,
                    color = KelinColor.accentWarm,
                    fontSize = KelinTypography.label.size,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(KelinColor.surfaceSecondary)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
            Text(
                text = CraftSelfTestPresentation.SANDBOX_BODY,
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.secondary.size,
                lineHeight = KelinTypography.secondary.lineHeight,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 4.dp),
            ) {
                MetaChip("匹配关键词 ${context.keywordCount}个", KelinColor.accentCold)
                MetaChip("详细描述 ${context.descriptionCharCount}字", KelinColor.textSecondary)
                MetaChip(context.visibilityLabel, KelinColor.textSecondary)
            }
        }
    }
}

@Composable
private fun MetaChip(text: String, foreground: Color) {
    Text(
        text = text,
        color = foreground,
        fontSize = KelinTypography.label.size,
        modifier = Modifier
            .clip(CircleShape)
            .background(KelinColor.surfaceSecondary)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GreetingBlock(
    spiritName: String,
    quickPrompts: List<String>,
    onSelectPrompt: (String) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 4.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(KelinColor.accentCold, CircleShape),
            )
            Text(
                text = spiritName,
                color = KelinColor.accentCold,
                fontSize = KelinTypography.label.size,
            )
            Text(
                text = CraftSelfTestPresentation.GREETING_SUFFIX,
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.label.size,
            )
        }

        Text(
            text = CraftSelfTestPresentation.GREETING_BODY,
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.body.size,
            lineHeight = KelinTypography.body.lineHeight,
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 32.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 4.dp,
                        topEnd = KelinRadius.standard,
                        bottomEnd = KelinRadius.standard,
                        bottomStart = KelinRadius.standard,
                    ),
                )
                .background(KelinColor.surfacePrimary)
                .padding(KelinSpacing.standard),
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = CraftSelfTestPresentation.QUICK_PROMPTS_TITLE,
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.label.size,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                quickPrompts.forEach { prompt ->
                    Text(
                        text = prompt,
                        color = KelinColor.textPrimary,
                        fontSize = KelinTypography.secondary.size,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(KelinColor.surfaceSecondary)
                            .clickable(role = Role.Button) { onSelectPrompt(prompt) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun UserBubble(text: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 40.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = CraftSelfTestPresentation.USER_LABEL,
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.label.size,
            modifier = Modifier.padding(end = 4.dp),
        )
        Text(
            text = text,
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.body.size,
            lineHeight = KelinTypography.body.lineHeight,
            modifier = Modifier
                .clip(
                    RoundedCornerShape(
                        topStart = KelinRadius.standard,
                        topEnd = KelinRadius.standard,
                        bottomEnd = 4.dp,
                        bottomStart = KelinRadius.standard,
                    ),
                )
                .background(KelinColor.accentSurface)
                .padding(KelinSpacing.standard),
        )
    }
}

@Composable
private fun SpiritReplyBubble(
    spiritName: String,
    body: String,
    onTune: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(end = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 4.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(KelinColor.accent, CircleShape),
            )
            Text(
                text = "$spiritName 为你解答",
                color = KelinColor.textPrimary,
                fontSize = KelinTypography.label.size,
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(
                    RoundedCornerShape(
                        topStart = 4.dp,
                        topEnd = KelinRadius.standard,
                        bottomEnd = KelinRadius.standard,
                        bottomStart = KelinRadius.standard,
                    ),
                )
                .background(KelinColor.surfacePrimary)
                .padding(KelinSpacing.standard),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = body,
                color = KelinColor.textPrimary,
                fontSize = KelinTypography.body.size,
                lineHeight = KelinTypography.body.lineHeight,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                Text(
                    text = CraftSelfTestPresentation.TUNE,
                    color = KelinColor.accent,
                    fontSize = KelinTypography.secondary.size,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(KelinColor.surfaceSecondary)
                        .clickable(role = Role.Button, onClick = onTune)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}
