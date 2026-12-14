package com.kelin.app.feature.wizard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelin.app.core.error.AppError
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.domain.model.WizardBirthColumns
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.rules.WizardFormRules
import com.kelin.app.domain.rules.WizardResultBlock
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinConstrainedContentWidth
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography

object WizardResultTags {
    const val SCREEN: String = "wizard_result"
    const val BACK: String = "wizard_result_back"
    const val BLOCK_PREFIX: String = "wizard_result_block_"
}

/**
 * Result pages aligned 1:1 with iOS Peach, Ziwei, Divination, and Tarot result views.
 * Every displayed field comes strictly from server responses.
 */
@Composable
fun WizardResultScreen(
    kind: WizardKind,
    presented: WizardPresentedResult,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    readingLoading: Boolean = false,
    readingError: AppError? = null,
    onRetryReading: (() -> Unit)? = null,
) {
    val title = WizardHub.ENTRIES.first { it.kind == kind }.title
    val backTitle = if (kind == WizardKind.ZIWEI) "巫师" else "返回"
    val backgroundModifier = if (kind == WizardKind.PEACH) {
        Modifier.background(
            Brush.verticalGradient(
                colors = listOf(Color(0xFF171B28), KelinColor.backgroundBase, KelinColor.backgroundEdge),
            ),
        )
    } else {
        Modifier.background(KelinColor.backgroundBase)
    }

    KelinConstrainedContentWidth(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(backgroundModifier)
                .testTag(WizardResultTags.SCREEN),
        ) {
            WizardPageHeader(
                title = title,
                onBack = onBack,
                backTag = WizardResultTags.BACK,
                backTitle = backTitle,
            )

            when {
                readingLoading -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(
                            color = KelinColor.accent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(28.dp),
                        )
                        Text(
                            text = "正在读取解读…",
                            color = KelinColor.textSecondary,
                            fontSize = KelinTypography.secondary.size,
                        )
                    }
                }
                readingError != null -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val message = if (readingError == AppError.NotFound) {
                            "这条记录已不存在。"
                        } else {
                            ErrorCopy.app(readingError).message
                        }
                        Text(
                            text = message,
                            color = KelinColor.textSecondary,
                            fontSize = KelinTypography.body.size,
                            textAlign = TextAlign.Center,
                        )
                        onRetryReading?.let {
                            TextButton(onClick = it) { Text("重试读取解读", color = KelinColor.primaryTint) }
                        }
                    }
                }
                else -> Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = KelinSpacing.pageHorizontal)
                        .padding(top = 12.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    when (kind) {
                        WizardKind.PEACH -> WizardPeachResultBody(presented)
                        WizardKind.ZIWEI -> WizardZiweiResultBody(presented)
                        WizardKind.DIVINATION -> WizardDivinationResultBody(presented)
                        WizardKind.TAROT -> WizardTarotResultBody(presented)
                    }
                }
            }
        }
    }
}

@Composable
private fun WizardPeachResultBody(presented: WizardPresentedResult) {
    presented.pillars?.let { columns ->
        WizardPeachPillarCard(
            calendarLine = presented.calendarGenderLine.orEmpty(),
            columns = columns,
        )
    }

    val bars = listOf(
        listOf(KelinColor.accent, KelinColor.accent),
        listOf(KelinColor.accentCold, KelinColor.accent),
        listOf(Color(0xFFFF9BB2), KelinColor.accent),
        listOf(KelinColor.accentWarm, Color(0xFFC38404)),
        listOf(KelinColor.accentCold, KelinColor.accent),
    )
    presented.blocks.forEachIndexed { index, block ->
        WizardPeachReadingCard(
            block = block,
            barColors = bars[index % bars.size],
            tag = WizardResultTags.BLOCK_PREFIX + index,
        )
    }

    // Footer mark
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .alpha(0.5f),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(4.dp).clip(CircleShape).background(KelinColor.textSecondary))
        Text(
            text = "象数由心 · 幽微自现",
            color = KelinColor.textSecondary,
            fontSize = 11.sp,
            letterSpacing = 3.sp,
        )
        Box(modifier = Modifier.size(4.dp).clip(CircleShape).background(KelinColor.textSecondary))
    }
}

@Composable
private fun WizardPeachPillarCard(
    calendarLine: String,
    columns: WizardBirthColumns,
) {
    val items = listOf(
        Triple("年柱", columns.year, false),
        Triple("月柱", columns.month, false),
        Triple("日柱", columns.day, true),
        Triple("时柱", columns.hour, false),
    )
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(KelinColor.surfacePrimary)
            .border(1.dp, Color.White.copy(alpha = 0.08f), shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (calendarLine.isNotEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(KelinColor.accent))
                Text(
                    text = calendarLine,
                    color = KelinColor.textSecondary,
                    fontSize = 13.sp,
                    letterSpacing = 2.sp,
                    maxLines = 1,
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color.White.copy(alpha = 0.05f)),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items.forEach { (label, stem, highlighted) ->
                val colShape = RoundedCornerShape(12.dp)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(colShape)
                        .background(if (highlighted) KelinColor.accent.copy(alpha = 0.1f) else Color.White.copy(alpha = 0.02f))
                        .then(
                            if (highlighted) {
                                Modifier.border(1.dp, KelinColor.accent.copy(alpha = 0.2f), colShape)
                            } else {
                                Modifier
                            },
                        )
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = label,
                        color = if (highlighted) KelinColor.primaryTint else KelinColor.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = stem,
                        color = KelinColor.textPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun WizardPeachReadingCard(
    block: WizardResultBlock,
    barColors: List<Color>,
    tag: String,
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(KelinColor.surfacePrimary)
            .border(1.dp, Color.White.copy(alpha = 0.07f), shape)
            .padding(16.dp)
            .testTag(tag),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(16.dp)
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(barColors)),
            )
            Text(
                text = block.title,
                color = KelinColor.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.4.sp,
            )
        }
        Text(
            text = block.text,
            color = if (block.placeholder) KelinColor.textSecondary else Color(0xFFD8DEE9),
            fontSize = 15.sp,
            lineHeight = 23.sp,
        )
    }
}

@Composable
private fun WizardZiweiResultBody(presented: WizardPresentedResult) {
    presented.calendarGenderLine?.takeIf { it.isNotEmpty() }?.let { line ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(KelinColor.accent))
            Text(
                text = line,
                color = KelinColor.textSecondary,
                fontSize = 15.sp,
                letterSpacing = 0.4.sp,
            )
        }
    }

    presented.pillars?.let { columns ->
        val items = listOf(
            "年柱" to columns.year,
            "月柱" to columns.month,
            "日柱" to columns.day,
            "时柱" to columns.hour,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(KelinColor.surfacePrimary)
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items.forEach { (label, stem) ->
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(KelinColor.surfaceSecondary.copy(alpha = 0.4f))
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(label, color = KelinColor.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Text(stem, color = KelinColor.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp)
                }
            }
        }
    }

    presented.blocks.forEachIndexed { index, block ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(KelinColor.surfacePrimary)
                .padding(16.dp)
                .testTag(WizardResultTags.BLOCK_PREFIX + index),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = block.title,
                color = KelinColor.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = block.text,
                color = if (block.placeholder) KelinColor.textSecondary else Color(0xFFE5E0EC),
                fontSize = 15.sp,
                lineHeight = 23.sp,
            )
        }
    }

    // Sparkle divider
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .alpha(0.6f),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WizardSparkleIcon(color = KelinColor.accent.copy(alpha = 0.6f), size = 16.dp)
        Box(
            modifier = Modifier
                .width(64.dp)
                .height(1.dp)
                .background(Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFF474554), Color.Transparent))),
        )
        Box(modifier = Modifier.size(4.dp).clip(CircleShape).background(KelinColor.textSecondary))
        Box(
            modifier = Modifier
                .width(64.dp)
                .height(1.dp)
                .background(Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFF474554), Color.Transparent))),
        )
        WizardSparkleIcon(color = KelinColor.accent.copy(alpha = 0.6f), size = 16.dp)
    }

    Text(
        text = "结果已录入巫师档案 · 随时回溯",
        color = KelinColor.textSecondary,
        fontSize = 13.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun WizardDivinationResultBody(presented: WizardPresentedResult) {
    val verseBlock = presented.blocks.getOrNull(0)
    val answerBlock = presented.blocks.getOrNull(1)
    val hexagrams = if (presented.upper != null && presented.lower != null && presented.movingLine != null) {
        WizardDivinationHexagram.lines(presented.upper, presented.lower, presented.movingLine)
    } else {
        null
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(KelinColor.surfacePrimary)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        // Grade + Hexagrams
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            presented.gradeLine?.let { grade ->
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(KelinColor.accentSurface)
                        .border(1.dp, KelinColor.accentWarm.copy(alpha = 0.3f), CircleShape)
                        .padding(horizontal = 14.dp, vertical = 5.dp)
                        .testTag(WizardResultTags.BLOCK_PREFIX + "grade"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    WizardSparkleIcon(color = KelinColor.accentWarm, size = 12.dp)
                    Text(
                        text = "✦ $grade ✦",
                        color = if (presented.gradePlaceholder) KelinColor.textSecondary else KelinColor.accentWarm,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 2.sp,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WizardHexagramColumn(
                    lines = hexagrams?.first,
                    title = presented.primaryName.orEmpty(),
                    titleColor = if (presented.primaryPlaceholder) KelinColor.textSecondary else KelinColor.textPrimary,
                    tag = WizardResultTags.BLOCK_PREFIX + "primary",
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(KelinColor.surfaceSecondary.copy(alpha = 0.9f))
                            .border(1.dp, KelinColor.accentWarm.copy(alpha = 0.4f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("⇄", color = KelinColor.accentWarm, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }
                    presented.movingLineTitle?.let { moving ->
                        Text(
                            text = moving,
                            color = KelinColor.accentWarm,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.6.sp,
                        )
                    }
                }
                WizardHexagramColumn(
                    lines = hexagrams?.second,
                    title = presented.changedName.orEmpty(),
                    titleColor = KelinColor.textSecondary,
                    tag = WizardResultTags.BLOCK_PREFIX + "changed",
                )
            }
        }

        // Verse card
        verseBlock?.let { block ->
            val lines = block.text.split("\n")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF14121A).copy(alpha = 0.9f))
                    .border(1.dp, KelinColor.accent.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
                    .padding(16.dp)
                    .testTag(WizardResultTags.BLOCK_PREFIX + "0"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WizardSparkleIcon(color = KelinColor.accentWarm, size = 12.dp)
                    Text(
                        text = "【 签语 · 灵鉴 】",
                        color = KelinColor.accentWarm,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 2.sp,
                    )
                    WizardSparkleIcon(color = KelinColor.accentWarm, size = 12.dp)
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    lines.forEach { line ->
                        Text(
                            text = line,
                            color = if (block.placeholder) KelinColor.textSecondary else KelinColor.textPrimary,
                            fontSize = 14.sp,
                            lineHeight = 22.sp,
                            letterSpacing = if (block.placeholder) 0.sp else 2.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .width(48.dp)
                        .height(1.dp)
                        .clip(CircleShape)
                        .background(KelinColor.accent.copy(alpha = 0.2f)),
                )
            }
        }

        // Question card
        presented.question?.let { rawQuestion ->
            val display = WizardFormRules.displaySectionText(rawQuestion)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(KelinColor.surfaceSecondary)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "所问之意",
                    color = KelinColor.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.4.sp,
                )
                Text(
                    text = if (display.second) display.first else "「${display.first}」",
                    color = if (display.second) KelinColor.textSecondary else KelinColor.textPrimary,
                    fontSize = 15.sp,
                    lineHeight = 23.sp,
                )
            }
        }

        // Reading / Answer section
        answerBlock?.let { block ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(WizardResultTags.BLOCK_PREFIX + "1"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(14.dp)
                            .clip(CircleShape)
                            .background(KelinColor.accent),
                    )
                    Text(
                        text = "解答",
                        color = KelinColor.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.4.sp,
                    )
                }
                val summaryBanner = listOfNotNull(presented.primaryName, presented.movingLineTitle)
                    .filter { it.isNotEmpty() }
                    .joinToString(" · ")
                if (summaryBanner.isNotEmpty()) {
                    Text(
                        text = summaryBanner,
                        color = KelinColor.accentCold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.4.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF14121A).copy(alpha = 0.8f))
                            .padding(12.dp),
                    )
                }
                Text(
                    text = block.text,
                    color = if (block.placeholder) KelinColor.textSecondary else KelinColor.textPrimary,
                    fontSize = 15.sp,
                    lineHeight = 23.sp,
                )
            }
        }

        // Footer
        Text(
            text = "事从虚中见 · 意向静里求",
            color = KelinColor.textSecondary.copy(alpha = 0.4f),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 2.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
        )
    }
}

@Composable
private fun WizardHexagramColumn(
    lines: List<WizardYaoLine>?,
    title: String,
    titleColor: Color,
    tag: String,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.testTag(tag),
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(KelinColor.surfaceSecondary)
                .border(1.dp, KelinColor.accent.copy(alpha = 0.2f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (lines != null) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    lines.forEach { yao ->
                        val color = if (yao.isMoving) KelinColor.accentWarm else KelinColor.accentCold.copy(alpha = 0.7f)
                        if (yao.isYang) {
                            Box(
                                modifier = Modifier
                                    .width(36.dp)
                                    .height(3.dp)
                                    .clip(CircleShape)
                                    .background(color),
                            )
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(modifier = Modifier.width(16.dp).height(3.dp).clip(CircleShape).background(color))
                                Box(modifier = Modifier.width(16.dp).height(3.dp).clip(CircleShape).background(color))
                            }
                        }
                    }
                }
            }
        }
        Text(
            text = title,
            color = titleColor,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 2.sp,
        )
    }
}

@Composable
private fun WizardTarotResultBody(presented: WizardPresentedResult) {
    val tones = listOf(KelinColor.accentCold, KelinColor.accent, KelinColor.accentWarm)
    val fills = listOf(KelinColor.surfaceSecondary, KelinColor.accentSurface, KelinColor.surfaceSecondary)
    val positions = listOf("过去", "现在", "未来")

    // Spread summary card
    if (presented.tarotCards.isNotEmpty() || presented.cardLines.isNotEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(KelinColor.surfacePrimary)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(KelinColor.accent))
                Text(
                    text = "三牌时空阵 · 归元印证",
                    color = KelinColor.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.4.sp,
                )
            }
            Column {
                val count = maxOf(presented.tarotCards.size, presented.cardLines.size)
                for (index in 0 until count) {
                    val card = presented.tarotCards.getOrNull(index)
                    val tone = tones[index % tones.size]
                    val pillFill = fills[index % fills.size]
                    val pos = card?.positionTitle ?: positions.getOrElse(index) { "" }
                    val facing = card?.let { if (it.reversed) "逆位" else "正位" }.orEmpty()
                    val nameLabel = card?.let { "${it.name} · $facing" } ?: presented.cardLines.getOrElse(index) { "" }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp)
                            .testTag(WizardResultTags.BLOCK_PREFIX + "card_$index"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            if (pos.isNotEmpty()) {
                                Text(
                                    text = pos,
                                    color = tone,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(pillFill)
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                            Text(
                                text = nameLabel,
                                color = KelinColor.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (facing.isNotEmpty()) {
                            Text(
                                text = facing,
                                color = KelinColor.textSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                    if (index < count - 1) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(KelinColor.surfaceSecondary.copy(alpha = 0.6f)),
                        )
                    }
                }
            }
        }
    }

    // Question card
    presented.question?.takeIf { it.isNotEmpty() }?.let { question ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(KelinColor.surfacePrimary)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "所问之事",
                color = KelinColor.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = question,
                color = KelinColor.textPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 24.sp,
            )
        }
    }

    // 3 Reading cards
    presented.blocks.forEachIndexed { index, block ->
        val card = presented.tarotCards.getOrNull(index)
        val tone = tones[index % tones.size]
        val pillFill = fills[index % fills.size]
        val facing = card?.let { if (it.reversed) "逆位" else "正位" }.orEmpty()
        val cardTitle = card?.let { "${it.name} · $facing" } ?: block.title

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(KelinColor.surfacePrimary)
                .padding(18.dp)
                .testTag(WizardResultTags.BLOCK_PREFIX + index),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(pillFill)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(tone))
                        Text(
                            text = block.title,
                            color = tone,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Text(
                        text = cardTitle,
                        color = KelinColor.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (facing.isNotEmpty()) {
                    Text(
                        text = facing,
                        color = KelinColor.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(KelinColor.surfaceSecondary.copy(alpha = 0.6f)),
            )

            Text(
                text = block.text,
                color = if (block.placeholder) KelinColor.textSecondary else KelinColor.textPrimary,
                fontSize = 15.sp,
                lineHeight = 23.sp,
            )

            if (facing.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(KelinColor.surfaceSecondary.copy(alpha = 0.4f))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    WizardSparkleIcon(color = tone, size = 14.dp)
                    Text(
                        text = facing,
                        color = KelinColor.textSecondary,
                        fontSize = 13.sp,
                    )
                }
            }
        }
    }

    // Footer note
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .width(24.dp)
                .height(1.dp)
                .clip(CircleShape)
                .background(Color(0xFF474554).copy(alpha = 0.4f)),
        )
        Text(
            text = "卦随心转 · 象自意生",
            color = KelinColor.textSecondary.copy(alpha = 0.7f),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 2.sp,
        )
    }
}
