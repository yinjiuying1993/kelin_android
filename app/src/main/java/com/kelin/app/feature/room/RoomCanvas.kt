package com.kelin.app.feature.room

import android.content.res.Resources
import android.util.TypedValue
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kelin.app.domain.model.RoomCanvasLayer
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
                contentAlignment = Alignment.Center,
            ) {
                if (scene.spiritVisible && maxHeight > 0.dp) {
                    RoomSpiritLayer(
                        stageImageName = stageName,
                        title = scene.title,
                        modifier = Modifier.size(minOf(maxWidth * 0.85f, maxHeight, 300.dp)),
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
    Box(modifier.testTag(RoomCanvasTags.STAGE_IMAGE), contentAlignment = Alignment.Center) {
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
