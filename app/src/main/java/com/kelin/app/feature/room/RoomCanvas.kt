package com.kelin.app.feature.room

import android.content.res.Resources
import android.util.TypedValue
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kelin.app.domain.model.RoomDockAction
import com.kelin.app.domain.model.RoomFourPiece
import com.kelin.app.domain.model.RoomSceneModel
import com.kelin.app.domain.model.SpiritStatus
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSpacing

object RoomCanvasTags {
    const val HOST = "room_host"
    const val CANVAS = "room_canvas"
    const val BACKGROUND = "room_layer_background"
    const val SPIRIT = "room_layer_spirit"
    const val DOCK = "room_layer_dock"
    const val OVERLAY = "room_layer_overlay"

    /** A4-T02 four-piece field tags bound from SessionStore. */
    const val STAGE_IMAGE = "room_four_piece_stage_image"
    const val EMOTION_LABEL = "room_four_piece_emotion_label"
    const val LETTER = "room_four_piece_letter"
    const val TEXT_STATUS = "room_four_piece_text_status"

    const val SPIRIT_3D = "room_spirit_3d_model"
    const val SPIRIT_2D_FALLBACK = "room_spirit_2d_fallback"

    val layerTagsInOrder: List<String> = listOf(BACKGROUND, SPIRIT, DOCK, OVERLAY)
    val fourPieceTags: List<String> = listOf(STAGE_IMAGE, EMOTION_LABEL, LETTER, TEXT_STATUS)
}

/**
 * Room scene stack matching iOS `RoomSceneStack`:
 * 1. Environment layer by `scene.primaryState` (`.home` / `.away` / `.study` / `.lost`)
 * 2. Spirit entity layer centered at (0.5, 0.46) when `scene.spiritVisible == true`
 */
@Composable
fun RoomCanvas(
    scene: RoomSceneModel,
    fourPiece: RoomFourPiece? = null,
    modifier: Modifier = Modifier,
    onPrimaryAction: (() -> Unit)? = null,
    primaryAction: RoomDockAction = scene.primaryDockAction,
    onSpiritTap: (() -> Unit)? = null,
    spiritName: String = scene.title,
    isRecalling: Boolean = false,
    showsRecallButton: Boolean = true,
    onBookshelfTap: (() -> Unit)? = null,
    onPaperNoteTap: (() -> Unit)? = null,
    onAwayRecallTap: (() -> Unit)? = null,
    onAwaySocialTap: (() -> Unit)? = null,
) {
    val stageName = roomStageName(scene, fourPiece)
    val activeLetter = fourPiece?.letter ?: scene.letter

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = KelinSpacing.pageHorizontal)
            .testTag(RoomCanvasTags.CANVAS),
    ) {
        // 1. Environment layer
        Box(
            modifier = Modifier
                .matchParentSize()
                .testTag(RoomCanvasTags.BACKGROUND),
        ) {
            when (scene.primaryState) {
                SpiritStatus.HOME -> RoomHomeEnvironmentView(
                    letter = activeLetter,
                    onBookshelfTap = onBookshelfTap,
                    onPaperNoteTap = onPaperNoteTap,
                )
                SpiritStatus.AWAY -> RoomAwayEnvironmentView(
                    spiritName = spiritName,
                    letter = activeLetter,
                    isRecalling = isRecalling,
                    showsRecallButton = showsRecallButton,
                    onPaperNoteTap = { onPaperNoteTap?.invoke() },
                    onRecallTap = { onAwayRecallTap?.invoke() },
                    onGoSocialTap = { onAwaySocialTap?.invoke() ?: onPrimaryAction?.invoke() },
                )
                SpiritStatus.STUDY, SpiritStatus.LOST -> RoomLegacyEnvironmentView(
                    primaryState = scene.primaryState,
                    letter = activeLetter,
                )
            }
        }

        // 2. Spirit entity layer (only rendered when spiritVisible == true, i.e., HOME)
        if (scene.spiritVisible) {
            BoxWithConstraints(
                modifier = Modifier
                    .matchParentSize()
                    .testTag(RoomCanvasTags.SPIRIT),
                contentAlignment = BiasAlignment(
                    horizontalBias = 0f,
                    verticalBias = RoomSpiritLayoutMetrics.SPIRIT_VERTICAL_BIAS,
                ),
            ) {
                if (maxHeight > 0.dp) {
                    val baseSize = minOf(
                        maxWidth * 0.85f,
                        maxHeight * 0.68f,
                        RoomSpiritLayoutMetrics.BASE_SPIRIT_MAX_SIZE_DP.dp,
                    )
                    val viewportSize = minOf(
                        baseSize * RoomSpiritLayoutMetrics.MODEL_DISPLAY_SCALE,
                        maxWidth,
                        maxHeight * 0.78f,
                    )
                    RoomSpiritLayer(
                        stageImageName = stageName,
                        title = scene.title,
                        onSpiritTap = onSpiritTap,
                        modifier = Modifier.size(viewportSize),
                        fallbackImageSize = baseSize,
                    )
                }
            }
        }
    }
}

@Composable
private fun RoomSpiritLayer(
    title: String,
    stageImageName: String,
    onSpiritTap: (() -> Unit)?,
    modifier: Modifier = Modifier,
    fallbackImageSize: androidx.compose.ui.unit.Dp = RoomSpiritLayoutMetrics.BASE_SPIRIT_MAX_SIZE_DP.dp,
) {
    val context = LocalContext.current
    val isInspectionMode = LocalInspectionMode.current

    val initialRenderMode = remember(context, isInspectionMode, stageImageName) {
        val supportsGlEs3 = !isInspectionMode && isOpenGlEs3Supported(context)
        val resolvedAssetPath = if (supportsGlEs3) {
            RoomSpirit3DAssetResolver.resolveModelAssetForStage(stageImageName) { path ->
                assetExistsInContext(context, path)
            }
        } else {
            null
        }
        resolveInitialSpiritRenderMode(
            isInspectionMode = isInspectionMode,
            supportsOpenGlEs3 = supportsGlEs3,
            assetPath = resolvedAssetPath,
        )
    }

    var renderMode by remember(initialRenderMode) { mutableStateOf(initialRenderMode) }
    val is3DReady = renderMode is RoomSpiritRenderMode.Model3D && (renderMode as RoomSpiritRenderMode.Model3D).isReady
    val using2DFallback = renderMode is RoomSpiritRenderMode.Fallback2D

    // 2D breathing float only while the 2D fallback is actually shown (never during 3D load).
    val floatProgress = if (using2DFallback && !isInspectionMode) {
        val transition = rememberInfiniteTransition(label = "spirit_float")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2250),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "spirit_float_progress",
        ).value
    } else {
        0f
    }

    val hotspotModifier = if (onSpiritTap != null) {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            role = Role.Button,
            onClick = onSpiritTap,
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .then(hotspotModifier)
            .semantics { contentDescription = "$title 的精灵形象" }
            .testTag(RoomCanvasTags.STAGE_IMAGE),
        contentAlignment = Alignment.Center,
    ) {
        val shadowScale = if (is3DReady) 1f else (1f - 0.18f * floatProgress)
        val shadowAlpha = if (is3DReady) 0.45f else (0.40f - 0.18f * floatProgress)
        RoomSpiritGroundShadow(
            alpha = shadowAlpha,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = KelinSpacing.small)
                .width(fallbackImageSize * 0.56f * shadowScale)
                .height(22.dp),
        )

        when (val mode = renderMode) {
            is RoomSpiritRenderMode.Model3D -> {
                // Match iOS: load Filament/GLB directly. Stay blank (or show only the 3D surface)
                // while the model is loading — never flash the stage 2D image first.
                RoomSpirit3DModelView(
                    assetPath = mode.assetPath,
                    onModelReady = { renderMode = renderMode.onModelReady() },
                    onRenderFailed = { reason -> renderMode = renderMode.onRenderFailed(reason) },
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(if (mode.isReady) 1f else 0f)
                        .testTag(RoomCanvasTags.SPIRIT_3D),
                )
            }
            is RoomSpiritRenderMode.Fallback2D -> {
                RoomSpirit2DFallback(
                    title = title,
                    stageImageName = stageImageName,
                    floatProgress = floatProgress,
                    modifier = Modifier
                        .size(fallbackImageSize)
                        .testTag(RoomCanvasTags.SPIRIT_2D_FALLBACK),
                )
            }
        }
    }
}

@Composable
private fun RoomSpiritGroundShadow(
    alpha: Float,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.Black.copy(alpha = alpha),
                    Color.Transparent,
                ),
                center = Offset(size.width * 0.5f, size.height * 0.5f),
                radius = size.width * 0.5f,
            ),
        )
    }
}

@Composable
private fun RoomSpirit2DFallback(
    title: String,
    stageImageName: String,
    floatProgress: Float,
    modifier: Modifier = Modifier,
) {
    val resources = LocalContext.current.resources
    val drawable = remember(resources, stageImageName) {
        roomStageDrawable(stageImageName) { id ->
            try {
                resources.getValue(id, TypedValue(), true)
                true
            } catch (_: Resources.NotFoundException) {
                false
            }
        }
    }
    Box(
        modifier = modifier
            .offset(y = (-8f * floatProgress).dp)
            .scale(1f + 0.02f * floatProgress),
        contentAlignment = Alignment.Center,
    ) {
        // Soft purple core glow for whelp stage
        if (stageImageName == "whelp_image") {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(KelinColor.accent.copy(alpha = 0.24f), Color.Transparent),
                    ),
                    radius = size.minDimension * 0.42f,
                )
            }
        }
        if (drawable != null) {
            Image(
                painter = painterResource(drawable),
                contentDescription = "$title 的精灵形象",
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(KelinRadius.large)),
            )
        } else {
            Text("精灵图像暂不可用", color = KelinColor.textSecondary, textAlign = TextAlign.Center)
        }
        // 3 floating light fragments matching iOS `SpiritFragments`
        Canvas(modifier = Modifier.fillMaxSize()) {
            listOf(
                Offset(0.22f, 0.26f),
                Offset(0.78f, 0.20f),
                Offset(0.74f, 0.68f),
            ).forEach { pt ->
                drawCircle(
                    color = Color.White.copy(alpha = 0.42f),
                    radius = 2.5.dp.toPx(),
                    center = Offset(size.width * pt.x, size.height * pt.y),
                )
            }
        }
    }
}
