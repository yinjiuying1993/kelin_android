package com.kelin.app.feature.ownspirit

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelin.app.domain.rules.OwnSpiritRules
import com.kelin.app.ui.components.KelinRemoteImage
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinConstrainedContentWidth
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal object OwnSpiritTags {
    const val SCREEN = "own_spirit_screen"
    const val AVATAR_PICKER = "own_spirit_avatar_picker"
    const val RESTORE_DEFAULT = "own_spirit_restore_default"
    const val NICKNAME_EDIT = "own_spirit_nickname_edit"
    const val SAVE_BUTTON = "own_spirit_save_button"
}

/**
 * 1:1 Android implementation of iOS `OwnSpiritView`.
 */
@Composable
internal fun OwnSpiritScreen(
    controller: OwnSpiritController,
    isOffline: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by controller.state.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val focusManager = LocalFocusManager.current

    var copiedInviteCode by remember { mutableStateOf(false) }
    var editingNickname by remember { mutableStateOf(false) }
    var nicknameDraft by remember { mutableStateOf("") }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val rawBytes = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                }.getOrNull()
            } ?: ByteArray(0)
            controller.applyImageData(rawBytes)
        }
    }

    LaunchedEffect(controller, isOffline) {
        controller.load(isOffline = isOffline)
    }

    LaunchedEffect(copiedInviteCode) {
        if (copiedInviteCode) {
            delay(1_500L)
            copiedInviteCode = false
        }
    }

    val localAvatarBitmap: ImageBitmap? = remember(state.avatarJpeg, state.pendingRestore) {
        if (state.pendingRestore) {
            null
        } else {
            state.avatarJpeg?.let(OwnSpiritImagePrep::decodeImageBitmap)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(KelinColor.backgroundBase)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                if (editingNickname) {
                    editingNickname = false
                    controller.commitDisplayedNickname(nicknameDraft)
                }
                focusManager.clearFocus()
            }
            .testTag(OwnSpiritTags.SCREEN),
    ) {
        KelinConstrainedContentWidth {
            Column(modifier = Modifier.fillMaxSize()) {
                OwnSpiritHeader(onBack = onBack)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = KelinSpacing.pageHorizontal)
                        .padding(top = KelinSpacing.xSmall, bottom = KelinSpacing.section),
                    verticalArrangement = Arrangement.spacedBy(KelinSpacing.section),
                ) {
                    OwnSpiritAvatarSection(
                        localAvatarBitmap = localAvatarBitmap,
                        remoteAvatarUrl = if (state.pendingRestore) null else state.savedAvatarUrl,
                        showsRestoreDefault = state.showsRestoreDefault,
                        onPickAvatar = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        onRestoreDefault = controller::restoreDefaultAvatar,
                    )

                    OwnSpiritDetailCard(
                        state = state,
                        editingNickname = editingNickname,
                        nicknameDraft = nicknameDraft,
                        copiedInviteCode = copiedInviteCode,
                        onBeginNicknameEdit = {
                            nicknameDraft = state.shownName
                            editingNickname = true
                        },
                        onNicknameDraftChange = { value ->
                            nicknameDraft = value
                            controller.commitDisplayedNickname(value)
                        },
                        onFinishNicknameEdit = {
                            if (editingNickname) {
                                editingNickname = false
                                controller.commitDisplayedNickname(nicknameDraft)
                                focusManager.clearFocus()
                            }
                        },
                        onCopyInviteCode = {
                            clipboardManager.setText(AnnotatedString(state.inviteCode))
                            copiedInviteCode = true
                        },
                        onRetryLoad = {
                            scope.launch { controller.load(isOffline = isOffline) }
                        },
                    )
                }

                OwnSpiritSaveBar(
                    statusMessage = state.statusMessage,
                    statusIsSuccess = state.statusIsSuccess,
                    canSave = state.canSave,
                    isSaving = state.isSaving,
                    onSave = {
                        if (editingNickname) {
                            editingNickname = false
                            controller.commitDisplayedNickname(nicknameDraft)
                            focusManager.clearFocus()
                        }
                        scope.launch { controller.save() }
                    },
                )
            }
        }
    }
}

@Composable
private fun OwnSpiritHeader(onBack: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(KelinSize.pageHeaderHeight)
            .background(KelinColor.backgroundBase)
            .padding(horizontal = KelinSpacing.pageHorizontal),
    ) {
        Text(
            text = "精灵",
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.pageTitle.size,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.Center),
        )
        Row(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .heightIn(min = KelinSize.minimumTouchTarget)
                .widthIn(min = KelinSize.minimumTouchTarget)
                .semantics { contentDescription = "返回房间" }
                .clickable(role = Role.Button, onClick = onBack),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "‹",
                color = KelinColor.accent,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "房间",
                color = KelinColor.accent,
                fontSize = 16.sp,
                fontWeight = FontWeight.Normal,
            )
        }
    }
}

@Composable
private fun OwnSpiritAvatarSection(
    localAvatarBitmap: ImageBitmap?,
    remoteAvatarUrl: String?,
    showsRestoreDefault: Boolean,
    onPickAvatar: () -> Unit,
    onRestoreDefault: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
    ) {
        Box(
            modifier = Modifier
                .size(124.dp)
                .semantics { contentDescription = "更换头像" }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = onPickAvatar,
                )
                .testTag(OwnSpiritTags.AVATAR_PICKER),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(124.dp)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                KelinColor.accent.copy(alpha = 0.28f),
                                KelinColor.accent.copy(alpha = 0.12f),
                                Color.Transparent,
                            ),
                        ),
                        shape = CircleShape,
                    ),
            )

            Box(
                modifier = Modifier
                    .size(100.dp)
                    .shadow(
                        elevation = 16.dp,
                        shape = CircleShape,
                        ambientColor = Color.Black.copy(alpha = 0.45f),
                        spotColor = Color.Black.copy(alpha = 0.45f),
                    )
                    .clip(CircleShape)
                    .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape),
            ) {
                if (localAvatarBitmap != null) {
                    Image(
                        bitmap = localAvatarBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    KelinRemoteImage(
                        url = remoteAvatarUrl,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        placeholder = {
                            DefaultSpiritAvatarFace(modifier = Modifier.fillMaxSize())
                        },
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(KelinColor.surfaceSecondary.copy(alpha = 0.92f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "✎",
                        color = KelinColor.textPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        Text(
            text = "点头像更换",
            color = KelinColor.textSecondary,
            fontSize = 13.sp,
        )

        if (showsRestoreDefault) {
            Box(
                modifier = Modifier
                    .heightIn(min = KelinSize.minimumTouchTarget)
                    .clickable(role = Role.Button, onClick = onRestoreDefault)
                    .padding(horizontal = KelinSpacing.compact)
                    .testTag(OwnSpiritTags.RESTORE_DEFAULT),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "恢复默认",
                    color = KelinColor.accent,
                    fontSize = 13.sp,
                )
            }
        }
    }
}

@Composable
private fun DefaultSpiritAvatarFace(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.background(KelinColor.surfaceSecondary),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(width = 36.dp, height = 48.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            KelinColor.accent.copy(alpha = 0.45f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )
        Row(
            modifier = Modifier.offset(y = (-6).dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(Color.White),
            )
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(Color.White),
            )
        }
    }
}

@Composable
private fun OwnSpiritDetailCard(
    state: OwnSpiritUiState,
    editingNickname: Boolean,
    nicknameDraft: String,
    copiedInviteCode: Boolean,
    onBeginNicknameEdit: () -> Unit,
    onNicknameDraftChange: (String) -> Unit,
    onFinishNicknameEdit: () -> Unit,
    onCopyInviteCode: () -> Unit,
    onRetryLoad: () -> Unit,
) {
    val cardShape = RoundedCornerShape(KelinRadius.standard)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(KelinColor.surfacePrimary)
            .padding(KelinSpacing.standard),
        verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
    ) {
        Text(
            text = "详细信息",
            color = KelinColor.textSecondary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )

        DetailRow(title = "昵称") {
            NicknameValue(
                originalName = state.originalName,
                shownName = state.shownName,
                editing = editingNickname,
                draft = nicknameDraft,
                onBeginEdit = onBeginNicknameEdit,
                onDraftChange = onNicknameDraftChange,
                onFinishEdit = onFinishNicknameEdit,
            )
        }
        DetailDivider()

        DetailRow(title = "阶段") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(KelinSpacing.small),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(KelinColor.accent.copy(alpha = 0.85f)),
                )
                Text(
                    text = state.stageTitle,
                    color = KelinColor.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
        DetailDivider()

        DetailRow(title = "相伴天数") {
            Text(
                text = state.companionDayText,
                color = KelinColor.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
            )
        }
        DetailDivider()

        DetailRow(title = "邀请码") {
            Row(
                modifier = Modifier
                    .semantics { contentDescription = "复制邀请码" }
                    .clickable(role = Role.Button, onClick = onCopyInviteCode),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(KelinSpacing.small),
            ) {
                Text(
                    text = state.inviteCode,
                    color = KelinColor.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                )
                Text(
                    text = if (copiedInviteCode) "✓" else "⧉",
                    color = if (copiedInviteCode) KelinColor.success else KelinColor.textSecondary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
        DetailDivider()

        DetailRow(title = "帮过次数") {
            when {
                state.isLoadingPublic -> Text(
                    text = "正在取资料",
                    color = KelinColor.textSecondary,
                    fontSize = 15.sp,
                )
                state.publicFailed -> Text(
                    text = "这次没有取到。重试",
                    color = KelinColor.accent,
                    fontSize = 15.sp,
                    modifier = Modifier.clickable(role = Role.Button, onClick = onRetryLoad),
                )
                else -> Text(
                    text = state.helpText,
                    color = KelinColor.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = KelinSpacing.small),
            verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "已公开的本事",
                    color = KelinColor.textSecondary,
                    fontSize = 13.sp,
                )
                Spacer(modifier = Modifier.weight(1f))
                if (!state.isLoadingPublic && !state.publicFailed) {
                    Text(
                        text = state.skillCountText,
                        color = KelinColor.textSecondary.copy(alpha = 0.7f),
                        fontSize = 13.sp,
                    )
                }
            }

            when {
                state.isLoadingPublic -> Text(
                    text = "正在取资料",
                    color = KelinColor.textSecondary,
                    fontSize = 15.sp,
                )
                state.publicFailed -> Unit
                state.skills.isEmpty() -> Text(
                    text = "还没有对外的本事",
                    color = KelinColor.textSecondary,
                    fontSize = 15.sp,
                )
                else -> Column(verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact)) {
                    state.skills.forEach { skill ->
                        PublicSkillRow(skill = skill)
                    }
                }
            }
        }
    }
}

@Composable
private fun NicknameValue(
    originalName: String,
    shownName: String,
    editing: Boolean,
    draft: String,
    onBeginEdit: () -> Unit,
    onDraftChange: (String) -> Unit,
    onFinishEdit: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (editing) {
            val focusRequester = remember { FocusRequester() }
            var hasGainedFocus by remember { mutableStateOf(false) }

            LaunchedEffect(Unit) {
                focusRequester.requestFocus()
            }

            Box(
                modifier = Modifier.widthIn(min = 96.dp, max = 160.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                if (draft.isEmpty()) {
                    Text(
                        text = originalName,
                        color = KelinColor.textSecondary.copy(alpha = 0.6f),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.End,
                    )
                }
                BasicTextField(
                    value = draft,
                    onValueChange = onDraftChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = KelinColor.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.End,
                    ),
                    cursorBrush = SolidColor(KelinColor.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onFinishEdit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onFocusChanged { focusState ->
                            if (focusState.isFocused) {
                                hasGainedFocus = true
                            } else if (hasGainedFocus) {
                                onFinishEdit()
                            }
                        },
                )
            }
            Text(
                text = "${draft.length}/${OwnSpiritRules.NICKNAME_LIMIT}",
                color = if (draft.length > OwnSpiritRules.NICKNAME_LIMIT) KelinColor.danger else KelinColor.textSecondary,
                fontSize = 13.sp,
            )
        } else {
            Text(
                text = shownName,
                color = KelinColor.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .semantics { contentDescription = "修改昵称" }
                    .clickable(role = Role.Button, onClick = onBeginEdit)
                    .testTag(OwnSpiritTags.NICKNAME_EDIT),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "✎",
                    color = KelinColor.accent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun DetailDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(KelinColor.surfaceSecondary.copy(alpha = 0.7f)),
    )
}

@Composable
private fun DetailRow(
    title: String,
    value: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = KelinSpacing.compact),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = KelinColor.textSecondary,
            fontSize = 15.sp,
        )
        Spacer(modifier = Modifier.weight(1f))
        Spacer(modifier = Modifier.width(KelinSpacing.compact))
        value()
    }
}

@Composable
private fun PublicSkillRow(skill: OwnSpiritSkillItem) {
    val tintColor = when (skill.tint) {
        OwnSpiritSkillTint.COLD -> KelinColor.accentCold
        OwnSpiritSkillTint.WARM -> KelinColor.accentWarm
        OwnSpiritSkillTint.ACCENT -> KelinColor.accent
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(KelinRadius.small))
            .background(KelinColor.surfaceSecondary.copy(alpha = 0.6f))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(KelinSpacing.small),
    ) {
        Text(
            text = if (skill.isEven) "✦" else "✎",
            color = tintColor,
            fontSize = 15.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(18.dp),
        )
        Text(
            text = skill.title,
            color = KelinColor.textPrimary,
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (skill.rankTitle.isNotEmpty() && skill.rankTitle != "—") {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(KelinColor.surfaceSecondary)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text(
                    text = skill.rankTitle,
                    color = tintColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun OwnSpiritSaveBar(
    statusMessage: String?,
    statusIsSuccess: Boolean,
    canSave: Boolean,
    isSaving: Boolean,
    onSave: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(KelinColor.backgroundBase)
            .padding(horizontal = KelinSpacing.pageHorizontal)
            .padding(top = KelinSpacing.small, bottom = KelinSpacing.standard),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(KelinSpacing.small),
    ) {
        if (!statusMessage.isNullOrEmpty()) {
            Text(
                text = statusMessage,
                color = if (statusIsSuccess) KelinColor.success else KelinColor.textSecondary,
                fontSize = 13.sp,
            )
        }
        val buttonShape = RoundedCornerShape(KelinRadius.small)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(KelinSize.primaryButtonHeight)
                .alpha(if (canSave) 1f else 0.45f)
                .clip(buttonShape)
                .background(KelinColor.accent)
                .clickable(
                    enabled = canSave,
                    role = Role.Button,
                    onClick = onSave,
                )
                .testTag(OwnSpiritTags.SAVE_BUTTON),
            contentAlignment = Alignment.Center,
        ) {
            if (isSaving) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(20.dp),
                )
            } else {
                Text(
                    text = "保存",
                    color = Color.White,
                    fontSize = KelinTypography.body.size,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}
