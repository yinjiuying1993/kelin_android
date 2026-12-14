package com.kelin.app.feature.room

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelin.app.domain.model.RoomLetter
import com.kelin.app.domain.model.SpiritStatus
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinLayout
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography

object RoomEnvironmentTags {
    const val HOME_BOOKSHELF: String = "room_home_bookshelf"
    const val HOME_PAPER_NOTE: String = "room_home_paper_note"
    const val AWAY_NOTE_CARD: String = "room_away_note_card"
    const val AWAY_RECALL_BUTTON: String = "room_away_recall_button"
    const val AWAY_SOCIAL_BUTTON: String = "room_away_social_button"
}

/** Global dark radial gradient background matching iOS `kelinScreenBackground()`. */
@Composable
internal fun KelinScreenBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(KelinColor.backgroundBase),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(KelinColor.backgroundCenter, KelinColor.backgroundEdge),
                    center = Offset(size.width * 0.5f, size.height * 0.45f),
                    radius = 420.dp.toPx(),
                ),
            )
        }
        content()
    }
}

/**
 * `.home` environment matching iOS `RoomHomeEnvironmentView`:
 * arched window, clickable bookshelf hotspot, windowsill streetlamp artifact, clickable ground paper note.
 */
@Composable
internal fun RoomHomeEnvironmentView(
    letter: RoomLetter?,
    onBookshelfTap: (() -> Unit)?,
    onPaperNoteTap: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val canvasW = maxWidth
        val canvasH = maxHeight

        // 1. Arched window (decorative) at (0.14, 0.22), 27% x 34%
        val winW = canvasW * 0.27f
        val winH = canvasH * 0.34f
        val winRadius = winW * 0.13f
        Canvas(
            modifier = Modifier
                .offset(x = canvasW * 0.14f - winW / 2, y = canvasH * 0.22f - winH / 2)
                .size(width = winW, height = winH),
        ) {
            val cr = CornerRadius(winRadius.toPx(), winRadius.toPx())
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF182133).copy(alpha = 0.25f), Color.Transparent),
                ),
                cornerRadius = cr,
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.05f),
                cornerRadius = cr,
                style = Stroke(width = 1.dp.toPx()),
            )
            // Cross mullions
            drawLine(
                color = Color.White.copy(alpha = 0.04f),
                start = Offset(size.width * 0.5f, 0f),
                end = Offset(size.width * 0.5f, size.height),
                strokeWidth = 1.dp.toPx(),
            )
            drawLine(
                color = Color.White.copy(alpha = 0.04f),
                start = Offset(0f, size.height * 0.5f),
                end = Offset(size.width, size.height * 0.5f),
                strokeWidth = 1.dp.toPx(),
            )
        }

        // 2. Windowsill rain-night streetlamp artifact (decorative) at (0.18, 0.42)
        Box(
            modifier = Modifier
                .offset(x = canvasW * 0.18f - 20.dp, y = canvasH * 0.42f - 20.dp)
                .size(40.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(KelinColor.accentWarm.copy(alpha = 0.22f), Color.Transparent),
                    ),
                    radius = size.minDimension * 0.5f,
                )
                val bodyW = 20.dp.toPx()
                val bodyH = 30.dp.toPx()
                drawRoundRect(
                    color = Color(0xFF1E273B).copy(alpha = 0.90f),
                    topLeft = Offset((size.width - bodyW) / 2f, (size.height - bodyH) / 2f),
                    size = Size(bodyW, bodyH),
                    cornerRadius = CornerRadius(4.dp.toPx()),
                )
                drawCircle(
                    color = KelinColor.accentWarm.copy(alpha = 0.9f),
                    radius = 5.dp.toPx(),
                    center = Offset(size.width / 2f, size.height / 2f - 2.dp.toPx()),
                )
                val baseW = 28.dp.toPx()
                drawRect(
                    color = Color(0xFF1A2030),
                    topLeft = Offset((size.width - baseW) / 2f, size.height - 4.dp.toPx()),
                    size = Size(baseW, 2.dp.toPx()),
                )
            }
        }

        // 3. Bookshelf clickable hotspot at (0.20, 0.78), width 31%
        val shelfW = (canvasW * 0.31f).coerceAtLeast(KelinSize.minimumTouchTarget)
        val shelfModifier = Modifier
            .offset(x = canvasW * 0.20f - shelfW / 2, y = canvasH * 0.78f - 26.dp)
            .width(shelfW)
            .sizeIn(minWidth = KelinSize.minimumTouchTarget, minHeight = KelinSize.minimumTouchTarget)
            .semantics { contentDescription = "打开记忆书架" }
            .then(
                if (onBookshelfTap != null) {
                    Modifier.clickable(role = Role.Button, onClick = onBookshelfTap)
                } else {
                    Modifier
                },
            )
            .testTag(RoomEnvironmentTags.HOME_BOOKSHELF)

        Column(
            modifier = shelfModifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Bottom,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                BookSpine(stripeColor = KelinColor.accentWarm, heightDp = 34)
                BookSpine(stripeColor = KelinColor.accent, heightDp = 38)
                BookSpine(stripeColor = KelinColor.accentCold, heightDp = 32, hasWarmDot = true)
                BookSpine(stripeColor = Color.White.copy(alpha = 0.20f), heightDp = 30, tiltDegrees = -6f)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color(0xFF1A2030)),
            )
        }

        // 4. Clickable ground paper note at (0.50, 0.82) when letter != null
        val visibleLetter = RoomHomeRules.visiblePaperNoteLetter(letter)
        if (visibleLetter != null) {
            Column(
                modifier = Modifier
                    .offset(x = canvasW * 0.50f - 54.dp, y = canvasH * 0.82f - 24.dp)
                    .width(108.dp)
                    .sizeIn(minWidth = KelinSize.minimumTouchTarget, minHeight = KelinSize.minimumTouchTarget)
                    .semantics { contentDescription = "展读地上字条：${visibleLetter.displayTitle}" }
                    .then(
                        if (onPaperNoteTap != null) {
                            Modifier.clickable(role = Role.Button, onClick = onPaperNoteTap)
                        } else {
                            Modifier
                        },
                    )
                    .testTag(RoomEnvironmentTags.HOME_PAPER_NOTE),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(contentAlignment = Alignment.TopEnd) {
                    Box(
                        modifier = Modifier
                            .rotate(-3f)
                            .size(width = 48.dp, height = 28.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFF1A202D))
                            .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(Modifier.fillMaxWidth(0.85f).height(1.5.dp).background(Color.White.copy(alpha = 0.16f)))
                            Box(Modifier.fillMaxWidth(0.65f).height(1.5.dp).background(Color.White.copy(alpha = 0.12f)))
                            Box(Modifier.fillMaxWidth(0.45f).height(1.5.dp).background(Color.White.copy(alpha = 0.10f)))
                        }
                    }
                    Box(
                        modifier = Modifier
                            .offset(x = 2.dp, y = (-2).dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(KelinColor.accentWarm),
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = visibleLetter.displayTitle,
                    color = KelinColor.textSecondary.copy(alpha = 0.70f),
                    fontSize = KelinTypography.label.size,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag(RoomCanvasTags.LETTER),
                )
            }
        }
    }
}

@Composable
private fun BookSpine(
    stripeColor: Color,
    heightDp: Int,
    hasWarmDot: Boolean = false,
    tiltDegrees: Float = 0f,
) {
    Box(
        modifier = Modifier
            .rotate(tiltDegrees)
            .size(width = 14.dp, height = heightDp.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(Color(0xFF1E273B)),
    ) {
        Box(
            modifier = Modifier
                .width(2.dp)
                .fillMaxSize()
                .background(stripeColor),
        )
        if (hasWarmDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 5.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(KelinColor.accentWarm),
            )
        }
    }
}

/**
 * `.away` environment matching iOS `RoomAwayEnvironmentView`:
 * night-sky arched window + ajar doorway + footprints + folded paper note card + recall/social actions.
 */
@Composable
internal fun RoomAwayEnvironmentView(
    spiritName: String,
    letter: RoomLetter?,
    isRecalling: Boolean,
    showsRecallButton: Boolean,
    onPaperNoteTap: () -> Unit,
    onRecallTap: () -> Unit,
    onGoSocialTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val atmosphereHeight = (maxHeight - 210.dp).coerceIn(220.dp, 360.dp)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = KelinLayout.standardContentWidth),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // 1. Upper atmosphere area
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(atmosphereHeight)
                    .padding(top = 4.dp),
            ) {
                // Left arched night-sky window + windowsill shelf
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .width(152.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 138.dp, height = 196.dp)
                            .clip(RoundedCornerShape(topStart = 69.dp, topEnd = 69.dp, bottomStart = 6.dp, bottomEnd = 6.dp))
                            .border(
                                1.dp,
                                Color.White.copy(alpha = 0.08f),
                                RoundedCornerShape(topStart = 69.dp, topEnd = 69.dp, bottomStart = 6.dp, bottomEnd = 6.dp),
                            ),
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(Color(0xFF131929), Color(0xFF0F1422), Color(0xFF181E2F)),
                                ),
                            )
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(KelinColor.accentCold.copy(alpha = 0.25f), Color.Transparent),
                                    center = Offset(size.width * 0.5f, size.height * 0.16f),
                                    radius = size.width * 0.65f,
                                ),
                            )
                            // Crescent moon
                            drawCircle(
                                color = Color(0xFFE6EDF8).copy(alpha = 0.85f),
                                radius = 9.dp.toPx(),
                                center = Offset(size.width * 0.68f, size.height * 0.26f),
                            )
                            drawCircle(
                                color = Color(0xFF121828),
                                radius = 8.dp.toPx(),
                                center = Offset(size.width * 0.72f, size.height * 0.24f),
                            )
                            // 4 stars
                            listOf(
                                Offset(0.28f, 0.28f),
                                Offset(0.45f, 0.18f),
                                Offset(0.32f, 0.44f),
                                Offset(0.76f, 0.46f),
                            ).forEach { pt ->
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.65f),
                                    radius = 1.6.dp.toPx(),
                                    center = Offset(size.width * pt.x, size.height * pt.y),
                                )
                            }
                            // Hills silhouette
                            val hill = Path().apply {
                                moveTo(0f, size.height)
                                lineTo(0f, size.height * 0.78f)
                                quadraticTo(size.width * 0.35f, size.height * 0.66f, size.width * 0.65f, size.height * 0.80f)
                                quadraticTo(size.width * 0.85f, size.height * 0.74f, size.width, size.height * 0.84f)
                                lineTo(size.width, size.height)
                                close()
                            }
                            drawPath(hill, color = Color(0xFF0D111C))
                        }
                    }

                    // Windowsill shelf with "旧铜烛芯" capsule
                    Row(
                        modifier = Modifier
                            .width(148.dp)
                            .height(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(KelinColor.surfaceSecondary.copy(alpha = 0.85f))
                            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "✦ 旧铜烛芯",
                            color = KelinColor.accentWarm,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(KelinColor.accentWarm),
                        )
                    }
                }

                // Right ajar doorway + light cone + breeze + "门扉微敞"
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(width = 148.dp, height = atmosphereHeight),
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // Angled light cone onto floor
                        val cone = Path().apply {
                            moveTo(size.width * 0.30f, size.height * 0.14f)
                            lineTo(size.width * 0.96f, size.height * 0.86f)
                            lineTo(size.width * 0.10f, size.height * 0.94f)
                            close()
                        }
                        drawPath(
                            path = cone,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    KelinColor.accent.copy(alpha = 0.20f),
                                    KelinColor.accentCold.copy(alpha = 0.09f),
                                    Color.Transparent,
                                ),
                            ),
                        )
                        // Breeze dashed curves + 3 motes
                        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                        val breeze = Path().apply {
                            moveTo(size.width * 0.85f, size.height * 0.28f)
                            quadraticTo(size.width * 0.45f, size.height * 0.40f, size.width * 0.16f, size.height * 0.56f)
                        }
                        drawPath(
                            breeze,
                            color = KelinColor.accentCold.copy(alpha = 0.35f),
                            style = Stroke(width = 1.2.dp.toPx(), pathEffect = dash, cap = StrokeCap.Round),
                        )
                        listOf(
                            Offset(0.72f, 0.34f),
                            Offset(0.48f, 0.48f),
                            Offset(0.28f, 0.62f),
                        ).forEach { pt ->
                            drawCircle(
                                color = KelinColor.primaryTint.copy(alpha = 0.65f),
                                radius = 2.dp.toPx(),
                                center = Offset(size.width * pt.x, size.height * pt.y),
                            )
                        }
                    }

                    // Door frame
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 6.dp)
                            .size(width = 114.dp, height = (atmosphereHeight - 30.dp).coerceAtLeast(160.dp))
                            .clip(RoundedCornerShape(topStart = 36.dp, topEnd = 6.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0xFF1B2133), Color(0xFF121624), Color(0xFF0D101A)),
                                ),
                            )
                            .border(
                                1.dp,
                                Color.White.copy(alpha = 0.08f),
                                RoundedCornerShape(topStart = 36.dp, topEnd = 6.dp, bottomStart = 4.dp, bottomEnd = 4.dp),
                            ),
                    ) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 10.dp, end = 8.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(KelinColor.backgroundBase.copy(alpha = 0.72f))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(Modifier.size(5.dp).clip(CircleShape).background(KelinColor.accent))
                            Text(
                                text = "门扉微敞",
                                color = KelinColor.textSecondary.copy(alpha = 0.70f),
                                fontSize = 10.sp,
                            )
                        }
                    }
                }

                // Bottom floor warmth + 4-step cat-paw footprints path
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(92.dp),
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawOval(
                            brush = Brush.radialGradient(
                                colors = listOf(KelinColor.accentSurface.copy(alpha = 0.42f), Color.Transparent),
                            ),
                            topLeft = Offset(size.width * 0.16f, size.height * 0.18f),
                            size = Size(140.dp.toPx(), 42.dp.toPx()),
                        )
                        val steps = listOf(
                            Triple(0.24f, 0.72f, 0.30f),
                            Triple(0.40f, 0.60f, 0.48f),
                            Triple(0.56f, 0.48f, 0.68f),
                            Triple(0.72f, 0.36f, 0.88f),
                        )
                        steps.forEachIndexed { idx, (fx, fy, alpha) ->
                            val color = when (idx) {
                                0 -> KelinColor.primaryTint.copy(alpha = alpha)
                                1, 2 -> KelinColor.accent.copy(alpha = alpha)
                                else -> KelinColor.accentCold.copy(alpha = alpha)
                            }
                            val cx = size.width * fx
                            val cy = size.height * fy
                            drawCircle(color = color, radius = 3.5.dp.toPx(), center = Offset(cx, cy))
                            drawCircle(color = color, radius = 1.6.dp.toPx(), center = Offset(cx - 4.dp.toPx(), cy - 4.dp.toPx()))
                            drawCircle(color = color, radius = 1.6.dp.toPx(), center = Offset(cx, cy - 5.dp.toPx()))
                            drawCircle(color = color, radius = 1.6.dp.toPx(), center = Offset(cx + 4.dp.toPx(), cy - 4.dp.toPx()))
                        }
                    }

                    Text(
                        text = "灵宿温存未散",
                        color = KelinColor.textSecondary.copy(alpha = 0.75f),
                        fontSize = 11.sp,
                        letterSpacing = 1.2.sp,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 24.dp, top = 8.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(KelinColor.surfaceSecondary.copy(alpha = 0.55f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // 2. Folded paper note card
            val cardShape = RoundedCornerShape(KelinRadius.standard)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .shadow(16.dp, cardShape, ambientColor = Color.Black.copy(alpha = 0.45f), spotColor = Color.Black.copy(alpha = 0.45f))
                    .clip(cardShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF1E2435).copy(alpha = 0.95f), Color(0xFF161A27).copy(alpha = 0.95f)),
                        ),
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.10f), cardShape)
                    .clickable(role = Role.Button, onClick = onPaperNoteTap)
                    .testTag(RoomEnvironmentTags.AWAY_NOTE_CARD),
            ) {
                // Folded top-right 20x20 corner
                Canvas(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(20.dp),
                ) {
                    val fold = Path().apply {
                        moveTo(0f, 0f)
                        lineTo(size.width, size.height)
                        lineTo(0f, size.height)
                        close()
                    }
                    drawPath(fold, color = KelinColor.accentSurface)
                    drawLine(
                        color = Color.White.copy(alpha = 0.20f),
                        start = Offset(0f, 0f),
                        end = Offset(size.width, size.height),
                        strokeWidth = 1.dp.toPx(),
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(KelinColor.accentWarm.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("✎", color = KelinColor.accentWarm, fontSize = 11.sp)
                            }
                            Text(
                                text = "${spiritName}留下的折叠字条",
                                color = KelinColor.textSecondary,
                                fontSize = KelinTypography.label.size,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        Text(
                            text = "刚刚留",
                            color = KelinColor.accentWarm.copy(alpha = 0.85f),
                            fontSize = 10.sp,
                        )
                    }

                    Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.06f)))

                    Text(
                        text = RoomHomeRules.awayCardBodyText(letter),
                        color = KelinColor.textPrimary.copy(alpha = 0.96f),
                        fontSize = KelinTypography.secondary.size,
                        lineHeight = 19.sp,
                        modifier = Modifier.testTag(RoomCanvasTags.LETTER),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(Modifier.size(4.dp).clip(CircleShape).background(KelinColor.accentCold))
                            Text(
                                text = "附着一缕微弱的心绪",
                                color = KelinColor.textSecondary.copy(alpha = 0.65f),
                                fontSize = 10.sp,
                            )
                        }
                        Text(
                            text = "轻触展读 >",
                            color = KelinColor.accent.copy(alpha = 0.75f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 3. Away action row
            if (isRecalling) {
                Row(
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(KelinColor.surfaceSecondary.copy(alpha = 0.75f))
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(KelinColor.accentWarm))
                    Text(
                        text = "呼唤已向朋友家传出，它正整理行囊准备动身…",
                        color = KelinColor.textSecondary,
                        fontSize = 11.sp,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (showsRecallButton) {
                    val recallShape = RoundedCornerShape(KelinRadius.small)
                    val recallBg = if (isRecalling) {
                        KelinColor.accentSurface.copy(alpha = 0.30f)
                    } else {
                        KelinColor.surfacePrimary.copy(alpha = 0.70f)
                    }
                    val recallBorder = if (isRecalling) {
                        KelinColor.accent.copy(alpha = 0.40f)
                    } else {
                        Color.White.copy(alpha = 0.10f)
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(recallShape)
                            .background(recallBg)
                            .border(1.dp, recallBorder, recallShape)
                            .then(
                                if (!isRecalling) Modifier.clickable(role = Role.Button, onClick = onRecallTap)
                                else Modifier,
                            )
                            .testTag(RoomEnvironmentTags.AWAY_RECALL_BUTTON),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (isRecalling) "呼唤已传出…" else "唤它回来",
                            color = if (isRecalling) KelinColor.textSecondary else KelinColor.textPrimary,
                            fontSize = KelinTypography.secondary.size,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }

                val socialShape = RoundedCornerShape(KelinRadius.small)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .shadow(10.dp, socialShape, ambientColor = KelinColor.accent.copy(alpha = 0.18f), spotColor = KelinColor.accent.copy(alpha = 0.18f))
                        .clip(socialShape)
                        .background(KelinColor.surfacePrimary.copy(alpha = 0.85f))
                        .border(1.dp, KelinColor.accent.copy(alpha = 0.40f), socialShape)
                        .clickable(role = Role.Button, onClick = onGoSocialTap)
                        .testTag(RoomEnvironmentTags.AWAY_SOCIAL_BUTTON),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("✦", color = KelinColor.accent, fontSize = 12.sp)
                    Text(
                        text = "去看行程",
                        color = KelinColor.textPrimary,
                        fontSize = KelinTypography.secondary.size,
                        fontWeight = FontWeight.Medium,
                    )
                    Box(Modifier.size(5.dp).clip(CircleShape).background(KelinColor.accentCold))
                }
            }
        }
    }
}

/**
 * `.study` and `.lost` environment matching iOS `RoomSceneStack.legacyEnvironment` + non-interactive `RoomLetterCard`.
 */
@Composable
internal fun RoomLegacyEnvironmentView(
    primaryState: SpiritStatus,
    letter: RoomLetter?,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val canvasW = maxWidth
        val canvasH = maxHeight

        // Bottom rounded pedestal: width 92%, height 18%, radius 24, at (0.5, 0.82)
        val baseW = canvasW * 0.92f
        val baseH = canvasH * 0.18f
        Box(
            modifier = Modifier
                .offset(x = (canvasW - baseW) / 2, y = canvasH * 0.82f - baseH / 2)
                .size(width = baseW, height = baseH)
                .clip(RoundedCornerShape(KelinRadius.large))
                .background(KelinColor.surfaceSecondary.copy(alpha = 0.55f)),
        )

        // Study book placeholder card at (0.22, 0.58), 22% x 8%, radius 14
        if (primaryState == SpiritStatus.STUDY) {
            val bookW = canvasW * 0.22f
            val bookH = (canvasH * 0.08f).coerceAtLeast(36.dp)
            Box(
                modifier = Modifier
                    .offset(x = canvasW * 0.22f - bookW / 2, y = canvasH * 0.58f - bookH / 2)
                    .size(width = bookW, height = bookH)
                    .clip(RoundedCornerShape(KelinRadius.small))
                    .background(KelinColor.accentSurface),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "书卷",
                    color = KelinColor.accent,
                    fontSize = KelinTypography.label.size,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        // Non-interactive RoomLetterCard at (0.34, 0.74), max width 42%
        val visibleLetter = RoomHomeRules.visiblePaperNoteLetter(letter)
        if (visibleLetter != null) {
            val cardMaxW = canvasW * 0.42f
            val shape = RoundedCornerShape(KelinRadius.small)
            Box(
                modifier = Modifier
                    .offset(x = canvasW * 0.34f - cardMaxW / 2, y = canvasH * 0.74f - 20.dp)
                    .widthIn(max = cardMaxW)
                    .clip(shape)
                    .background(KelinColor.surfacePrimary.copy(alpha = 0.92f))
                    .border(1.dp, KelinColor.borderSubtle, shape)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag(RoomCanvasTags.LETTER),
            ) {
                Text(
                    text = visibleLetter.displayTitle,
                    color = KelinColor.textPrimary,
                    fontSize = KelinTypography.secondary.size,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
