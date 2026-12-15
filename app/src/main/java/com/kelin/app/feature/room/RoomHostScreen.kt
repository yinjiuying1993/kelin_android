package com.kelin.app.feature.room

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelin.app.BuildConfig
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.domain.model.RoomDockAction
import com.kelin.app.domain.model.RoomFourPiece
import com.kelin.app.domain.model.RoomHostUiState
import com.kelin.app.domain.model.RoomMoreMenuModel
import com.kelin.app.domain.model.RoomSceneModel
import com.kelin.app.domain.model.RoomUserIntent
import com.kelin.app.domain.model.SpiritStatus
import com.kelin.app.domain.rules.LostPresentationRules
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinConstrainedContentWidth
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography

object RoomHostStateTags {
    const val LOADING = "room_state_loading"
    const val EMPTY = "room_state_empty"
    const val READY = "room_state_ready"
    const val OFFLINE = "room_state_offline"
    const val ERROR = "room_state_error"
    const val RETRY = "room_state_retry"
    const val MORE_BUTTON = "room_top_more_button"
}

/**
 * Room host shell matching iOS `RoomView`:
 * TopBar -> Scene Canvas (350ms crossfade) -> Status Copy -> Bottom Dock,
 * plus Paper Note Sheet, Lost Recall Alert, and More Menu Drawer overlay.
 */
@Composable
fun RoomHostScreen(
    uiState: RoomHostUiState,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
    onEmptyAction: (() -> Unit)? = null,
    onPrimaryAction: ((RoomDockAction) -> Unit)? = null,
    onSpiritTap: (() -> Unit)? = null,
    onBookshelfTap: (() -> Unit)? = null,
    onAwayRecallTap: (() -> Unit)? = null,
    onAwaySocialTap: (() -> Unit)? = null,
    moreMenuModel: RoomMoreMenuModel? = null,
    onMoreMenuIntent: ((RoomUserIntent) -> Unit)? = null,
    onOpenOwnSpirit: (() -> Unit)? = null,
    isRecalling: Boolean = false,
    recallHidden: Boolean = false,
    recallMessage: String? = null,
    snapshotVersion: Int? = null,
    showLostRecallDialog: Boolean = false,
    onDismissLostRecallDialog: (() -> Unit)? = null,
    onConfirmLostRecall: (() -> Unit)? = null,
    dockContent: (@Composable () -> Unit)? = null,
) {
    val primaryAction = roomPrimaryAction(uiState)
    var moreMenuOpen by remember { mutableStateOf(false) }
    var paperNoteOpen by remember { mutableStateOf(false) }

    KelinScreenBackground(
        modifier = modifier.testTag(RoomCanvasTags.HOST),
    ) {
        KelinConstrainedContentWidth {
            when (uiState) {
                RoomHostUiState.Loading -> RoomLoadingState()
                is RoomHostUiState.Empty -> RoomMessageState(
                    copy = uiState.copy,
                    tag = RoomHostStateTags.EMPTY,
                    onAction = onEmptyAction,
                )
                is RoomHostUiState.Ready -> RoomReadyContent(
                    scene = uiState.scene,
                    fourPiece = uiState.fourPiece,
                    stateTag = RoomHostStateTags.READY,
                    primaryAction = requireNotNull(primaryAction),
                    onPrimaryAction = onPrimaryAction,
                    onSpiritTap = onSpiritTap,
                    onBookshelfTap = onBookshelfTap,
                    onPaperNoteTap = { paperNoteOpen = true },
                    onMoreTap = moreMenuModel?.let { { moreMenuOpen = true } },
                    onAwayRecallTap = onAwayRecallTap,
                    onAwaySocialTap = onAwaySocialTap,
                    spiritName = moreMenuModel?.spiritName ?: uiState.scene.title,
                    isRecalling = isRecalling,
                    showsRecallButton = !recallHidden,
                    recallMessage = recallMessage,
                    snapshotVersion = snapshotVersion,
                    dockContent = dockContent,
                )
                is RoomHostUiState.Offline -> RoomReadyContent(
                    scene = uiState.scene,
                    fourPiece = uiState.fourPiece,
                    stateTag = RoomHostStateTags.OFFLINE,
                    banner = uiState.copy.message,
                    primaryAction = requireNotNull(primaryAction),
                    onPrimaryAction = onPrimaryAction,
                    onSpiritTap = onSpiritTap,
                    onBookshelfTap = onBookshelfTap,
                    onPaperNoteTap = { paperNoteOpen = true },
                    onMoreTap = moreMenuModel?.let { { moreMenuOpen = true } },
                    onAwayRecallTap = onAwayRecallTap,
                    onAwaySocialTap = onAwaySocialTap,
                    spiritName = moreMenuModel?.spiritName ?: uiState.scene.title,
                    isRecalling = isRecalling,
                    showsRecallButton = !recallHidden,
                    recallMessage = recallMessage,
                    snapshotVersion = snapshotVersion,
                    dockContent = dockContent,
                )
                is RoomHostUiState.Error -> {
                    if (uiState.retainedScene != null) {
                        RoomReadyContent(
                            scene = uiState.retainedScene,
                            fourPiece = uiState.retainedFourPiece,
                            stateTag = RoomHostStateTags.ERROR,
                            banner = uiState.copy.message,
                            primaryAction = requireNotNull(primaryAction),
                            onPrimaryAction = onPrimaryAction,
                            onSpiritTap = onSpiritTap,
                            onBookshelfTap = onBookshelfTap,
                            onPaperNoteTap = { paperNoteOpen = true },
                            onMoreTap = moreMenuModel?.let { { moreMenuOpen = true } },
                            onAwayRecallTap = onAwayRecallTap,
                            onAwaySocialTap = onAwaySocialTap,
                            spiritName = moreMenuModel?.spiritName ?: uiState.retainedScene.title,
                            isRecalling = isRecalling,
                            showsRecallButton = !recallHidden,
                            recallMessage = recallMessage,
                            snapshotVersion = snapshotVersion,
                            dockContent = dockContent,
                        )
                    } else {
                        RoomMessageState(
                            copy = uiState.copy,
                            tag = RoomHostStateTags.ERROR,
                            onAction = onRetry,
                        )
                    }
                }
            }
        }

        // More Menu Drawer overlay
        if (moreMenuModel != null) {
            RoomMoreMenuSheet(
                model = moreMenuModel,
                visible = moreMenuOpen,
                onOpenOwnSpirit = onOpenOwnSpirit,
                onIntent = { intent ->
                    if (intent == RoomUserIntent.DismissMoreMenu) {
                        moreMenuOpen = false
                    } else {
                        moreMenuOpen = false
                        onMoreMenuIntent?.invoke(intent)
                    }
                },
            )
        }
    }

    // Paper Note ModalBottomSheet
    if (paperNoteOpen) {
        val activeLetter = when (uiState) {
            is RoomHostUiState.Ready -> uiState.fourPiece?.letter ?: uiState.scene.letter
            is RoomHostUiState.Offline -> uiState.fourPiece?.letter ?: uiState.scene.letter
            is RoomHostUiState.Error -> uiState.retainedFourPiece?.letter ?: uiState.retainedScene?.letter
            else -> null
        }
        RoomPaperNoteSheet(
            letter = activeLetter,
            onDismiss = { paperNoteOpen = false },
        )
    }

    // Lost Recall confirmation AlertDialog
    if (showLostRecallDialog) {
        AlertDialog(
            onDismissRequest = { onDismissLostRecallDialog?.invoke() },
            containerColor = KelinColor.surfacePrimary,
            titleContentColor = KelinColor.textPrimary,
            textContentColor = KelinColor.textSecondary,
            title = { Text(LostPresentationRules.guideTitle) },
            text = { Text(LostPresentationRules.guideMessage) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDismissLostRecallDialog?.invoke()
                        onConfirmLostRecall?.invoke()
                    },
                ) {
                    Text(LostPresentationRules.foodButton, color = KelinColor.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { onDismissLostRecallDialog?.invoke() }) {
                    Text("先不用", color = KelinColor.textSecondary)
                }
            },
        )
    }
}

/** Backward-compatible entry when caller already has a ready scene. */
@Composable
fun RoomHostScreen(
    scene: RoomSceneModel,
    fourPiece: RoomFourPiece? = null,
    modifier: Modifier = Modifier,
) {
    RoomHostScreen(
        uiState = RoomHostUiState.Ready(scene = scene, fourPiece = fourPiece),
        modifier = modifier,
    )
}

@Composable
private fun RoomLoadingState() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(KelinSpacing.pageHorizontal)
            .testTag(RoomHostStateTags.LOADING),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "寄灵",
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.largeTitle.size,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(KelinSpacing.small))
        Text(
            text = "相处，会在身上留下痕迹",
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.secondary.size,
        )
    }
}

@Composable
private fun RoomMessageState(
    copy: ErrorCopy,
    tag: String,
    onAction: (() -> Unit)?,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(KelinSpacing.pageHorizontal)
            .testTag(tag),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = copy.title,
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.pageTitle.size,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(KelinSpacing.small))
        Text(
            text = copy.message,
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.body.size,
            textAlign = TextAlign.Center,
        )
        copy.recoveryActionTitle?.let { action ->
            Spacer(modifier = Modifier.height(KelinSpacing.section))
            Text(
                text = action,
                color = KelinColor.primaryTint,
                fontSize = KelinTypography.body.size,
                modifier = Modifier
                    .clip(RoundedCornerShape(KelinRadius.small))
                    .background(KelinColor.accentSurface)
                    .testTag(RoomHostStateTags.RETRY)
                    .then(if (onAction != null) Modifier.clickable(role = Role.Button, onClick = onAction) else Modifier)
                    .padding(horizontal = KelinSpacing.section, vertical = KelinSpacing.compact),
            )
        }
    }
}

@Composable
private fun RoomReadyContent(
    scene: RoomSceneModel,
    fourPiece: RoomFourPiece?,
    stateTag: String,
    primaryAction: RoomDockAction,
    banner: String? = null,
    onPrimaryAction: ((RoomDockAction) -> Unit)? = null,
    onSpiritTap: (() -> Unit)? = null,
    onBookshelfTap: (() -> Unit)? = null,
    onPaperNoteTap: (() -> Unit)? = null,
    onMoreTap: (() -> Unit)? = null,
    onAwayRecallTap: (() -> Unit)? = null,
    onAwaySocialTap: (() -> Unit)? = null,
    spiritName: String = scene.title,
    isRecalling: Boolean = false,
    showsRecallButton: Boolean = true,
    recallMessage: String? = null,
    snapshotVersion: Int? = null,
    dockContent: (@Composable () -> Unit)? = null,
) {
    val subtitle = RoomHomeRules.topBarSubtitle(scene, fourPiece)
    val isAway = scene.primaryState == SpiritStatus.AWAY
    val visualIdentity = RoomSceneVisualIdentity.from(scene, fourPiece)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag(stateTag),
    ) {
        // 1. Top bar
        RoomTopBar(
            subtitle = subtitle,
            isAway = isAway,
            snapshotVersion = snapshotVersion,
            onMoreTap = onMoreTap,
        )

        // 2. Scene canvas with 0.35s crossfade on visual identity changes
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            val frame = RoomSceneFrame(identity = visualIdentity, scene = scene, fourPiece = fourPiece)
            Crossfade(
                targetState = frame,
                animationSpec = tween(durationMillis = RoomHomeRules.CROSSFADE_DURATION_MS),
                label = "room_scene_crossfade",
            ) { target ->
                RoomCanvas(
                    scene = target.scene,
                    fourPiece = target.fourPiece,
                    modifier = Modifier.fillMaxSize(),
                    primaryAction = primaryAction,
                    onPrimaryAction = onPrimaryAction?.let { action -> { action(primaryAction) } },
                    onSpiritTap = onSpiritTap,
                    spiritName = spiritName,
                    isRecalling = isRecalling,
                    showsRecallButton = showsRecallButton,
                    onBookshelfTap = onBookshelfTap,
                    onPaperNoteTap = onPaperNoteTap,
                    onAwayRecallTap = onAwayRecallTap,
                    onAwaySocialTap = onAwaySocialTap,
                )
            }
        }

        // 3. Status copy area (vertical 0 dp in away, 8 dp otherwise)
        val offlineText = banner ?: scene.offlineBannerText
        val shortCopy = RoomHomeRules.presenceShortCopy(scene.primaryState)
        val statusVerticalPadding = if (isAway) 0.dp else KelinSpacing.small
        if (offlineText != null || !recallMessage.isNullOrBlank() || shortCopy != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = KelinSpacing.pageHorizontal, vertical = statusVerticalPadding),
                verticalArrangement = Arrangement.spacedBy(KelinSpacing.small),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (offlineText != null) {
                    Text(
                        text = offlineText,
                        color = KelinColor.accentWarm,
                        fontSize = KelinTypography.label.size,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(999.dp))
                            .background(KelinColor.surfaceSecondary.copy(alpha = 0.85f))
                            .padding(vertical = KelinSpacing.xSmall),
                    )
                }
                if (!recallMessage.isNullOrBlank()) {
                    Text(
                        text = recallMessage,
                        color = KelinColor.accentWarm,
                        fontSize = KelinTypography.label.size,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                    )
                }
                if (shortCopy != null) {
                    Text(
                        text = shortCopy,
                        color = KelinColor.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag(RoomCanvasTags.TEXT_STATUS),
                    )
                }
            }
        }

        // 4. Bottom Dock
        if (dockContent != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = KelinSpacing.pageHorizontal)
                    .padding(bottom = KelinSpacing.standard),
            ) {
                dockContent()
            }
        }
    }
}

@Composable
private fun RoomTopBar(
    subtitle: String,
    isAway: Boolean,
    snapshotVersion: Int?,
    onMoreTap: (() -> Unit)?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = KelinSpacing.pageHorizontal, vertical = KelinSpacing.small),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            if (subtitle.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (isAway) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .shadow(4.dp, CircleShape, ambientColor = KelinColor.accentCold, spotColor = KelinColor.accentCold)
                                .clip(CircleShape)
                                .background(KelinColor.accentCold),
                        )
                    }
                    Text(
                        text = subtitle,
                        color = KelinColor.textSecondary,
                        fontSize = KelinTypography.secondary.size,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag(RoomCanvasTags.TEXT_STATUS),
                    )
                }
            }
            if (BuildConfig.DEBUG && snapshotVersion != null) {
                Text(
                    text = "snapshot $snapshotVersion",
                    color = KelinColor.textSecondary.copy(alpha = 0.80f),
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }

        if (onMoreTap != null) {
            Box(
                modifier = Modifier
                    .size(KelinSize.minimumTouchTarget)
                    .clip(CircleShape)
                    .background(KelinColor.surfaceSecondary.copy(alpha = 0.70f))
                    .border(1.dp, Color.White.copy(alpha = 0.06f), CircleShape)
                    .semantics { contentDescription = "打开房间更多菜单" }
                    .clickable(role = Role.Button, onClick = onMoreTap)
                    .testTag(RoomHostStateTags.MORE_BUTTON),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "···",
                    color = KelinColor.textSecondary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

private class RoomSceneFrame(
    val identity: RoomSceneVisualIdentity,
    val scene: RoomSceneModel,
    val fourPiece: RoomFourPiece?,
) {
    override fun equals(other: Any?): Boolean =
        this === other || (other is RoomSceneFrame && identity == other.identity)

    override fun hashCode(): Int = identity.hashCode()
}
