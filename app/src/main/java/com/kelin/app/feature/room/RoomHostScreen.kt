package com.kelin.app.feature.room

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.domain.model.RoomDockAction
import com.kelin.app.domain.model.RoomFourPiece
import com.kelin.app.domain.model.RoomHostUiState
import com.kelin.app.domain.model.RoomSceneModel
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinConstrainedContentWidth
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography

object RoomHostStateTags {
    const val LOADING = "room_state_loading"
    const val EMPTY = "room_state_empty"
    const val READY = "room_state_ready"
    const val OFFLINE = "room_state_offline"
    const val ERROR = "room_state_error"
    const val RETRY = "room_state_retry"
}

/**
 * Room host shell covering empty / loading / error / offline / ready (A4-T03).
 */
@Composable
fun RoomHostScreen(
    uiState: RoomHostUiState,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
    onEmptyAction: (() -> Unit)? = null,
    onPrimaryAction: ((RoomDockAction) -> Unit)? = null,
    onSpiritTap: (() -> Unit)? = null,
) {
    val primaryAction = roomPrimaryAction(uiState)
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(KelinColor.backgroundBase)
            .testTag(RoomCanvasTags.HOST),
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
                    showRefreshing = uiState.isRefreshing,
                    primaryAction = requireNotNull(primaryAction),
                    onPrimaryAction = onPrimaryAction,
                    onSpiritTap = onSpiritTap,
                )
                is RoomHostUiState.Offline -> RoomReadyContent(
                    scene = uiState.scene,
                    fourPiece = uiState.fourPiece,
                    stateTag = RoomHostStateTags.OFFLINE,
                    banner = uiState.copy.message,
                    actionCopy = uiState.copy,
                    onRetry = onRetry,
                    primaryAction = requireNotNull(primaryAction),
                    onPrimaryAction = onPrimaryAction,
                    onSpiritTap = onSpiritTap,
                )
                is RoomHostUiState.Error -> {
                    if (uiState.retainedScene != null) {
                        RoomReadyContent(
                            scene = uiState.retainedScene,
                            fourPiece = uiState.retainedFourPiece,
                            stateTag = RoomHostStateTags.ERROR,
                            banner = uiState.copy.message,
                            actionCopy = uiState.copy,
                            onRetry = onRetry,
                            primaryAction = requireNotNull(primaryAction),
                            onPrimaryAction = onPrimaryAction,
                            onSpiritTap = onSpiritTap,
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
    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag(RoomHostStateTags.LOADING),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "房间在准备…",
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.body.size,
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
                    .testTag(RoomHostStateTags.RETRY)
                    .then(if (onAction != null) Modifier.clickable(role = Role.Button, onClick = onAction) else Modifier)
                    .padding(KelinSpacing.standard),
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
    actionCopy: ErrorCopy? = null,
    onRetry: (() -> Unit)? = null,
    showRefreshing: Boolean = false,
    onPrimaryAction: ((RoomDockAction) -> Unit)? = null,
    onSpiritTap: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag(stateTag),
    ) {
        val topBanner = banner ?: scene.offlineBannerText
        if (topBanner != null) {
            Text(
                text = topBanner,
                color = KelinColor.accentWarm,
                fontSize = KelinTypography.label.size,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = KelinSpacing.pageHorizontal)
                    .padding(top = KelinSpacing.small)
                    .background(
                        color = KelinColor.surfaceSecondary.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(999.dp),
                    )
                    .padding(vertical = KelinSpacing.xSmall),
            )
        }

        Text(
            text = scene.title,
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.pageTitle.size,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = KelinSpacing.pageHorizontal)
                .padding(top = KelinSpacing.standard, bottom = KelinSpacing.small),
            textAlign = TextAlign.Start,
        )

        if (showRefreshing) {
            Text(
                text = "更新中",
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.label.size,
                modifier = Modifier
                    .padding(horizontal = KelinSpacing.pageHorizontal)
                    .padding(bottom = KelinSpacing.xSmall),
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            RoomCanvas(
                scene = scene,
                fourPiece = fourPiece,
                modifier = Modifier.fillMaxSize(),
                primaryAction = primaryAction,
                onPrimaryAction = onPrimaryAction?.let { action -> { action(primaryAction) } },
                onSpiritTap = onSpiritTap,
            )
        }

        Text(
            text = roomStatusLine(scene, fourPiece),
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.secondary.size,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = KelinSpacing.pageHorizontal)
                .padding(bottom = KelinSpacing.compact)
                .testTag(RoomCanvasTags.TEXT_STATUS),
            textAlign = TextAlign.Center,
        )

        actionCopy?.recoveryActionTitle?.let { action ->
            Text(
                text = action,
                color = KelinColor.primaryTint,
                fontSize = KelinTypography.label.size,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .testTag(RoomHostStateTags.RETRY)
                    .padding(bottom = KelinSpacing.standard)
                    .background(
                        color = KelinColor.accentSurface,
                        shape = RoundedCornerShape(KelinRadius.small),
                    )
                    .then(if (onRetry != null) Modifier.clickable(role = Role.Button, onClick = onRetry) else Modifier)
                    .padding(horizontal = KelinSpacing.standard, vertical = KelinSpacing.small),
            )
        }
    }
}
