package com.kelin.app.feature.room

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelin.app.domain.model.RoomMoreMenuModel
import com.kelin.app.domain.rules.V3GateSurface
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinConstrainedContentWidth
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography

/**
 * Spirit-required gate matching iOS `V3SpiritRequiredView` for Craft & Ask tabs.
 */
@Composable
internal fun V3SpiritRequiredView(
    surface: V3GateSurface,
    onReturnToRoom: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pageTitle = when (surface) {
        V3GateSurface.CRAFT -> "传艺"
        V3GateSurface.ASK -> "问艺"
    }
    val headline = when (surface) {
        V3GateSurface.CRAFT -> "还传不了艺"
        V3GateSurface.ASK -> "还问不了艺"
    }
    val body = when (surface) {
        V3GateSurface.CRAFT -> "教它本事、攒传艺积分，都要等精灵先住进房间。"
        V3GateSurface.ASK -> "向别的精灵提问，需要你先有自己的伙伴。"
    }
    val headerHeight = when (surface) {
        V3GateSurface.CRAFT -> 48.dp
        V3GateSurface.ASK -> 56.dp
    }
    val headerFontSize = when (surface) {
        V3GateSurface.CRAFT -> 23.sp
        V3GateSurface.ASK -> 20.sp
    }

    KelinScreenBackground(modifier = modifier.testTag("v3_spirit_gate_${surface.name.lowercase()}")) {
        KelinConstrainedContentWidth {
            Column(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(headerHeight)
                        .padding(horizontal = KelinSpacing.pageHorizontal),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        text = pageTitle,
                        color = KelinColor.textPrimary,
                        fontSize = headerFontSize,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = KelinSpacing.pageHorizontal),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(KelinRadius.standard))
                            .background(KelinColor.accentSurface),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (surface == V3GateSurface.CRAFT) "✦" else "◈",
                            color = KelinColor.accent,
                            fontSize = 24.sp,
                        )
                    }
                    Spacer(modifier = Modifier.height(KelinSpacing.standard))
                    Text(
                        text = headline,
                        color = KelinColor.textPrimary,
                        fontSize = KelinTypography.cardTitle.size,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(KelinSpacing.small))
                    Text(
                        text = body,
                        color = KelinColor.textSecondary,
                        fontSize = KelinTypography.body.size,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(KelinSpacing.section))
                    Box(
                        modifier = Modifier
                            .heightIn(min = KelinSize.minimumTouchTarget)
                            .clip(RoundedCornerShape(KelinRadius.small))
                            .background(KelinColor.accentSurface)
                            .border(1.dp, KelinColor.accent.copy(alpha = 0.35f), RoundedCornerShape(KelinRadius.small))
                            .clickable(role = Role.Button, onClick = onReturnToRoom)
                            .padding(horizontal = KelinSpacing.section, vertical = KelinSpacing.compact),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "回房间",
                            color = KelinColor.primaryTint,
                            fontSize = KelinTypography.body.size,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

/** Temporary Own Spirit destination displaying live snapshot + `/spirits/me` facts. */
@Composable
internal fun RoomOwnSpiritScreen(
    model: RoomMoreMenuModel?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    RoomSubDestinationScaffold(
        title = "我的精灵",
        onBack = onBack,
        modifier = modifier,
    ) {
        if (model == null) {
            Text(
                text = "还没有精灵住进房间。",
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.body.size,
            )
        } else {
            val shape = RoundedCornerShape(KelinRadius.standard)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(KelinColor.surfacePrimary)
                    .border(1.dp, KelinColor.borderSubtle, shape)
                    .padding(KelinSpacing.standard),
                verticalArrangement = Arrangement.spacedBy(KelinSpacing.small),
            ) {
                Text(
                    text = model.spiritName,
                    color = KelinColor.textPrimary,
                    fontSize = KelinTypography.pageTitle.size,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "${model.stageTitle} · ${model.companionDayText}",
                    color = KelinColor.accent,
                    fontSize = KelinTypography.secondary.size,
                )
                Text(
                    text = "灵体邀请码：${model.inviteCode}",
                    color = KelinColor.textSecondary,
                    fontSize = KelinTypography.secondary.size,
                    fontFamily = FontFamily.Monospace,
                )
            }
            Spacer(modifier = Modifier.height(KelinSpacing.standard))
            Text(
                text = "精灵主页完整编辑功能仍在移植中，当前展示来自在线快照与 /spirits/me 的实时信息。",
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.secondary.size,
            )
        }
    }
}

/** Temporary Social / Footprints destination until full VisitCard + Friends screen is ported. */
@Composable
internal fun RoomSocialDestinationScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    RoomSubDestinationScaffold(
        title = "足迹与来访",
        onBack = onBack,
        modifier = modifier,
    ) {
        Text(
            text = "来访卡片与好友串门页（/visit-cards、/friends）尚未完成 1:1 页面移植，房间已保留实时入口。",
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.body.size,
        )
    }
}

/** Temporary Settings destination until full Settings screen is ported. */
@Composable
internal fun RoomSettingsDestinationScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    RoomSubDestinationScaffold(
        title = "设置",
        onBack = onBack,
        modifier = modifier,
    ) {
        Text(
            text = "播报与数据管理设置页尚未完成 1:1 页面移植。",
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.body.size,
        )
    }
}

@Composable
private fun RoomSubDestinationScaffold(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    KelinScreenBackground(modifier = modifier) {
        KelinConstrainedContentWidth {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = KelinSpacing.pageHorizontal, vertical = KelinSpacing.small),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = KelinSize.pageHeaderHeight),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
                ) {
                    Box(
                        modifier = Modifier
                            .heightIn(min = KelinSize.minimumTouchTarget)
                            .clip(RoundedCornerShape(KelinRadius.small))
                            .background(KelinColor.surfaceSecondary.copy(alpha = 0.7f))
                            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(KelinRadius.small))
                            .clickable(role = Role.Button, onClick = onBack)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("返回", color = KelinColor.textPrimary, fontSize = KelinTypography.secondary.size)
                    }
                    Text(
                        text = title,
                        color = KelinColor.textPrimary,
                        fontSize = KelinTypography.pageTitle.size,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(modifier = Modifier.height(KelinSpacing.standard))
                content()
            }
        }
    }
}
