package com.kelin.app.feature.room

import android.content.res.Resources
import android.util.TypedValue
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.kelin.app.domain.rules.RoomPresenceRules
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography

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
 * The room art sits behind the foreground. Letter, portrait and Dock reserve separate space.
 */
@Composable
fun RoomCanvas(
    scene: RoomSceneModel,
    fourPiece: RoomFourPiece? = null,
    modifier: Modifier = Modifier,
    onPrimaryAction: (() -> Unit)? = null,
    primaryAction: RoomDockAction = scene.primaryDockAction,
    onSpiritTap: (() -> Unit)? = null,
) {
    val stageName = roomStageName(scene, fourPiece)
    Box(modifier.fillMaxSize().testTag(RoomCanvasTags.CANVAS)) {
        RoomBackgroundLayer(
            state = scene.primaryState,
            modifier = Modifier.matchParentSize().testTag(RoomCanvasTags.BACKGROUND),
        )
        Column(
            Modifier.fillMaxSize().padding(horizontal = KelinSpacing.pageHorizontal, vertical = KelinSpacing.small),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            RoomOverlayLayer(scene, fourPiece, Modifier.fillMaxWidth().testTag(RoomCanvasTags.OVERLAY))
            BoxWithConstraints(
                Modifier.weight(1f).fillMaxWidth().testTag(RoomCanvasTags.SPIRIT),
                contentAlignment = BiasAlignment(
                    horizontalBias = 0f,
                    verticalBias = RoomSpiritLayoutMetrics.SPIRIT_VERTICAL_BIAS,
                ),
            ) {
                if (scene.spiritVisible && maxHeight > 0.dp) {
                    val baseSize = minOf(maxWidth * 0.85f, maxHeight, RoomSpiritLayoutMetrics.BASE_SPIRIT_MAX_SIZE_DP.dp)
                    val viewportSize = minOf(
                        baseSize * RoomSpiritLayoutMetrics.MODEL_DISPLAY_SCALE,
                        maxWidth,
                        maxHeight,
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
            RoomDockLayer(
                title = RoomPresenceRules.dockActionTitle(primaryAction),
                onClick = onPrimaryAction,
                modifier = Modifier.fillMaxWidth().testTag(RoomCanvasTags.DOCK),
            )
        }
    }
}

@Composable
private fun RoomBackgroundLayer(
    state: SpiritStatus,
    modifier: Modifier = Modifier,
) {
    // Static room shapes, as in the iOS room composition. No weather or time input.
    Canvas(modifier.background(Brush.verticalGradient(listOf(KelinColor.backgroundCenter, KelinColor.backgroundEdge)))) {
        fun roomShape(x: Float, y: Float, w: Float, h: Float, outlined: Boolean = false) {
            drawRoundRect(
                color = if (outlined) KelinColor.borderSubtle else KelinColor.surfaceSecondary.copy(alpha = 0.5f),
                topLeft = Offset(size.width * x, size.height * y),
                size = Size(size.width * w, size.height * h),
                cornerRadius = CornerRadius(14.dp.toPx()),
                style = if (outlined) Stroke(1.dp.toPx()) else Fill,
            )
        }
        roomShape(0.06f, 0.65f, 0.88f, 0.17f)
        when (state) {
            SpiritStatus.HOME -> {
                roomShape(0.08f, 0.18f, 0.25f, 0.31f, outlined = true)
                roomShape(0.73f, 0.54f, 0.19f, 0.04f)
            }
            SpiritStatus.STUDY -> roomShape(0.14f, 0.56f, 0.2f, 0.08f, outlined = true)
            SpiritStatus.AWAY -> roomShape(0.36f, 0.26f, 0.28f, 0.42f, outlined = true)
            SpiritStatus.LOST -> Unit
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
        RoomSpiritGroundShadow(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = KelinSpacing.small)
                .width(fallbackImageSize * 0.56f)
                .height(22.dp),
        )

        when (val mode = renderMode) {
            is RoomSpiritRenderMode.Model3D -> {
                if (!mode.isReady) {
                    RoomSpirit2DFallback(
                        title = title,
                        stageImageName = stageImageName,
                        modifier = Modifier.size(fallbackImageSize),
                    )
                }
                RoomSpirit3DModelView(
                    assetPath = mode.assetPath,
                    onModelReady = { renderMode = renderMode.onModelReady() },
                    onRenderFailed = { reason -> renderMode = renderMode.onRenderFailed(reason) },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag(RoomCanvasTags.SPIRIT_3D),
                )
            }
            is RoomSpiritRenderMode.Fallback2D -> {
                RoomSpirit2DFallback(
                    title = title,
                    stageImageName = stageImageName,
                    modifier = Modifier
                        .size(fallbackImageSize)
                        .testTag(RoomCanvasTags.SPIRIT_2D_FALLBACK),
                )
            }
        }
    }
}

@Composable
private fun RoomSpiritGroundShadow(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.Black.copy(alpha = 0.28f),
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
    Box(modifier, contentAlignment = Alignment.Center) {
        if (drawable != null) {
            Image(
                painter = painterResource(drawable),
                contentDescription = "$title 的精灵形象",
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(KelinRadius.large)),
            )
        } else {
            Text("精灵图像暂不可用", color = KelinColor.textSecondary, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun RoomDockLayer(
    title: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)?,
) {
    Button(
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        modifier = modifier,
        shape = RoundedCornerShape(KelinRadius.standard),
        colors = ButtonDefaults.buttonColors(
            containerColor = KelinColor.accentSurface,
            contentColor = KelinColor.textPrimary,
            disabledContainerColor = KelinColor.surfaceSecondary,
            disabledContentColor = KelinColor.textSecondary,
        ),
    ) {
        Text(if (onClick != null) title else "$title · 暂不可用", fontSize = KelinTypography.body.size)
    }
}

@Composable
private fun RoomOverlayLayer(
    scene: RoomSceneModel,
    fourPiece: RoomFourPiece?,
    modifier: Modifier = Modifier,
) {
    val letter = if (fourPiece != null) fourPiece.letter else scene.letter
    val emotion = fourPiece?.emotionLabel
    Column(
        modifier = modifier.padding(bottom = KelinSpacing.small),
        verticalArrangement = Arrangement.spacedBy(KelinSpacing.xSmall),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        emotion?.takeIf { it.isNotBlank() }?.let {
            Text(
                text = it,
                color = KelinColor.primaryTint,
                fontSize = KelinTypography.label.size,
                modifier = Modifier.testTag(RoomCanvasTags.EMOTION_LABEL)
                    .background(KelinColor.accentSurface, RoundedCornerShape(KelinRadius.standard))
                    .padding(horizontal = KelinSpacing.compact, vertical = KelinSpacing.xSmall),
            )
        }
        if (letter != null) {
            val shape = RoundedCornerShape(KelinRadius.small)
            Text(
                text = letter.displayTitle,
                color = KelinColor.textPrimary,
                fontSize = KelinTypography.secondary.size,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag(RoomCanvasTags.LETTER)
                    .background(KelinColor.surfacePrimary, shape)
                    .border(1.dp, KelinColor.borderSubtle, shape)
                    .padding(horizontal = KelinSpacing.standard, vertical = KelinSpacing.small),
            )
        }
    }
}
