package com.kelin.app.feature.room

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelin.app.domain.model.RoomMoreMenuDestination
import com.kelin.app.domain.model.RoomMoreMenuModel
import com.kelin.app.domain.model.RoomMoreMenuRow
import com.kelin.app.domain.model.RoomMoreMenuTint
import com.kelin.app.domain.model.RoomUserIntent
import com.kelin.app.domain.rules.RoomMoreMenuRules
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

object RoomMoreMenuTags {
    const val SHEET = "room_more_menu"
    const val DISMISS = "room_more_dismiss"
    const val OWN_SPIRIT_CARD = "room_more_own_spirit"
    const val COPY_INVITE = "room_more_copy_invite"
    fun row(destination: String): String = "room_more_row_$destination"
}

/**
 * Right-side drawer overlay matching iOS `RoomMoreMenuSheet`.
 */
@Composable
fun RoomMoreMenuSheet(
    model: RoomMoreMenuModel,
    onIntent: (RoomUserIntent) -> Unit,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    onOpenOwnSpirit: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 80.dp.toPx() }
    var dragOffsetPx by remember(visible) { mutableFloatStateOf(0f) }
    var copiedInvite by remember(visible, model.inviteCode) { mutableStateOf(false) }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(220)),
        exit = fadeOut(animationSpec = tween(180)),
        modifier = modifier.fillMaxSize(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag(RoomMoreMenuTags.SHEET),
        ) {
            // Left scrim with "‹ 轻触收起" hint
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(KelinColor.backgroundEdge.copy(alpha = 0.65f))
                    .clickable(role = Role.Button) { onIntent(RoomUserIntent.DismissMoreMenu) }
                    .testTag(RoomMoreMenuTags.DISMISS),
            ) {
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "‹",
                        color = KelinColor.textSecondary.copy(alpha = 0.70f),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "轻触收起",
                        color = KelinColor.textSecondary.copy(alpha = 0.70f),
                        fontSize = 11.sp,
                    )
                }
            }

            // Right drawer (292 dp wide)
            AnimatedVisibility(
                visible = visible,
                enter = slideInHorizontally(
                    initialOffsetX = { it },
                    animationSpec = tween(durationMillis = 280),
                ),
                exit = slideOutHorizontally(
                    targetOffsetX = { it },
                    animationSpec = tween(durationMillis = 220),
                ),
                modifier = Modifier.align(Alignment.CenterEnd),
            ) {
                Box(
                    modifier = Modifier
                        .offset { IntOffset(dragOffsetPx.roundToInt().coerceAtLeast(0), 0) }
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures(
                                onDragEnd = {
                                    if (dragOffsetPx > dismissThresholdPx) {
                                        onIntent(RoomUserIntent.DismissMoreMenu)
                                    }
                                    dragOffsetPx = 0f
                                },
                                onDragCancel = { dragOffsetPx = 0f },
                                onHorizontalDrag = { _, dragAmount ->
                                    dragOffsetPx = (dragOffsetPx + dragAmount).coerceAtLeast(0f)
                                },
                            )
                        },
                ) {
                    // Outer drag handle (-8 dp)
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .offset(x = (-8).dp)
                            .size(width = 4.dp, height = 38.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.18f)),
                    )

                    Column(
                        modifier = Modifier
                            .width(RoomMoreMenuModel.DRAWER_WIDTH_DP.dp)
                            .fillMaxHeight()
                            .shadow(20.dp, ambientColor = Color.Black.copy(alpha = 0.45f), spotColor = Color.Black.copy(alpha = 0.45f))
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        KelinColor.surfaceSecondary.copy(alpha = 0.96f),
                                        KelinColor.backgroundBase.copy(alpha = 0.98f),
                                    ),
                                ),
                            )
                            .border(width = 1.dp, color = KelinColor.borderSubtle)
                            .padding(top = 56.dp, bottom = 36.dp, start = 20.dp, end = 20.dp),
                    ) {
                        // 1. Header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "房间名录",
                                    color = KelinColor.textSecondary,
                                    fontSize = KelinTypography.secondary.size,
                                )
                                Text(
                                    text = "更多",
                                    color = KelinColor.accent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(KelinColor.surfaceSecondary)
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(KelinSize.minimumTouchTarget)
                                    .clickable(role = Role.Button) { onIntent(RoomUserIntent.DismissMoreMenu) },
                                contentAlignment = Alignment.CenterEnd,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(KelinColor.surfacePrimary),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("✕", color = KelinColor.textSecondary, fontSize = 12.sp)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(KelinSpacing.standard))

                        // 2. Spirit Profile Card
                        val cardShape = RoundedCornerShape(KelinRadius.standard)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(cardShape)
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            KelinColor.accent.copy(alpha = 0.15f),
                                            KelinColor.accentSurface.copy(alpha = 0.40f),
                                        ),
                                    ),
                                )
                                .border(1.dp, KelinColor.accent.copy(alpha = 0.25f), cardShape)
                                .then(
                                    if (onOpenOwnSpirit != null) {
                                        Modifier.clickable(role = Role.Button) {
                                            onIntent(RoomUserIntent.DismissMoreMenu)
                                            onOpenOwnSpirit()
                                        }
                                    } else {
                                        Modifier
                                    },
                                )
                                .padding(12.dp)
                                .testTag(RoomMoreMenuTags.OWN_SPIRIT_CARD),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            DirectoryAvatar(avatarUrl = model.avatarUrl)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = model.spiritName,
                                    color = KelinColor.textPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = model.stageTitle,
                                    color = KelinColor.accent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            Text(
                                text = "›",
                                color = KelinColor.textSecondary,
                                fontSize = 18.sp,
                            )
                        }

                        Spacer(modifier = Modifier.height(KelinSpacing.standard))

                        // 3. 4 Navigation Rows
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            model.rows.forEach { row ->
                                MoreMenuRow(
                                    row = row,
                                    onClick = {
                                        onIntent(RoomUserIntent.DismissMoreMenu)
                                        onIntent(RoomMoreMenuRules.intentFor(row.destination))
                                    },
                                )
                            }
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        // 4. Footer: Invite Code + Version & Companion Days
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(Color.White.copy(alpha = 0.05f)),
                        )
                        Spacer(modifier = Modifier.height(KelinSpacing.compact))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(KelinRadius.small))
                                .background(KelinColor.backgroundBase)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    text = "灵体邀请码",
                                    color = KelinColor.textSecondary,
                                    fontSize = 11.sp,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = model.inviteCode,
                                    color = KelinColor.textPrimary,
                                    fontSize = 13.sp,
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 1.2.sp,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(KelinColor.surfaceSecondary)
                                    .clickable(role = Role.Button) {
                                        copyInviteCode(context, model.inviteCode)
                                        copiedInvite = true
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .testTag(RoomMoreMenuTags.COPY_INVITE),
                            ) {
                                Text(
                                    text = if (copiedInvite) "已复制" else "复制",
                                    color = KelinColor.accent,
                                    fontSize = KelinTypography.label.size,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(KelinSpacing.compact))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "版本 V0 · 寄灵",
                                color = KelinColor.textSecondary,
                                fontSize = 11.sp,
                            )
                            Text(
                                text = model.companionDayText,
                                color = KelinColor.textSecondary,
                                fontSize = 11.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DirectoryAvatar(avatarUrl: String?) {
    var bitmap by remember(avatarUrl) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(avatarUrl) {
        bitmap = null
        val url = avatarUrl?.trim()?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
            ?: return@LaunchedEffect
        bitmap = withContext(Dispatchers.IO) {
            runCatching {
                val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8_000
                    readTimeout = 8_000
                    instanceFollowRedirects = true
                }
                try {
                    if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                        connection.inputStream.use { stream ->
                            BitmapFactory.decodeStream(stream)?.asImageBitmap()
                        }
                    } else {
                        null
                    }
                } finally {
                    connection.disconnect()
                }
            }.getOrNull()
        }
    }

    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(shape)
            .background(KelinColor.surfacePrimary)
            .border(1.dp, KelinColor.accent.copy(alpha = 0.25f), shape),
        contentAlignment = Alignment.Center,
    ) {
        val loaded = bitmap
        if (loaded != null) {
            Image(
                bitmap = loaded,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            // Default spirit glyph: purple glow + twin eyes silhouette
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(KelinColor.accent.copy(alpha = 0.45f), Color.Transparent),
                    ),
                    radius = size.minDimension * 0.48f,
                )
                drawCircle(
                    color = KelinColor.accentSurface,
                    radius = size.minDimension * 0.28f,
                    center = Offset(size.width * 0.5f, size.height * 0.52f),
                )
                drawCircle(
                    color = KelinColor.primaryTint,
                    radius = 2.2.dp.toPx(),
                    center = Offset(size.width * 0.41f, size.height * 0.49f),
                )
                drawCircle(
                    color = KelinColor.primaryTint,
                    radius = 2.2.dp.toPx(),
                    center = Offset(size.width * 0.59f, size.height * 0.49f),
                )
            }
        }
    }
}

@Composable
private fun MoreMenuRow(
    row: RoomMoreMenuRow,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    val tintColor = when (row.tint) {
        RoomMoreMenuTint.ACCENT -> KelinColor.accent
        RoomMoreMenuTint.WARM -> KelinColor.accentWarm
        RoomMoreMenuTint.COLD -> KelinColor.accentCold
        RoomMoreMenuTint.SECONDARY -> KelinColor.textSecondary
    }
    val glyph = when (row.destination) {
        RoomMoreMenuDestination.MEMORY -> "✦"
        RoomMoreMenuDestination.MESSAGES -> "◌"
        RoomMoreMenuDestination.SOCIAL -> "◈"
        RoomMoreMenuDestination.SETTINGS -> "⚙"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = KelinSize.minimumTouchTarget)
            .clip(shape)
            .background(KelinColor.surfacePrimary)
            .border(1.dp, Color.White.copy(alpha = 0.05f), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(12.dp)
            .testTag(RoomMoreMenuTags.row(row.destination.name.lowercase())),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(tintColor.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = glyph, color = tintColor, fontSize = 14.sp)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = row.title,
                color = KelinColor.textPrimary,
                fontSize = KelinTypography.body.size,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = row.subtitle,
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.label.size,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (row.showsIndicator) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(KelinColor.accent),
            )
        }
    }
}

private fun copyInviteCode(context: Context, inviteCode: String) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    manager.setPrimaryClip(ClipData.newPlainText("invite_code", inviteCode))
}
