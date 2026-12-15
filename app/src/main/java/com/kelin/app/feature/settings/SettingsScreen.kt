package com.kelin.app.feature.settings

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelin.app.BuildConfig
import com.kelin.app.feature.room.KelinScreenBackground
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinConstrainedContentWidth
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography
import kotlinx.coroutines.launch

@Composable
internal fun SettingsScreen(
    controller: SettingsController,
    isOffline: Boolean,
    onBack: () -> Unit,
    onOpenFriends: () -> Unit,
    onOpenMemories: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by controller.state.collectAsState()
    val scope = rememberCoroutineScope()
    var showFeedback by remember { mutableStateOf(false) }
    var showClearMemoriesDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var legalDialogTitle by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(controller, isOffline) {
        controller.refreshFriendCount(isOffline = isOffline)
    }

    if (showClearMemoriesDialog) {
        AlertDialog(
            onDismissRequest = { showClearMemoriesDialog = false },
            title = { Text("清除所有记忆？") },
            text = { Text("清除后无法恢复。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearMemoriesDialog = false
                        scope.launch { controller.clearAllMemories(isOffline = isOffline) }
                    },
                ) {
                    Text("全部清除", color = KelinColor.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearMemoriesDialog = false }) {
                    Text("取消", color = KelinColor.textSecondary)
                }
            },
        )
    }

    if (showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountDialog = false },
            title = { Text("删除这只灵？") },
            text = { Text("所有记忆、消息和关系都会被删除。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteAccountDialog = false
                        scope.launch { controller.deleteAccount(isOffline = isOffline) }
                    },
                ) {
                    Text("删除数据", color = KelinColor.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAccountDialog = false }) {
                    Text("取消", color = KelinColor.textSecondary)
                }
            },
        )
    }

    legalDialogTitle?.let { docTitle ->
        AlertDialog(
            onDismissRequest = { legalDialogTitle = null },
            title = { Text(docTitle) },
            text = {
                Text(
                    if (docTitle == "用户协议") {
                        "欢迎使用可邻（Kelin）。使用本应用即表示您同意遵守服务条款与社区规范。"
                    } else {
                        "我们尊重并保护您的隐私。对话、记忆与账号数据仅用于为您提供陪伴服务，您可随时在设置中清除记忆或注销数据。"
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = { legalDialogTitle = null }) {
                    Text("知道了", color = KelinColor.accent)
                }
            },
        )
    }

    KelinScreenBackground(modifier = modifier) {
        KelinConstrainedContentWidth {
            if (showFeedback) {
                FeedbackSubScreen(
                    state = state,
                    onBack = { showFeedback = false },
                    onDraftEdited = { controller.clearFeedbackNotice() },
                    onSubmit = { text -> scope.launch { controller.submitFeedback(text, isOffline = isOffline) } },
                )
            } else {
                SettingsMainContent(
                    state = state,
                    isOffline = isOffline,
                    onBack = onBack,
                    onToggleVisitOn = { enabled -> scope.launch { controller.toggleVisitOn(enabled, isOffline = isOffline) } },
                    onOpenFriends = onOpenFriends,
                    onOpenMemories = onOpenMemories,
                    onRequestClearMemories = { showClearMemoriesDialog = true },
                    onRequestDeleteAccount = { showDeleteAccountDialog = true },
                    onOpenFeedback = { showFeedback = true },
                    onOpenUserAgreement = { legalDialogTitle = "用户协议" },
                    onOpenPrivacyPolicy = { legalDialogTitle = "隐私政策" },
                )
            }
        }
    }
}

@Composable
private fun SettingsMainContent(
    state: SettingsUiState,
    isOffline: Boolean,
    onBack: () -> Unit,
    onToggleVisitOn: (Boolean) -> Unit,
    onOpenFriends: () -> Unit,
    onOpenMemories: () -> Unit,
    onRequestClearMemories: () -> Unit,
    onRequestDeleteAccount: () -> Unit,
    onOpenFeedback: () -> Unit,
    onOpenUserAgreement: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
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
        ) {
            SettingsPillButton(label = "房间", onClick = onBack)
            Text(
                text = SettingsPresentationRules.TITLE,
                color = KelinColor.textPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.height(1.dp))
        }

        if (isOffline) {
            SettingsBanner(text = SettingsPresentationRules.OFFLINE_BANNER, isDanger = false)
        }
        state.bannerMessage?.let { msg ->
            SettingsBanner(text = msg, isDanger = false)
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            // Group 1: 社交
            SettingsGroupCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("允许来访", color = KelinColor.textPrimary, fontSize = KelinTypography.body.size)
                    Switch(
                        checked = state.visitOn,
                        onCheckedChange = onToggleVisitOn,
                        enabled = !state.isUpdatingVisitOn,
                        colors = SwitchDefaults.colors(checkedTrackColor = KelinColor.accent),
                    )
                }
                SettingsDivider()
                SettingsRowItem(
                    title = "好友管理",
                    trailing = "${state.friendCount} >",
                    onClick = onOpenFriends,
                )
            }

            // Group 2: 数据
            SettingsGroupCard {
                SettingsRowItem(title = "记忆中心", trailing = ">", onClick = onOpenMemories)
                SettingsDivider()
                SettingsRowItem(
                    title = "清除全部记忆",
                    titleColor = KelinColor.textSecondary,
                    onClick = onRequestClearMemories,
                )
                SettingsDivider()
                SettingsRowItem(
                    title = "注销数据",
                    titleColor = KelinColor.danger,
                    onClick = onRequestDeleteAccount,
                )
            }

            // Group 3: 关于
            SettingsGroupCard {
                SettingsRowItem(title = "意见箱", trailing = ">", onClick = onOpenFeedback)
                SettingsDivider()
                SettingsRowItem(title = "用户协议", trailing = ">", onClick = onOpenUserAgreement)
                SettingsDivider()
                SettingsRowItem(title = "隐私政策", trailing = ">", onClick = onOpenPrivacyPolicy)
                SettingsDivider()
                SettingsRowItem(title = "当前版本", trailing = BuildConfig.VERSION_NAME, onClick = null)
            }

            Text(
                text = SettingsPresentationRules.FOOTER_COPY,
                color = KelinColor.textSecondary.copy(alpha = 0.6f),
                fontSize = KelinTypography.label.size,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = KelinSpacing.small),
            )
        }
    }
}

@Composable
private fun FeedbackSubScreen(
    state: SettingsUiState,
    onBack: () -> Unit,
    onDraftEdited: () -> Unit,
    onSubmit: (String) -> Unit,
) {
    var draft by remember { mutableStateOf("") }
    val countedLength = SettingsPresentationRules.unicodeScalarLength(draft)
    val canSubmit = SettingsPresentationRules.canSubmitFeedback(draft, state.feedbackSubmitting)

    LaunchedEffect(state.feedbackNotice) {
        if (state.feedbackNotice == SettingsPresentationRules.FEEDBACK_SUCCESS) {
            draft = ""
        }
    }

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
        ) {
            SettingsPillButton(label = "设置", onClick = onBack)
            Text(
                text = SettingsPresentationRules.FEEDBACK_TITLE,
                color = KelinColor.textPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.height(1.dp))
        }

        state.feedbackNotice?.let { notice ->
            SettingsBanner(text = notice, isDanger = state.feedbackNoticeIsDanger)
        }

        OutlinedTextField(
            value = draft,
            onValueChange = { next ->
                draft = next
                if (state.feedbackNotice != null) onDraftEdited()
            },
            placeholder = {
                Text(SettingsPresentationRules.FEEDBACK_PLACEHOLDER, color = KelinColor.textTertiary)
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = KelinColor.textPrimary,
                unfocusedTextColor = KelinColor.textPrimary,
                focusedBorderColor = KelinColor.accent,
                unfocusedBorderColor = KelinColor.borderSubtle,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 160.dp),
        )

        Text(
            text = "$countedLength/${SettingsPresentationRules.FEEDBACK_MAX_SCALARS}",
            color = if (countedLength > SettingsPresentationRules.FEEDBACK_MAX_SCALARS) KelinColor.danger else KelinColor.textTertiary,
            fontSize = KelinTypography.label.size,
            modifier = Modifier.align(Alignment.End),
        )

        Spacer(modifier = Modifier.height(KelinSpacing.small))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (canSubmit) KelinColor.accent else KelinColor.surfaceSecondary)
                .clickable(enabled = canSubmit, role = Role.Button) { onSubmit(draft) },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (state.feedbackSubmitting) "提交中…" else "提交",
                color = if (canSubmit) KelinColor.textPrimary else KelinColor.textTertiary,
                fontSize = KelinTypography.body.size,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun SettingsGroupCard(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(KelinRadius.standard)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(KelinColor.surfacePrimary)
            .border(1.dp, KelinColor.borderSubtle, shape),
    ) {
        content()
    }
}

@Composable
private fun SettingsRowItem(
    title: String,
    titleColor: Color = KelinColor.textPrimary,
    trailing: String? = null,
    onClick: (() -> Unit)?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = title, color = titleColor, fontSize = KelinTypography.body.size)
        if (trailing != null) {
            Text(text = trailing, color = KelinColor.textSecondary, fontSize = KelinTypography.secondary.size)
        }
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 16.dp),
        thickness = 1.dp,
        color = KelinColor.borderSubtle,
    )
}

@Composable
private fun SettingsPillButton(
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
private fun SettingsBanner(text: String, isDanger: Boolean) {
    val shape = RoundedCornerShape(KelinRadius.small)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (isDanger) KelinColor.danger.copy(alpha = 0.14f) else KelinColor.accentWarm.copy(alpha = 0.14f))
            .border(
                1.dp,
                if (isDanger) KelinColor.danger.copy(alpha = 0.35f) else KelinColor.accentWarm.copy(alpha = 0.35f),
                shape,
            )
            .padding(horizontal = KelinSpacing.compact, vertical = KelinSpacing.small),
    ) {
        Text(
            text = text,
            color = if (isDanger) KelinColor.danger else KelinColor.accentWarm,
            fontSize = KelinTypography.secondary.size,
        )
    }
}
