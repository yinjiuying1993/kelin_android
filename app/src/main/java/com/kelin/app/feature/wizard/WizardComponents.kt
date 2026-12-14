package com.kelin.app.feature.wizard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography
import kotlin.math.cos
import kotlin.math.sin

data class WizardShichen(
    val id: String,
    val name: String,
    val branch: String,
    val timeRange: String,
    val poemNote: String,
    val hour: Int,
) {
    companion object {
        val all: List<WizardShichen> = listOf(
            WizardShichen("zi", "子时", "子", "23:00–01:00", "夜半三更", 23),
            WizardShichen("chou", "丑时", "丑", "01:00–03:00", "鸡鸣昧爽", 1),
            WizardShichen("yin", "寅时", "寅", "03:00–05:00", "平旦晨曦", 3),
            WizardShichen("mao", "卯时", "卯", "05:00–07:00", "日出破晓", 5),
            WizardShichen("chen", "辰时", "辰", "07:00–09:00", "食时早膳", 7),
            WizardShichen("si", "巳时", "巳", "09:00–11:00", "隅中日丽", 9),
            WizardShichen("wu", "午时", "午", "11:00–13:00", "日正中天", 11),
            WizardShichen("wei", "未时", "未", "13:00–15:00", "日昳过午", 13),
            WizardShichen("shen", "申时", "申", "15:00–17:00", "晡时晚照", 15),
            WizardShichen("you", "酉时", "酉", "17:00–19:00", "日入黄昏", 17),
            WizardShichen("xu", "戌时", "戌", "19:00–21:00", "黄昏掌灯", 19),
            WizardShichen("hai", "亥时", "亥", "21:00–23:00", "人定夜阑", 21),
        )

        val defaultSelection: WizardShichen = all[6]

        fun forHour(hour: Int?): WizardShichen? {
            if (hour == null || hour !in 0..23) return null
            return when (hour) {
                23, 0 -> all[0]
                1, 2 -> all[1]
                3, 4 -> all[2]
                5, 6 -> all[3]
                7, 8 -> all[4]
                9, 10 -> all[5]
                11, 12 -> all[6]
                13, 14 -> all[7]
                15, 16 -> all[8]
                17, 18 -> all[9]
                19, 20 -> all[10]
                21, 22 -> all[11]
                else -> null
            }
        }
    }
}

@Composable
internal fun WizardPageHeader(
    title: String,
    onBack: () -> Unit,
    backTag: String,
    backTitle: String = "返回",
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = KelinSize.pageHeaderHeight)
            .padding(horizontal = KelinSpacing.pageHorizontal, vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .clip(RoundedCornerShape(KelinRadius.small))
                .clickable(role = Role.Button, onClick = onBack)
                .padding(horizontal = 6.dp, vertical = 8.dp)
                .testTag(backTag),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "‹",
                color = KelinColor.textPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = backTitle,
                color = KelinColor.textPrimary,
                fontSize = KelinTypography.body.size,
            )
        }
        Text(
            text = title,
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.pageTitle.size,
            lineHeight = KelinTypography.pageTitle.lineHeight,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.5.sp,
            modifier = Modifier.align(Alignment.Center),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WizardShichenPickerSheet(
    initial: WizardShichen,
    onConfirm: (WizardShichen) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tempSelection by remember(initial) { mutableStateOf(initial) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = KelinColor.surfaceSecondary.copy(alpha = 0.98f),
        contentColor = KelinColor.textPrimary,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "取消",
                    color = KelinColor.textSecondary,
                    fontSize = KelinTypography.secondary.size,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(role = Role.Button, onClick = onDismiss)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "选择出生时辰",
                        color = KelinColor.textPrimary,
                        fontSize = KelinTypography.cardTitle.size,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "中国传统十二时辰制",
                        color = KelinColor.textSecondary,
                        fontSize = KelinTypography.label.size,
                    )
                }
                Text(
                    text = "确定",
                    color = KelinColor.accent,
                    fontSize = KelinTypography.secondary.size,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(role = Role.Button, onClick = {
                            onConfirm(tempSelection)
                            onDismiss()
                        })
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.06f)),
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                WizardShichen.all.forEach { item ->
                    val selected = tempSelection == item
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) KelinColor.accentSurface.copy(alpha = 0.8f) else Color.Transparent)
                            .then(
                                if (selected) {
                                    Modifier.border(
                                        1.dp,
                                        KelinColor.accent.copy(alpha = 0.4f),
                                        RoundedCornerShape(12.dp),
                                    )
                                } else {
                                    Modifier
                                },
                            )
                            .clickable(role = Role.Button, onClick = { tempSelection = item })
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (selected) KelinColor.accent.copy(alpha = 0.2f) else KelinColor.surfacePrimary,
                                )
                                .border(
                                    1.dp,
                                    if (selected) KelinColor.accent.copy(alpha = 0.4f) else Color.White.copy(alpha = 0.08f),
                                    RoundedCornerShape(8.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = item.branch,
                                color = if (selected) KelinColor.accent else KelinColor.textPrimary,
                                fontSize = KelinTypography.secondary.size,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = item.name,
                                color = KelinColor.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            )
                            Text(
                                text = "${item.timeRange} · ${item.poemNote}",
                                color = KelinColor.textSecondary,
                                fontSize = KelinTypography.label.size,
                            )
                        }
                        if (selected) {
                            WizardCheckIcon(color = KelinColor.accent, size = 15.dp)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
internal fun WizardMiniToggle(
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tint: Color = KelinColor.accent,
) {
    Box(
        modifier = Modifier
            .width(32.dp)
            .height(18.dp)
            .alpha(if (enabled) 1f else 0.35f)
            .clip(RoundedCornerShape(10.dp))
            .background(if (checked) tint else Color.White.copy(alpha = 0.12f))
            .clickable(enabled = enabled, role = Role.Switch, onClick = { onCheckedChange(!checked) })
            .padding(2.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .size(14.dp)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

@Composable
internal fun WizardEmptyArchive(
    message: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier.size(64.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                KelinColor.accent.copy(alpha = 0.22f),
                                KelinColor.accent.copy(alpha = 0.04f),
                            ),
                        ),
                    )
                    .border(1.dp, KelinColor.accent.copy(alpha = 0.28f), CircleShape),
            )
            Canvas(modifier = Modifier.size(28.dp)) {
                val stroke = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                drawRoundRect(
                    color = KelinColor.accentWarm,
                    topLeft = Offset(size.width * 0.16f, size.height * 0.18f),
                    size = Size(size.width * 0.68f, size.height * 0.64f),
                    cornerRadius = CornerRadius(size.width * 0.1f, size.width * 0.1f),
                    style = stroke,
                )
                drawLine(
                    color = KelinColor.accentWarm,
                    start = Offset(size.width * 0.32f, size.height * 0.42f),
                    end = Offset(size.width * 0.68f, size.height * 0.42f),
                    strokeWidth = 1.4.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = KelinColor.accentWarm,
                    start = Offset(size.width * 0.32f, size.height * 0.58f),
                    end = Offset(size.width * 0.54f, size.height * 0.58f),
                    strokeWidth = 1.4.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            WizardSparkleIcon(
                color = KelinColor.accentWarm.copy(alpha = 0.9f),
                size = 8.dp,
                modifier = Modifier.offset(x = 16.dp, y = (-16).dp),
            )
        }
        Text(
            text = message,
            color = KelinColor.textSecondary,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun WizardSparkleIcon(
    color: Color,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val midX = w / 2f
        val midY = h / 2f
        val arm = w * 0.16f
        val path = Path().apply {
            moveTo(midX, 0f)
            lineTo(midX + arm, midY - arm)
            lineTo(w, midY)
            lineTo(midX + arm, midY + arm)
            lineTo(midX, h)
            lineTo(midX - arm, midY + arm)
            lineTo(0f, midY)
            lineTo(midX - arm, midY - arm)
            close()
        }
        drawPath(path = path, color = color)
    }
}

@Composable
internal fun WizardLotusIcon(color: Color, size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val r = this.size.minDimension * 0.24f
        val stroke = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
        for (i in 0 until 6) {
            val angle = Math.toRadians(i * 60.0 - 90.0)
            val px = cx + (r * 0.9f * cos(angle)).toFloat()
            val py = cy + (r * 0.9f * sin(angle)).toFloat()
            drawCircle(color = color, radius = r * 0.72f, center = Offset(px, py), style = stroke)
        }
        drawCircle(color = color, radius = r * 0.32f, center = Offset(cx, cy))
    }
}

@Composable
internal fun WizardStarIcon(color: Color, size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val outer = this.size.minDimension * 0.44f
        val inner = outer * 0.44f
        val path = Path()
        for (i in 0 until 10) {
            val radius = if (i % 2 == 0) outer else inner
            val angle = Math.toRadians(i * 36.0 - 90.0)
            val x = cx + (radius * cos(angle)).toFloat()
            val y = cy + (radius * sin(angle)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(path = path, color = color)
    }
}

@Composable
internal fun WizardFramesIcon(color: Color, size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val stroke = Stroke(width = 1.8.dp.toPx(), join = StrokeJoin.Round)
        val w = this.size.width
        val h = this.size.height
        drawRoundRect(
            color = color.copy(alpha = 0.65f),
            topLeft = Offset(w * 0.14f, h * 0.14f),
            size = Size(w * 0.56f, h * 0.56f),
            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
            style = stroke,
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.30f, h * 0.30f),
            size = Size(w * 0.56f, h * 0.56f),
            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
            style = stroke,
        )
    }
}

@Composable
internal fun WizardCardsIcon(color: Color, size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val stroke = Stroke(width = 1.8.dp.toPx(), join = StrokeJoin.Round)
        val w = this.size.width
        val h = this.size.height
        drawRoundRect(
            color = color.copy(alpha = 0.65f),
            topLeft = Offset(w * 0.14f, h * 0.16f),
            size = Size(w * 0.48f, h * 0.66f),
            cornerRadius = CornerRadius(w * 0.1f, w * 0.1f),
            style = stroke,
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.38f, h * 0.18f),
            size = Size(w * 0.48f, h * 0.66f),
            cornerRadius = CornerRadius(w * 0.1f, w * 0.1f),
            style = stroke,
        )
    }
}

@Composable
internal fun WizardSunIcon(color: Color, size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val r = this.size.minDimension * 0.24f
        drawCircle(color = color, radius = r, center = Offset(cx, cy))
        val rayStart = r * 1.45f
        val rayEnd = this.size.minDimension * 0.46f
        for (i in 0 until 8) {
            val angle = Math.toRadians(i * 45.0)
            drawLine(
                color = color,
                start = Offset(cx + (rayStart * cos(angle)).toFloat(), cy + (rayStart * sin(angle)).toFloat()),
                end = Offset(cx + (rayEnd * cos(angle)).toFloat(), cy + (rayEnd * sin(angle)).toFloat()),
                strokeWidth = 1.4.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
internal fun WizardMoonIcon(color: Color, size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.58f, h * 0.14f)
            cubicTo(w * 0.30f, h * 0.16f, w * 0.14f, h * 0.40f, w * 0.20f, h * 0.64f)
            cubicTo(w * 0.26f, h * 0.86f, w * 0.54f, h * 0.94f, w * 0.78f, h * 0.76f)
            cubicTo(w * 0.54f, h * 0.78f, w * 0.38f, h * 0.58f, w * 0.44f, h * 0.36f)
            cubicTo(w * 0.47f, h * 0.26f, w * 0.52f, h * 0.19f, w * 0.58f, h * 0.14f)
            close()
        }
        drawPath(path = path, color = color)
    }
}

@Composable
internal fun WizardClockIcon(color: Color, size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val r = this.size.minDimension * 0.42f
        drawCircle(color = color, radius = r, center = Offset(cx, cy), style = Stroke(width = 1.4.dp.toPx()))
        drawLine(
            color = color,
            start = Offset(cx, cy),
            end = Offset(cx, cy - r * 0.55f),
            strokeWidth = 1.4.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(cx, cy),
            end = Offset(cx + r * 0.45f, cy + r * 0.2f),
            strokeWidth = 1.4.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

@Composable
internal fun WizardCheckIcon(color: Color, size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.18f, h * 0.52f)
            lineTo(w * 0.42f, h * 0.76f)
            lineTo(w * 0.84f, h * 0.26f)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
internal fun WizardLockIcon(color: Color, size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.2f, h * 0.46f),
            size = Size(w * 0.6f, h * 0.44f),
            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
        )
        drawArc(
            color = color,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.30f, h * 0.16f),
            size = Size(w * 0.40f, h * 0.48f),
            style = stroke,
        )
    }
}
