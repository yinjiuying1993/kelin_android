package com.kelin.app.feature.wizard

import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.kelin.app.core.error.AppError
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.rules.WizardSubmitRules
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinConstrainedContentWidth
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography

object WizardWaitingTags {
    const val SCREEN: String = "wizard_waiting"
    const val LINE: String = "wizard_waiting_line"
    const val RETRY: String = "wizard_waiting_retry"
}

internal data class WizardWaitingCardCopy(
    val header: String,
    val title: String,
    val subtitle: String,
    val footer: String,
    val accent: Color,
    val rotation: Float,
    val isCenter: Boolean = false,
)

internal data class WizardWaitingCopy(
    val title: String,
    val statusActive: String,
    val mainMessage: String,
    val subMessage: String,
    val stageLeft: String,
    val stageCenter: String,
    val stageRight: String,
    val step1: String,
    val step2: String,
    val step3: String,
    val footerNote: String,
    val cards: List<WizardWaitingCardCopy>,
)

internal fun waitingCopyFor(kind: WizardKind): WizardWaitingCopy = when (kind) {
    WizardKind.PEACH -> WizardWaitingCopy(
        title = "桃花",
        statusActive = "星宿推行中 ✦",
        mainMessage = "干支相生，五行流转，四柱红线正溯源显化…",
        subMessage = "感受心念律动 · 缘相即刻现身",
        stageLeft = "年月 · 岁宿",
        stageCenter = "四柱演易",
        stageRight = "时柱 · 缘相",
        step1 = "生辰排盘",
        step2 = "四柱定局",
        step3 = "红线解意",
        footerNote = "全沉浸静谧解卦 · 无声伴随",
        cards = listOf(
            WizardWaitingCardCopy("年月·岁律", "岁律", "天元星盘", "五行象", KelinColor.accentCold, -9f),
            WizardWaitingCardCopy("命元", "命元", "乾坤衍道", "阴阳调和", KelinColor.accent, 0f, isCenter = true),
            WizardWaitingCardCopy("时柱·缘相", "宿缘", "红线溯源", "因缘聚", KelinColor.accentWarm, 9f),
        ),
    )
    WizardKind.ZIWEI -> WizardWaitingCopy(
        title = "紫微",
        statusActive = "斗数推演中 ✦",
        mainMessage = "紫微入命：十二宫星轨交织定盘",
        subMessage = "灵识正转化为主星三垣深度共鸣…",
        stageLeft = "星宿 · 罗布",
        stageCenter = "宫垣演易",
        stageRight = "命盘 · 昭示",
        step1 = "排布命盘",
        step2 = "十二宫位",
        step3 = "三段解意",
        footerNote = "全沉浸静谧推算 · 无声伴随",
        cards = listOf(
            WizardWaitingCardCopy("I · 垣宿", "天相", "印星 · 辅垣", "辅翼", KelinColor.accentCold, -9f),
            WizardWaitingCardCopy("主星 · 帝极", "紫微", "帝极星宗", "灵识交感", KelinColor.accent, 0f, isCenter = true),
            WizardWaitingCardCopy("II · 库垣", "天府", "库星 · 禄垣", "令库", KelinColor.accentWarm, 9f),
        ),
    )
    WizardKind.DIVINATION -> WizardWaitingCopy(
        title = "求签",
        statusActive = "灵数定卦中 ✦",
        mainMessage = "阴阳相摩，八卦相荡，爻变渐次凝形…",
        subMessage = "屏息凝神 · 卦辞即刻现身",
        stageLeft = "阴阳 · 本卦",
        stageCenter = "周易演数",
        stageRight = "交感 · 变卦",
        step1 = "灵数起卦",
        step2 = "六爻布定",
        step3 = "周易解卦",
        footerNote = "全沉浸静谧解卦 · 无声伴随",
        cards = listOf(
            WizardWaitingCardCopy("本卦", "象数演易", "阴阳初布", "六爻定", KelinColor.accentCold, -6f),
            WizardWaitingCardCopy("动爻", "爻变渐凝", "天道巡行", "命机定动", KelinColor.accent, 0f, isCenter = true),
            WizardWaitingCardCopy("变卦", "局相流转", "气数归藏", "变相成", KelinColor.accentWarm, 6f),
        ),
    )
    WizardKind.TAROT -> WizardWaitingCopy(
        title = "塔罗",
        statusActive = "感应抽牌中 ✦",
        mainMessage = "三象已定：根由、现境与未来指引",
        subMessage = "灵识正转化为深度牌意共鸣…",
        stageLeft = "过往 · 溯源",
        stageCenter = "时序演易",
        stageRight = "未来 · 昭示",
        step1 = "洗牌感应",
        step2 = "三牌抽定",
        step3 = "灵识撰意",
        footerNote = "全沉浸静谧解卦 · 无声伴随",
        cards = listOf(
            WizardWaitingCardCopy("I · 根由", "初因", "因果 · 既往", "溯初源", KelinColor.accentCold, -9f),
            WizardWaitingCardCopy("II · 现境", "局相", "时序演易", "灵识交感", KelinColor.accent, 0f, isCenter = true),
            WizardWaitingCardCopy("III · 指引", "启示", "运数 · 昭示", "昭明路", KelinColor.accentWarm, 9f),
        ),
    )
}

/**
 * Celestial waiting screen aligned 1:1 with iOS Peach/Ziwei/Divination/Tarot waiting views.
 * No back control. Retry appears only for replayable failures.
 */
@Composable
fun WizardWaitingScreen(
    kind: WizardKind,
    failure: AppError?,
    showsRetry: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val copy = waitingCopyFor(kind)
    val failureLine = if (failure != null) WizardSubmitRules.waitingLine(failure) else ""
    val statusPillText = failureLine.ifEmpty { copy.statusActive }

    val transition = rememberInfiniteTransition(label = "wizard_waiting")
    val outerOrbit by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(20_000, easing = LinearEasing)),
        label = "outer_orbit",
    )
    val innerOrbit by transition.animateFloat(
        initialValue = 0f,
        targetValue = -360f,
        animationSpec = infiniteRepeatable(tween(28_000, easing = LinearEasing)),
        label = "inner_orbit",
    )
    val sideBob by transition.animateFloat(
        initialValue = 6f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(4_200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "side_bob",
    )
    val centerBob by transition.animateFloat(
        initialValue = -4f,
        targetValue = -10f,
        animationSpec = infiniteRepeatable(tween(3_800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "center_bob",
    )
    val pulseScale by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(tween(1_200, easing = LinearEasing)),
        label = "pulse_scale",
    )
    val pulseAlpha by transition.animateFloat(
        initialValue = 0.8f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(1_200, easing = LinearEasing)),
        label = "pulse_alpha",
    )

    KelinConstrainedContentWidth(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(KelinColor.backgroundEdge)
                .padding(bottom = 24.dp)
                .testTag(WizardWaitingTags.SCREEN),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = copy.title,
                    color = KelinColor.textPrimary,
                    fontSize = KelinTypography.pageTitle.size,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                )
            }

            Spacer(modifier = Modifier.weight(0.6f))

            // Celestial astrolabe + 3 fanned cards
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp),
                contentAlignment = Alignment.Center,
            ) {
                WizardAstrolabeCanvas(
                    outerAngle = outerOrbit,
                    innerAngle = innerOrbit,
                    modifier = Modifier.size(280.dp),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy((-12).dp),
                ) {
                    copy.cards.forEachIndexed { index, card ->
                        WizardWaitingFanCard(
                            card = card,
                            yOffsetDp = if (card.isCenter) centerBob else sideBob,
                            kind = kind,
                            index = index,
                            modifier = Modifier.zIndex(if (card.isCenter) 2f else 1f),
                        )
                    }
                }
            }

            // Stage caption row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp, vertical = 12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = copy.stageLeft,
                    color = KelinColor.textSecondary.copy(alpha = 0.7f),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                Column(
                    modifier = Modifier.width(112.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = copy.stageCenter,
                        color = KelinColor.primaryTint,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                    )
                    Box(
                        modifier = Modifier
                            .width(32.dp)
                            .height(2.dp)
                            .clip(CircleShape)
                            .background(KelinColor.accent),
                    )
                }
                Text(
                    text = copy.stageRight,
                    color = KelinColor.textSecondary.copy(alpha = 0.7f),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.weight(0.5f))

            // Status block
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = KelinSpacing.pageHorizontal),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(KelinColor.accentSurface)
                        .border(1.dp, KelinColor.accent.copy(alpha = 0.2f), CircleShape)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (failure == null) {
                        Box(modifier = Modifier.size(8.dp), contentAlignment = Alignment.Center) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .graphicsLayer(scaleX = pulseScale, scaleY = pulseScale, alpha = pulseAlpha)
                                    .clip(CircleShape)
                                    .background(KelinColor.accent),
                            )
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(KelinColor.accent),
                            )
                        }
                    }
                    Text(
                        text = statusPillText,
                        color = KelinColor.primaryTint,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.8.sp,
                        modifier = Modifier.testTag(WizardWaitingTags.LINE),
                    )
                }

                Text(
                    text = copy.mainMessage,
                    color = KelinColor.textSecondary,
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center,
                    letterSpacing = 0.3.sp,
                    modifier = Modifier.padding(top = 12.dp),
                )

                if (failure == null) {
                    Text(
                        text = copy.subMessage,
                        color = KelinColor.textSecondary,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }

                if (showsRetry) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Box(
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(KelinColor.surfaceSecondary)
                            .border(1.dp, KelinColor.borderSubtle, RoundedCornerShape(14.dp))
                            .clickable(role = Role.Button, onClick = onRetry)
                            .padding(horizontal = 20.dp, vertical = 10.dp)
                            .testTag(WizardWaitingTags.RETRY),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "再试一次",
                            color = KelinColor.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(0.6f))

            // 3-step progress card
            WizardWaitingProgressCard(
                step1 = copy.step1,
                step2 = copy.step2,
                step3 = copy.step3,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = KelinSpacing.pageHorizontal),
            )

            Spacer(modifier = Modifier.weight(0.7f))

            // Footer note
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = KelinSpacing.pageHorizontal),
            ) {
                WizardLockIcon(color = KelinColor.textSecondary.copy(alpha = 0.8f), size = 12.dp)
                Text(
                    text = copy.footerNote,
                    color = KelinColor.textSecondary.copy(alpha = 0.8f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.4.sp,
                )
            }
        }
    }
}

@Composable
private fun WizardAstrolabeCanvas(
    outerAngle: Float,
    innerAngle: Float,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            KelinColor.accent.copy(alpha = 0.14f),
                            KelinColor.accentCold.copy(alpha = 0.06f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(rotationZ = outerAngle)
                .alpha(0.3f),
        ) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val rOuter = size.minDimension * 0.48f
            val rMid = size.minDimension * 0.44f
            drawCircle(
                color = KelinColor.accent.copy(alpha = 0.55f),
                radius = rOuter,
                center = center,
                style = Stroke(
                    width = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 12f)),
                ),
            )
            drawCircle(
                color = KelinColor.primaryTint.copy(alpha = 0.4f),
                radius = rMid,
                center = center,
                style = Stroke(width = 0.7.dp.toPx()),
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(rotationZ = innerAngle)
                .alpha(0.3f),
        ) {
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                color = KelinColor.accent.copy(alpha = 0.45f),
                radius = size.minDimension * 0.36f,
                center = center,
                style = Stroke(width = 0.8.dp.toPx()),
            )
            drawCircle(
                color = KelinColor.accentWarm.copy(alpha = 0.45f),
                radius = size.minDimension * 0.29f,
                center = center,
                style = Stroke(
                    width = 0.8.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 14f)),
                ),
            )
            drawCircle(
                color = KelinColor.accentCold.copy(alpha = 0.35f),
                radius = size.minDimension * 0.22f,
                center = center,
                style = Stroke(width = 0.6.dp.toPx()),
            )
        }
    }
}

@Composable
private fun WizardWaitingFanCard(
    card: WizardWaitingCardCopy,
    yOffsetDp: Float,
    kind: WizardKind,
    index: Int,
    modifier: Modifier = Modifier,
) {
    val width = if (card.isCenter) 108.dp else 98.dp
    val height = if (card.isCenter) 174.dp else 156.dp
    val shape = RoundedCornerShape(16.dp)

    Column(
        modifier = modifier
            .offset(y = yOffsetDp.dp)
            .graphicsLayer(
                rotationZ = card.rotation,
                scaleX = if (card.isCenter) 1.04f else 1f,
                scaleY = if (card.isCenter) 1.04f else 1f,
            )
            .width(width)
            .height(height)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        (if (card.isCenter) KelinColor.accentSurface else KelinColor.surfaceSecondary).copy(alpha = 0.95f),
                        KelinColor.surfacePrimary,
                        Color(0xFF171B28),
                    ),
                ),
            )
            .border(
                1.dp,
                if (card.isCenter) KelinColor.accent.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.10f),
                shape,
            )
            .padding(10.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = card.header,
                color = if (card.isCenter) KelinColor.primaryTint else card.accent.copy(alpha = 0.85f),
                fontSize = 9.sp,
                fontWeight = if (card.isCenter) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(card.accent),
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(if (card.isCenter) 40.dp else 32.dp)
                    .clip(CircleShape)
                    .background((if (card.isCenter) KelinColor.accentSurface else card.accent).copy(alpha = if (card.isCenter) 0.85f else 0.12f))
                    .border(1.dp, card.accent.copy(alpha = if (card.isCenter) 0.45f else 0.30f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (kind == WizardKind.DIVINATION && card.isCenter) {
                    Text("爻", color = card.accent, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                } else {
                    WizardSparkleIcon(color = card.accent, size = if (card.isCenter) 18.dp else 14.dp)
                }
            }
            Text(
                text = card.title,
                color = if (card.isCenter) Color.White else KelinColor.textPrimary,
                fontSize = if (card.isCenter) 15.sp else 13.sp,
                fontWeight = if (card.isCenter) FontWeight.Bold else FontWeight.SemiBold,
                letterSpacing = 1.5.sp,
                maxLines = 1,
            )
            Text(
                text = card.subtitle,
                color = if (card.isCenter) KelinColor.primaryTint.copy(alpha = 0.8f) else KelinColor.textSecondary.copy(alpha = 0.7f),
                fontSize = 10.sp,
                maxLines = 1,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (index == 2) {
                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(card.accent.copy(alpha = 0.8f)))
                Text(card.footer, color = card.accent.copy(alpha = 0.7f), fontSize = 9.sp)
            } else {
                Text(
                    text = card.footer,
                    color = if (card.isCenter) KelinColor.textSecondary else card.accent.copy(alpha = 0.7f),
                    fontSize = 9.sp,
                )
                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(card.accent))
            }
        }
    }
}

@Composable
private fun WizardWaitingProgressCard(
    step1: String,
    step2: String,
    step3: String,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(KelinRadius.standard)
    Box(
        modifier = modifier
            .clip(shape)
            .background(KelinColor.surfacePrimary.copy(alpha = 0.7f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), shape)
            .padding(KelinSpacing.standard),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 44.dp)
                .padding(top = 11.dp)
                .height(2.dp)
                .clip(CircleShape)
                .background(Color(0xFF35343C)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.5f)
                    .height(2.dp)
                    .background(Brush.horizontalGradient(listOf(KelinColor.success, KelinColor.accent))),
            )
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            WizardProgressStep(
                title = step1,
                status = "已具足",
                statusColor = KelinColor.success,
                state = 0,
                modifier = Modifier.weight(1f),
            )
            WizardProgressStep(
                title = step2,
                status = "推演中",
                statusColor = KelinColor.accent,
                state = 1,
                modifier = Modifier.weight(1f),
            )
            WizardProgressStep(
                title = step3,
                status = "待显化",
                statusColor = KelinColor.textSecondary.copy(alpha = 0.75f),
                state = 2,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun WizardProgressStep(
    title: String,
    status: String,
    statusColor: Color,
    state: Int,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(
                    when (state) {
                        0 -> KelinColor.success
                        1 -> KelinColor.accent
                        else -> Color(0xFF35343C)
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            when (state) {
                0 -> WizardCheckIcon(color = KelinColor.backgroundBase, size = 12.dp)
                1 -> Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(KelinColor.textPrimary))
                else -> Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(KelinColor.textSecondary.copy(alpha = 0.5f)))
            }
        }
        Text(
            text = title,
            color = if (state == 2) KelinColor.textSecondary.copy(alpha = 0.6f) else KelinColor.textPrimary,
            fontSize = 12.sp,
            fontWeight = if (state == 1) FontWeight.Medium else FontWeight.Normal,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            text = status,
            color = statusColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}
