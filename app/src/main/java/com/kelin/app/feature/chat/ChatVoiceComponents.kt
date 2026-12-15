package com.kelin.app.feature.chat

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelin.app.core.error.AppError
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.core.error.PermissionKind
import com.kelin.app.domain.rules.VoiceComposerPresentation
import com.kelin.app.domain.rules.VoiceRules
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import kotlin.math.PI
import kotlin.math.sin

internal object ChatVoiceLayout {
    val headerSideButton: Dp = 40.dp
    val headerTtsMutedSize: Dp = 36.dp
    val composerControl: Dp = 44.dp
    val composerInnerHeight: Dp = 44.dp
    val composerChromePadding: Dp = 6.dp
    val voiceModeButtonWidth: Dp = 48.dp
    val voiceHoldHeight: Dp = 52.dp
    val voiceHoldCornerRadius: Dp = 14.dp
    val voiceModeButtonCornerRadius: Dp = 16.dp
    val waveformHudMaxWidth: Dp = 270.dp
    val waveformHudHeight: Dp = 48.dp
    const val waveformBarCount: Int = 9
    val waveformBarWidth: Dp = 3.dp
    val waveformBarSpacing: Dp = 6.dp
    val speechBarHeight: Dp = 40.dp
    val speechBarMinWidth: Dp = 136.dp
    const val speechBarWaveCount: Int = 5
    val speechBarWaveWidth: Dp = 3.dp
}

object ChatVoiceTags {
    const val RECORDING_HUD = "chat_voice_recording_hud"
    const val SPEECH_BAR = "chat_spirit_speech_bar"
    const val HEADER_TTS_BUTTON = "chat_header_tts_button"
    const val MIC_PERMISSION_PROMPT = "chat_mic_permission_prompt"
    const val SWITCH_TO_VOICE = "chat_switch_to_voice"
    const val SWITCH_TO_TEXT = "chat_switch_to_text"
    const val HOLD_HOTSPOT = "chat_voice_hold_hotspot"
    const val PROCESSING_HOTSPOT = "chat_voice_processing_hotspot"
}

/**
 * 1:1 parity with iOS `ChatVoiceRecordingHUD`:
 * floating hint ("上滑取消录音" / "松开取消") + 9-bar animated waveform capsule + duration counter.
 */
@Composable
fun ChatVoiceRecordingHUD(
    durationSeconds: Double,
    willCancel: Boolean,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "voice_hud")
    val hintOffset by transition.animateFloat(
        initialValue = 0f,
        targetValue = -4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "hint_bob",
    )
    val wavePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wave_phase",
    )

    val hintText = VoiceComposerPresentation.hintLabel(willCancel)
    val durationText = VoiceRules.formattedHoldDuration(durationSeconds)
    val hudShape = RoundedCornerShape(KelinRadius.standard)

    Column(
        modifier = modifier
            .semantics(mergeDescendants = true) { contentDescription = "$hintText $durationText" }
            .testTag(ChatVoiceTags.RECORDING_HUD),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.offset(y = if (willCancel) 0.dp else hintOffset.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            DoubleChevronUpIcon(
                color = if (willCancel) KelinColor.danger else KelinColor.textSecondary,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = hintText,
                color = if (willCancel) KelinColor.danger else KelinColor.textSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = (-0.2).sp,
            )
        }

        Row(
            modifier = Modifier
                .widthIn(max = ChatVoiceLayout.waveformHudMaxWidth)
                .height(ChatVoiceLayout.waveformHudHeight)
                .alpha(if (willCancel) 0.55f else 1f)
                .shadow(elevation = 10.dp, shape = hudShape, clip = false)
                .clip(hudShape)
                .background(KelinColor.surfacePrimary.copy(alpha = 0.88f))
                .border(1.dp, Color.White.copy(alpha = 0.05f), hudShape)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(KelinSpacing.standard),
        ) {
            Row(
                modifier = Modifier.height(24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ChatVoiceLayout.waveformBarSpacing),
            ) {
                for (index in 0 until ChatVoiceLayout.waveformBarCount) {
                    val baseAlpha = if (index == 2 || index == 4 || index == 6) {
                        1f
                    } else {
                        0.55f + (index % 3) * 0.1f
                    }
                    val barAlpha = if (willCancel) baseAlpha * 0.45f else baseAlpha
                    val phase = wavePhase + index * 0.7f
                    val heightDp = (6f + ((sin(phase.toDouble()).toFloat() + 1f) / 2f) * 16f).dp
                    Box(
                        modifier = Modifier
                            .width(ChatVoiceLayout.waveformBarWidth)
                            .height(heightDp)
                            .clip(CircleShape)
                            .background(KelinColor.accent.copy(alpha = barAlpha)),
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(KelinColor.accent.copy(alpha = if (willCancel) 0.35f else 0.9f)),
                )
                Text(
                    text = durationText,
                    color = KelinColor.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.6.sp,
                )
            }
        }
    }
}

/**
 * 1:1 parity with iOS `ChatSpiritSpeechBar`:
 * attached under spirit reply bubbles that have TTS audio duration.
 */
@Composable
fun ChatSpiritSpeechBar(
    durationMs: Int,
    isPlaying: Boolean,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val formatted = VoiceRules.formattedPlaybackDuration(durationMs)
    val a11yLabel = if (isPlaying) "停止播放" else "播放回复 $formatted"
    val barShape = RoundedCornerShape(KelinRadius.small)
    val wavePattern = intArrayOf(8, 14, 20, 12, 9)

    Box(
        modifier = modifier
            .heightIn(min = KelinSize.minimumTouchTarget)
            .semantics { contentDescription = a11yLabel }
            .clickable(role = Role.Button, onClick = onTap)
            .testTag(ChatVoiceTags.SPEECH_BAR),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            modifier = Modifier
                .widthIn(min = ChatVoiceLayout.speechBarMinWidth)
                .height(ChatVoiceLayout.speechBarHeight)
                .clip(barShape)
                .background(KelinColor.surfaceSecondary.copy(alpha = 0.92f))
                .border(1.dp, Color.White.copy(alpha = 0.06f), barShape)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier.size(20.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (isPlaying) {
                    StopIcon(color = KelinColor.accent, modifier = Modifier.size(12.dp))
                } else {
                    PlayIcon(color = KelinColor.accent, modifier = Modifier.size(12.dp))
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                for (index in 0 until ChatVoiceLayout.speechBarWaveCount) {
                    val base = wavePattern[index % wavePattern.size]
                    val barHeight = if (isPlaying) base.dp else (base - 4).coerceAtLeast(6).dp
                    Box(
                        modifier = Modifier
                            .width(ChatVoiceLayout.speechBarWaveWidth)
                            .height(barHeight)
                            .clip(CircleShape)
                            .background(KelinColor.accent.copy(alpha = if (isPlaying) 0.95f else 0.45f)),
                    )
                }
            }

            Text(
                text = formatted,
                color = KelinColor.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace,
            )
        }
    }
}

/**
 * 1:1 parity with iOS `ChatView.ttsButton`:
 * muted speaker-slash while recording; waveform / stop circular button otherwise.
 */
@Composable
internal fun ChatHeaderTtsButton(
    isPlaying: Boolean,
    isMuted: Boolean,
    isQuotaBlocked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (isMuted) {
        Box(
            modifier = modifier
                .size(KelinSize.minimumTouchTarget)
                .semantics { contentDescription = "语音播报已静音" }
                .testTag(ChatVoiceTags.HEADER_TTS_BUTTON),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(ChatVoiceLayout.headerTtsMutedSize)
                    .clip(CircleShape)
                    .background(KelinColor.surfaceSecondary.copy(alpha = 0.4f))
                    .border(1.dp, Color.White.copy(alpha = 0.05f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                SpeakerSlashIcon(
                    color = KelinColor.textSecondary.copy(alpha = 0.4f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        return
    }

    val enabled = !isQuotaBlocked || isPlaying
    Box(
        modifier = modifier
            .size(KelinSize.minimumTouchTarget)
            .alpha(if (enabled) 1f else 0.4f)
            .semantics { contentDescription = if (isPlaying) "停止播报" else "语音播报" }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .testTag(ChatVoiceTags.HEADER_TTS_BUTTON),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(ChatVoiceLayout.headerSideButton)
                .clip(CircleShape)
                .background(KelinColor.surfaceSecondary.copy(alpha = 0.8f))
                .border(1.dp, Color.White.copy(alpha = 0.05f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (isPlaying) {
                StopIcon(color = KelinColor.accent, modifier = Modifier.size(16.dp))
            } else {
                WaveformIcon(color = KelinColor.accent, modifier = Modifier.size(20.dp))
            }
        }
    }
}

/**
 * 1:1 parity with iOS `ChatView.microphonePermissionPrompt`.
 */
@Composable
internal fun ChatMicrophonePermissionPrompt(
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(KelinRadius.standard)
    val buttonShape = RoundedCornerShape(KelinRadius.small)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(KelinColor.surfacePrimary)
            .border(1.dp, Color.White.copy(alpha = 0.05f), cardShape)
            .padding(KelinSpacing.standard)
            .testTag(ChatVoiceTags.MIC_PERMISSION_PROMPT),
        verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
    ) {
        Text(
            text = ErrorCopy.app(AppError.PermissionDenied(PermissionKind.MICROPHONE)).message,
            color = KelinColor.textSecondary,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(KelinSize.secondaryButtonHeight)
                    .clip(buttonShape)
                    .background(KelinColor.surfaceSecondary)
                    .clickable(role = Role.Button, onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "暂时不用",
                    color = KelinColor.textSecondary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(KelinSize.secondaryButtonHeight)
                    .clip(buttonShape)
                    .background(KelinColor.accentSurface)
                    .clickable(role = Role.Button, onClick = onOpenSettings),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "去设置",
                    color = KelinColor.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
internal fun MicIcon(
    color: Color,
    filled: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val stroke = 1.8.dp.toPx()
        val cx = size.width / 2f
        val capsuleWidth = size.width * 0.34f
        val capsuleHeight = size.height * 0.48f
        val capsuleTop = size.height * 0.12f
        if (filled) {
            drawRoundRect(
                color = color,
                topLeft = Offset(cx - capsuleWidth / 2f, capsuleTop),
                size = Size(capsuleWidth, capsuleHeight),
                cornerRadius = CornerRadius(capsuleWidth / 2f, capsuleWidth / 2f),
            )
        } else {
            drawRoundRect(
                color = color,
                topLeft = Offset(cx - capsuleWidth / 2f, capsuleTop),
                size = Size(capsuleWidth, capsuleHeight),
                cornerRadius = CornerRadius(capsuleWidth / 2f, capsuleWidth / 2f),
                style = Stroke(width = stroke),
            )
        }
        val arcWidth = size.width * 0.62f
        val arcTop = size.height * 0.34f
        val arcHeight = size.height * 0.38f
        drawArc(
            color = color,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - arcWidth / 2f, arcTop),
            size = Size(arcWidth, arcHeight),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        drawLine(
            color = color,
            start = Offset(cx, arcTop + arcHeight),
            end = Offset(cx, size.height * 0.88f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(cx - size.width * 0.18f, size.height * 0.88f),
            end = Offset(cx + size.width * 0.18f, size.height * 0.88f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
internal fun KeyboardIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val stroke = 1.6.dp.toPx()
        val rectTop = size.height * 0.22f
        val rectHeight = size.height * 0.56f
        val rectLeft = size.width * 0.1f
        val rectWidth = size.width * 0.8f
        drawRoundRect(
            color = color,
            topLeft = Offset(rectLeft, rectTop),
            size = Size(rectWidth, rectHeight),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
            style = Stroke(width = stroke),
        )
        val dotRadius = 1.2.dp.toPx()
        val row1Y = rectTop + rectHeight * 0.34f
        val row2Y = rectTop + rectHeight * 0.68f
        for (i in 0..3) {
            val x = rectLeft + rectWidth * (0.22f + i * 0.185f)
            drawCircle(color = color, radius = dotRadius, center = Offset(x, row1Y))
        }
        drawLine(
            color = color,
            start = Offset(rectLeft + rectWidth * 0.26f, row2Y),
            end = Offset(rectLeft + rectWidth * 0.74f, row2Y),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
internal fun SendArrowUpIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val stroke = 2.2.dp.toPx()
        val cx = size.width / 2f
        val topY = size.height * 0.2f
        val bottomY = size.height * 0.8f
        drawLine(
            color = color,
            start = Offset(cx, bottomY),
            end = Offset(cx, topY),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(cx, topY),
            end = Offset(size.width * 0.26f, size.height * 0.44f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(cx, topY),
            end = Offset(size.width * 0.74f, size.height * 0.44f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
internal fun PlayIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val path = Path().apply {
            moveTo(size.width * 0.22f, size.height * 0.14f)
            lineTo(size.width * 0.86f, size.height * 0.5f)
            lineTo(size.width * 0.22f, size.height * 0.86f)
            close()
        }
        drawPath(path = path, color = color)
    }
}

@Composable
internal fun StopIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val inset = size.minDimension * 0.16f
        val side = size.minDimension - inset * 2f
        drawRoundRect(
            color = color,
            topLeft = Offset(inset, inset),
            size = Size(side, side),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
        )
    }
}

@Composable
internal fun WaveformIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val stroke = 2.dp.toPx()
        val fractions = floatArrayOf(0.32f, 0.72f, 0.96f, 0.6f, 0.36f)
        val step = size.width / (fractions.size + 1)
        val cy = size.height / 2f
        fractions.forEachIndexed { index, fraction ->
            val x = step * (index + 1)
            val half = (size.height * fraction) / 2f
            drawLine(
                color = color,
                start = Offset(x, cy - half),
                end = Offset(x, cy + half),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
internal fun SpeakerSlashIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val stroke = 1.8.dp.toPx()
        val path = Path().apply {
            moveTo(size.width * 0.18f, size.height * 0.4f)
            lineTo(size.width * 0.38f, size.height * 0.4f)
            lineTo(size.width * 0.64f, size.height * 0.2f)
            lineTo(size.width * 0.64f, size.height * 0.8f)
            lineTo(size.width * 0.38f, size.height * 0.6f)
            lineTo(size.width * 0.18f, size.height * 0.6f)
            close()
        }
        drawPath(path = path, color = color)
        drawLine(
            color = color,
            start = Offset(size.width * 0.16f, size.height * 0.16f),
            end = Offset(size.width * 0.84f, size.height * 0.84f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
internal fun DoubleChevronUpIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val stroke = 1.6.dp.toPx()
        val leftX = size.width * 0.22f
        val midX = size.width * 0.5f
        val rightX = size.width * 0.78f
        val offsets = floatArrayOf(0.28f, 0.56f)
        for (topRatio in offsets) {
            val path = Path().apply {
                moveTo(leftX, size.height * (topRatio + 0.2f))
                lineTo(midX, size.height * topRatio)
                lineTo(rightX, size.height * (topRatio + 0.2f))
            }
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}
