package com.kelin.app.feature.wizard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelin.app.core.error.AppError
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.rules.WizardCalendar
import com.kelin.app.domain.rules.WizardFormRules
import com.kelin.app.domain.rules.WizardGender
import com.kelin.app.domain.rules.WizardHistoryLine
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinConstrainedContentWidth
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography
import kotlinx.coroutines.flow.first
import kotlin.random.Random

object WizardFormTags {
    const val SCREEN: String = "wizard_form"
    const val BACK: String = "wizard_form_back"
    const val START: String = "wizard_form_start"
    const val HISTORY_EMPTY: String = "wizard_form_history_empty"
    const val HISTORY_ROW_PREFIX: String = "wizard_form_history_row_"
    const val HISTORY_END: String = "wizard_form_history_end"
    const val SHICHEN_TRIGGER: String = "wizard_form_shichen"
    const val RANDOMIZE_NUMBERS: String = "wizard_form_randomize"
}

/**
 * Entry form + history archive aligned 1:1 with iOS WizardBirthChartFormView,
 * WizardDivinationView, and WizardTarotView.
 */
@Composable
fun WizardEntryFormScreen(
    kind: WizardKind,
    birth: WizardBirthForm,
    divination: WizardDivinationForm,
    tarot: WizardTarotForm,
    historyLines: List<WizardHistoryLine> = emptyList(),
    historyEmpty: String? = WizardFormRules.EMPTY_HISTORY,
    onBack: () -> Unit,
    onStart: () -> Unit,
    onOpenHistory: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
    historyLoading: Boolean = false,
    historyError: AppError? = null,
    historyCursor: String? = null,
    onLoadMore: (() -> Unit)? = null,
    onRetryHistory: (() -> Unit)? = null,
    submissionReady: Boolean = true,
    recoverSubmission: Boolean = false,
    submissionMessage: String? = null,
    onReloadSubmission: (() -> Unit)? = null,
    onStopRetrying: (() -> Unit)? = null,
) {
    val title = WizardHub.ENTRIES.first { it.kind == kind }.title
    val canStart = when (kind) {
        WizardKind.PEACH, WizardKind.ZIWEI -> birth.canStart(inFlight = false)
        WizardKind.DIVINATION -> divination.canStart(inFlight = false)
        WizardKind.TAROT -> tarot.canStart(inFlight = false)
    }
    val startEnabled = submissionReady && (recoverSubmission || canStart)
    val startLabel = if (recoverSubmission) "继续上次求测" else startTitle(kind)
    val listState = rememberLazyListState()
    val loadMore by rememberUpdatedState(onLoadMore)
    var showShichenSheet by remember(kind) { mutableStateOf(false) }

    LaunchedEffect(kind, listState, historyCursor, historyLoading, historyError) {
        if (historyCursor != null && !historyLoading && historyError == null) {
            snapshotFlow {
                listState.layoutInfo.visibleItemsInfo.any { it.key == WizardFormTags.HISTORY_END }
            }.first { it }
            loadMore?.invoke()
        }
    }

    if (showShichenSheet && (kind == WizardKind.PEACH || kind == WizardKind.ZIWEI)) {
        WizardShichenPickerSheet(
            initial = WizardShichen.forHour(birth.hour) ?: WizardShichen.defaultSelection,
            onConfirm = { picked -> birth.hour = picked.hour },
            onDismiss = { showShichenSheet = false },
        )
    }

    KelinConstrainedContentWidth(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(KelinColor.backgroundBase)
                .testTag(WizardFormTags.SCREEN),
        ) {
            WizardPageHeader(
                title = title,
                onBack = onBack,
                backTag = WizardFormTags.BACK,
            )
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                state = listState,
                contentPadding = PaddingValues(
                    start = KelinSpacing.pageHorizontal,
                    end = KelinSpacing.pageHorizontal,
                    top = if (kind == WizardKind.PEACH || kind == WizardKind.ZIWEI) 12.dp else 16.dp,
                    bottom = 32.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(if (kind == WizardKind.DIVINATION) 24.dp else 20.dp),
            ) {
                if (kind == WizardKind.TAROT) {
                    item("tarot_intro") {
                        WizardTarotIntroCard()
                    }
                }

                item("fields") {
                    when (kind) {
                        WizardKind.PEACH, WizardKind.ZIWEI -> WizardBirthChartCard(
                            form = birth,
                            onOpenShichen = { showShichenSheet = true },
                        )
                        WizardKind.DIVINATION -> WizardDivinationCard(
                            form = divination,
                            startTitle = startLabel,
                            startEnabled = startEnabled,
                            onStart = onStart,
                            submissionMessage = submissionMessage,
                            onReloadSubmission = onReloadSubmission,
                            onStopRetrying = onStopRetrying,
                        )
                        WizardKind.TAROT -> WizardTarotQuestionCard(form = tarot)
                    }
                }

                if (kind != WizardKind.DIVINATION) {
                    item("start") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            WizardSubmissionNotice(
                                message = submissionMessage,
                                onReload = onReloadSubmission,
                                onStopRetrying = onStopRetrying,
                            )
                            WizardGradientStartButton(
                                kind = kind,
                                title = startLabel,
                                enabled = startEnabled,
                                onClick = onStart,
                            )
                        }
                    }
                }

                item("history_header") {
                    WizardHistorySectionHeader(
                        kind = kind,
                        count = historyLines.size,
                    )
                }

                itemsIndexed(historyLines) { index, line ->
                    when (kind) {
                        WizardKind.PEACH -> WizardPeachArchiveCard(
                            line = line,
                            index = index,
                            gender = birth.gender ?: WizardGender.FEMALE,
                            onClick = { onOpenHistory(index) },
                        )
                        WizardKind.ZIWEI -> WizardZiweiArchiveCard(
                            line = line,
                            index = index,
                            gender = birth.gender ?: WizardGender.MALE,
                            onClick = { onOpenHistory(index) },
                        )
                        WizardKind.DIVINATION -> WizardDivinationArchiveCard(
                            line = line,
                            index = index,
                            onClick = { onOpenHistory(index) },
                        )
                        WizardKind.TAROT -> WizardTarotArchiveCard(
                            line = line,
                            index = index,
                            onClick = { onOpenHistory(index) },
                        )
                    }
                }

                item(WizardFormTags.HISTORY_END) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        when {
                            historyLoading -> Text(
                                text = "正在读取记录…",
                                color = KelinColor.textSecondary,
                                fontSize = KelinTypography.secondary.size,
                                modifier = Modifier.padding(vertical = 12.dp),
                            )
                            historyError != null -> {
                                Text(
                                    text = ErrorCopy.app(historyError).message,
                                    color = KelinColor.textSecondary,
                                    fontSize = KelinTypography.secondary.size,
                                )
                                onRetryHistory?.let {
                                    TextButton(onClick = it) { Text("重试读取记录") }
                                }
                            }
                            historyLines.isEmpty() && historyEmpty != null -> WizardEmptyArchive(
                                message = historyEmpty,
                                modifier = Modifier.testTag(WizardFormTags.HISTORY_EMPTY),
                            )
                            historyCursor != null && onLoadMore != null -> TextButton(onClick = onLoadMore) {
                                Text("加载更多记录", color = KelinColor.primaryTint)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WizardSubmissionNotice(
    message: String?,
    onReload: (() -> Unit)?,
    onStopRetrying: (() -> Unit)?,
) {
    if (message == null && onReload == null && onStopRetrying == null) return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(KelinColor.surfacePrimary)
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        message?.let {
            Text(
                text = it,
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.secondary.size,
                lineHeight = KelinTypography.secondary.lineHeight,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            onReload?.let { TextButton(onClick = it) { Text("重试读取上次请求", color = KelinColor.primaryTint) } }
            onStopRetrying?.let { TextButton(onClick = it) { Text("不再重试上次请求", color = KelinColor.textSecondary) } }
        }
    }
}

@Composable
private fun WizardBirthChartCard(
    form: WizardBirthForm,
    onOpenShichen: () -> Unit,
) {
    val year = WizardFormRules.parsedYear(form.yearText)
    val month = WizardFormRules.parsedMonth(form.monthText)
    val isLunar = WizardFormRules.showsLeapSwitch(form.calendar)
    val leapEnabled = WizardFormRules.leapSwitchEnabled(form.calendar, year, month)
    val shichen = WizardShichen.forHour(form.hour)
    val hourDisplay = when {
        shichen != null -> "${shichen.name} (${shichen.timeRange})"
        form.hour != null -> WizardFormRules.hourLabel(form.hour).orEmpty()
        else -> "请选择时辰"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(KelinColor.surfaceSecondary.copy(alpha = 0.9f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // 历法基准
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "历法基准",
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.label.size,
                letterSpacing = 0.5.sp,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(KelinColor.surfacePrimary.copy(alpha = 0.9f))
                    .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                WizardCalendarSegment(
                    title = "阳历",
                    selected = form.calendar == WizardCalendar.SOLAR,
                    isSolar = true,
                    onClick = {
                        form.calendar = WizardCalendar.SOLAR
                        form.leapRequested = false
                    },
                    modifier = Modifier.weight(1f),
                )
                WizardCalendarSegment(
                    title = "阴历",
                    selected = form.calendar == WizardCalendar.LUNAR,
                    isSolar = false,
                    onClick = { form.calendar = WizardCalendar.LUNAR },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // 出生日期 + 闰月
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "出生日期",
                    color = KelinColor.textSecondary,
                    fontSize = KelinTypography.label.size,
                    letterSpacing = 0.5.sp,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.alpha(if (isLunar) 1f else 0.35f),
                ) {
                    Text(
                        text = "闰月",
                        color = if (leapEnabled) KelinColor.textSecondary else KelinColor.textSecondary.copy(alpha = 0.55f),
                        fontSize = KelinTypography.label.size,
                    )
                    WizardMiniToggle(
                        checked = form.leapRequested && leapEnabled,
                        enabled = leapEnabled,
                        onCheckedChange = { if (leapEnabled) form.leapRequested = it },
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                WizardBirthDateBox(
                    title = "年份",
                    value = form.yearText,
                    unit = "年",
                    onValueChange = { form.yearText = it.filter(Char::isDigit).take(4) },
                    modifier = Modifier.weight(1f),
                )
                WizardBirthDateBox(
                    title = "月份",
                    value = form.monthText,
                    unit = "月",
                    onValueChange = { form.monthText = it.filter(Char::isDigit).take(2) },
                    modifier = Modifier.weight(1f),
                )
                WizardBirthDateBox(
                    title = "日期",
                    value = form.dayText,
                    unit = "日",
                    onValueChange = { form.dayText = it.filter(Char::isDigit).take(2) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // 出生时辰 + 缘主性别
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(KelinColor.surfacePrimary.copy(alpha = 0.9f))
                    .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button, onClick = onOpenShichen)
                    .padding(horizontal = 12.dp, vertical = 9.dp)
                    .testTag(WizardFormTags.SHICHEN_TRIGGER),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "出生时辰",
                    color = KelinColor.textSecondary,
                    fontSize = KelinTypography.label.size,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = hourDisplay,
                        color = if (form.hour != null) KelinColor.textPrimary else KelinColor.textSecondary,
                        fontSize = KelinTypography.secondary.size,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "⇅",
                        color = KelinColor.textSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(KelinColor.surfacePrimary.copy(alpha = 0.9f))
                    .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "缘主性别",
                    color = KelinColor.textSecondary,
                    fontSize = KelinTypography.label.size,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(KelinColor.surfaceSecondary.copy(alpha = 0.7f))
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    WizardGenderPill(
                        title = "男",
                        selected = form.gender == WizardGender.MALE,
                        onClick = { form.gender = WizardGender.MALE },
                        modifier = Modifier.weight(1f),
                    )
                    WizardGenderPill(
                        title = "女",
                        selected = form.gender == WizardGender.FEMALE,
                        onClick = { form.gender = WizardGender.FEMALE },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun WizardCalendarSegment(
    title: String,
    selected: Boolean,
    isSolar: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) KelinColor.accent else Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val fg = if (selected) Color.White else KelinColor.textSecondary
        if (isSolar) {
            WizardSunIcon(color = fg, size = 14.dp)
        } else {
            WizardMoonIcon(color = fg, size = 14.dp)
        }
        Text(
            text = title,
            color = fg,
            fontSize = KelinTypography.secondary.size,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
private fun WizardBirthDateBox(
    title: String,
    value: String,
    unit: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(KelinColor.surfacePrimary.copy(alpha = 0.9f))
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = title,
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.label.size,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                textStyle = TextStyle(
                    color = KelinColor.textPrimary,
                    fontSize = KelinTypography.pageTitle.size,
                    fontWeight = FontWeight.Medium,
                ),
                cursorBrush = SolidColor(KelinColor.accent),
                modifier = Modifier.weight(1f),
            )
            Text(
                text = unit,
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.label.size,
            )
        }
    }
}

@Composable
private fun WizardGenderPill(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(28.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) KelinColor.accent else Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = title,
            color = if (selected) Color.White else KelinColor.textSecondary,
            fontSize = KelinTypography.label.size,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
private fun WizardDivinationCard(
    form: WizardDivinationForm,
    startTitle: String,
    startEnabled: Boolean,
    onStart: () -> Unit,
    submissionMessage: String?,
    onReloadSubmission: (() -> Unit)?,
    onStopRetrying: (() -> Unit)?,
) {
    val shape = RoundedCornerShape(20.dp)
    var questionFocused by remember { mutableStateOf(false) }
    val danger = WizardFormRules.questionCounterIsDanger(form.question)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF161A28), Color(0xFF141724), Color(0xFF12141F)),
                ),
            )
            .border(1.dp, Color.White.copy(alpha = 0.08f), shape)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // 感应灵数（1 - 999） + 随缘定数
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    WizardSparkleIcon(color = Color(0xFFE59866), size = 12.dp)
                    Text(
                        text = "感应灵数（1 - 999）",
                        color = KelinColor.textPrimary.copy(alpha = 0.8f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.5.sp,
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(KelinColor.accent.copy(alpha = 0.15f))
                        .border(1.dp, KelinColor.accent.copy(alpha = 0.30f), CircleShape)
                        .clickable(role = Role.Button) {
                            form.setFirst(Random.nextInt(1, 1000).toString())
                            form.setSecond(Random.nextInt(1, 1000).toString())
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .testTag(WizardFormTags.RANDOMIZE_NUMBERS),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "✦",
                        color = KelinColor.primaryTint,
                        fontSize = 11.sp,
                    )
                    Text(
                        text = "随缘定数",
                        color = KelinColor.primaryTint,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.5.sp,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                WizardNumberBox(
                    label = "上卦",
                    value = form.firstText,
                    onValueChange = form::setFirst,
                    modifier = Modifier.weight(1f),
                )
                WizardNumberBox(
                    label = "下卦",
                    value = form.secondText,
                    onValueChange = form::setSecond,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // 所占何事
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(KelinColor.accent),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "?",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = "所占何事",
                        color = KelinColor.textPrimary.copy(alpha = 0.8f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.5.sp,
                    )
                }
                Text(
                    text = "心诚则灵 · 一问一卜",
                    color = KelinColor.textSecondary.copy(alpha = 0.65f),
                    fontSize = 11.sp,
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(KelinColor.backgroundBase.copy(alpha = 0.9f))
                    .border(
                        width = if (questionFocused) 1.5.dp else 1.dp,
                        color = if (questionFocused) KelinColor.accent.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(12.dp),
                    )
                    .padding(14.dp),
            ) {
                Box(modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp)) {
                    if (form.question.isBlank()) {
                        Text(
                            text = WizardFormRules.QUESTION_PLACEHOLDER,
                            color = KelinColor.textSecondary.copy(alpha = 0.5f),
                            fontSize = 15.sp,
                        )
                    }
                    BasicTextField(
                        value = form.question,
                        onValueChange = { form.question = it },
                        textStyle = TextStyle(
                            color = KelinColor.textPrimary,
                            fontSize = 15.sp,
                            lineHeight = 21.sp,
                        ),
                        cursorBrush = SolidColor(KelinColor.accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 72.dp)
                            .onFocusChanged { questionFocused = it.isFocused },
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color.White.copy(alpha = 0.04f)),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(4.dp)
                                .clip(CircleShape)
                                .background(KelinColor.success),
                        )
                        Text(
                            text = "专注意念即可感应",
                            color = KelinColor.textSecondary.copy(alpha = 0.55f),
                            fontSize = 11.sp,
                        )
                    }
                    Text(
                        text = WizardFormRules.questionCounter(form.question),
                        color = if (danger) KelinColor.danger else KelinColor.textSecondary.copy(alpha = 0.65f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
        }

        WizardSubmissionNotice(
            message = submissionMessage,
            onReload = onReloadSubmission,
            onStopRetrying = onStopRetrying,
        )

        WizardGradientStartButton(
            kind = WizardKind.DIVINATION,
            title = startTitle,
            enabled = startEnabled,
            onClick = onStart,
        )
    }
}

@Composable
private fun WizardNumberBox(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier = modifier
            .height(60.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(KelinColor.backgroundBase.copy(alpha = 0.9f))
            .border(
                width = if (focused) 1.5.dp else 1.dp,
                color = if (focused) KelinColor.accent.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.08f),
                shape = RoundedCornerShape(12.dp),
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            color = if (focused) KelinColor.accent.copy(alpha = 0.7f) else KelinColor.textSecondary.copy(alpha = 0.5f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
        )
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            textStyle = TextStyle(
                color = if (focused) KelinColor.primaryTint else KelinColor.textPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            ),
            cursorBrush = SolidColor(KelinColor.accent),
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { focused = it.isFocused },
        )
    }
}

@Composable
private fun WizardTarotIntroCard() {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color(0xFF141824).copy(alpha = 0.9f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), shape)
            .padding(16.dp),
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
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(KelinColor.accent.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "✦",
                        color = KelinColor.accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Text(
                    text = "三阵秘析 · 问一事",
                    color = KelinColor.accentCold,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.2.sp,
                )
            }
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(KelinColor.accentWarm.copy(alpha = 0.10f))
                    .border(1.dp, KelinColor.accentWarm.copy(alpha = 0.25f), CircleShape)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(KelinColor.accentWarm),
                )
                Text(
                    text = "大阿卡纳",
                    color = KelinColor.accentWarm,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "三张牌 · 过去 · 现在 · 预示",
                color = KelinColor.textPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.3.sp,
            )
            Text(
                text = "静心澄念，凝视心之所惑。牌阵以微言引机锋，映照万象之因果。",
                color = KelinColor.textSecondary,
                fontSize = 13.sp,
                lineHeight = 19.sp,
            )
        }
    }
}

@Composable
private fun WizardTarotQuestionCard(form: WizardTarotForm) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(20.dp)
    val danger = WizardFormRules.questionCounterIsDanger(form.question)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color(0xFF141824).copy(alpha = 0.9f))
            .border(
                width = if (focused) 1.5.dp else 1.dp,
                color = if (focused) KelinColor.accent.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.08f),
                shape = shape,
            )
            .padding(16.dp),
    ) {
        Box(modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp)) {
            if (form.question.trim().isEmpty()) {
                Text(
                    text = "${WizardFormRules.QUESTION_PLACEHOLDER}，如：最近事业抉择、或感情发展...",
                    color = KelinColor.textSecondary.copy(alpha = 0.5f),
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                )
            }
            BasicTextField(
                value = form.question,
                onValueChange = { form.question = it },
                textStyle = TextStyle(
                    color = KelinColor.textPrimary,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                ),
                cursorBrush = SolidColor(KelinColor.accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 96.dp)
                    .onFocusChanged { focused = it.isFocused },
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color.White.copy(alpha = 0.04f)),
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(KelinColor.accentCold),
                )
                Text(
                    text = "意念澄澈·如实观照",
                    color = KelinColor.textSecondary,
                    fontSize = 12.sp,
                )
            }
            Text(
                text = WizardFormRules.questionCounter(form.question),
                color = if (danger) KelinColor.danger else KelinColor.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = FontFamily.Monospace,
            )
        }
    }
}

@Composable
private fun WizardGradientStartButton(
    kind: WizardKind,
    title: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val gradient = when (kind) {
        WizardKind.PEACH, WizardKind.TAROT -> listOf(
            Color(0xFF8C7CFF),
            Color(0xFF7B66FF),
            Color(0xFFD59850),
        )
        WizardKind.ZIWEI -> listOf(
            Color(0xFFE77A38),
            Color(0xFFA855F7),
            Color(0xFF7C3AED),
        )
        WizardKind.DIVINATION -> listOf(
            Color(0xFF7465E8),
            Color(0xFFA379F7),
            Color(0xFFD48B80),
            Color(0xFFF2A07B),
        )
    }
    val height = when (kind) {
        WizardKind.ZIWEI, WizardKind.TAROT -> 52.dp
        WizardKind.PEACH -> 50.dp
        WizardKind.DIVINATION -> 48.dp
    }
    val radius = if (kind == WizardKind.ZIWEI) 16.dp else 14.dp
    val sparkleTint = if (kind == WizardKind.ZIWEI) Color(0xFFFFDEB1) else Color(0xFFFDE68A)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(RoundedCornerShape(radius))
            .background(Brush.horizontalGradient(gradient))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .testTag(WizardFormTags.START),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WizardSparkleIcon(color = sparkleTint, size = 16.dp)
        Text(
            text = title,
            color = Color.White,
            fontSize = if (kind == WizardKind.DIVINATION) 15.sp else 16.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.5.sp,
        )
        Text(
            text = "→",
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun WizardHistorySectionHeader(
    kind: WizardKind,
    count: Int,
) {
    val countText = if (kind == WizardKind.DIVINATION) "共 $count 条记录" else "共 $count 卷"
    val dotColor = if (kind == WizardKind.DIVINATION) KelinColor.success else KelinColor.accentWarm

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(if (kind == WizardKind.TAROT) 28.dp else 22.dp)
                    .clip(if (kind == WizardKind.DIVINATION) CircleShape else RoundedCornerShape(6.dp))
                    .background(
                        when (kind) {
                            WizardKind.DIVINATION -> KelinColor.accent.copy(alpha = 0.15f)
                            WizardKind.TAROT -> KelinColor.surfaceSecondary.copy(alpha = 0.8f)
                            else -> KelinColor.accentWarm.copy(alpha = 0.15f)
                        },
                    )
                    .border(
                        1.dp,
                        when (kind) {
                            WizardKind.DIVINATION -> KelinColor.accent.copy(alpha = 0.30f)
                            WizardKind.TAROT -> Color.White.copy(alpha = 0.05f)
                            else -> KelinColor.accentWarm.copy(alpha = 0.30f)
                        },
                        if (kind == WizardKind.DIVINATION) CircleShape else RoundedCornerShape(6.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                WizardClockIcon(
                    color = if (kind == WizardKind.DIVINATION) KelinColor.primaryTint else KelinColor.accentWarm,
                    size = 13.dp,
                )
            }
            Text(
                text = "历史档案",
                color = KelinColor.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.3.sp,
            )
        }

        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.04f))
                .border(1.dp, Color.White.copy(alpha = 0.06f), CircleShape)
                .padding(horizontal = 10.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Text(
                text = countText,
                color = KelinColor.textSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun WizardPeachArchiveCard(
    line: WizardHistoryLine,
    index: Int,
    gender: WizardGender,
    onClick: () -> Unit,
) {
    val tones = listOf(
        KelinColor.accent to KelinColor.accentWarm,
        KelinColor.accentCold to KelinColor.accent,
        KelinColor.accentWarm to KelinColor.danger,
    )
    val (accentTone, secondaryTone) = tones[index % tones.size]
    val shape = RoundedCornerShape(14.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(Color(0xFF171424), Color(0xFF14121E))))
            .border(1.dp, Color.White.copy(alpha = 0.06f), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(12.dp)
            .testTag(WizardFormTags.HISTORY_ROW_PREFIX + index),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(42.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Brush.verticalGradient(listOf(accentTone, secondaryTone))),
        )
        Column(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(
                    Brush.linearGradient(
                        listOf(accentTone.copy(alpha = 0.2f), secondaryTone.copy(alpha = 0.1f)),
                    ),
                )
                .border(1.dp, accentTone.copy(alpha = 0.3f), RoundedCornerShape(11.dp)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text("录", color = secondaryTone, fontSize = 11.sp, lineHeight = 13.sp)
            Text("档", color = accentTone, fontSize = 11.sp, lineHeight = 13.sp)
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "历史档案",
                    color = KelinColor.textPrimary,
                    fontSize = KelinTypography.body.size,
                )
                Text(
                    text = if (gender == WizardGender.MALE) "男" else "女",
                    color = accentTone,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(accentTone.copy(alpha = 0.2f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "推演归档: ${line.primary}",
                    color = KelinColor.textSecondary.copy(alpha = 0.75f),
                    fontSize = KelinTypography.label.size,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (line.dateLine.isNotEmpty()) {
                    Text("•", color = Color.White.copy(alpha = 0.2f), fontSize = KelinTypography.label.size)
                    Text(
                        text = line.dateLine,
                        color = secondaryTone.copy(alpha = 0.95f),
                        fontSize = KelinTypography.label.size,
                    )
                }
            }
        }
        Text("›", color = KelinColor.textSecondary.copy(alpha = 0.6f), fontSize = 18.sp)
    }
}

@Composable
private fun WizardZiweiArchiveCard(
    line: WizardHistoryLine,
    index: Int,
    gender: WizardGender,
    onClick: () -> Unit,
) {
    val tones = listOf(KelinColor.accent, KelinColor.accentWarm, KelinColor.accentCold)
    val accentTone = tones[index % tones.size]
    val shape = RoundedCornerShape(16.dp)
    val subtitle = if (line.dateLine.isNotEmpty()) {
        "推演归档: ${line.primary} · ${line.dateLine}"
    } else {
        "推演归档: ${line.primary}"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(KelinColor.surfacePrimary.copy(alpha = 0.9f))
            .border(1.dp, Color.White.copy(alpha = 0.06f), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(12.dp)
            .testTag(WizardFormTags.HISTORY_ROW_PREFIX + index),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(42.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(accentTone),
        )
        Column(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(KelinColor.accentSurface.copy(alpha = 0.7f))
                .border(1.dp, accentTone.copy(alpha = 0.2f), RoundedCornerShape(11.dp)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text("紫", color = accentTone, fontSize = 11.sp, lineHeight = 13.sp)
            Text("微", color = KelinColor.textPrimary, fontSize = 11.sp, lineHeight = 13.sp)
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "历史档案",
                    color = KelinColor.textPrimary,
                    fontSize = KelinTypography.body.size,
                )
                Text(
                    text = if (gender == WizardGender.MALE) "男" else "女",
                    color = accentTone,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(accentTone.copy(alpha = 0.15f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            Text(
                text = subtitle,
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.label.size,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text("›", color = KelinColor.textSecondary.copy(alpha = 0.6f), fontSize = 18.sp)
    }
}

@Composable
private fun WizardDivinationArchiveCard(
    line: WizardHistoryLine,
    index: Int,
    onClick: () -> Unit,
) {
    val (omen, barColors, badgeBg, badgeBorder) = when (index % 3) {
        0 -> Quad(
            KelinColor.accent,
            listOf(KelinColor.accent, KelinColor.success),
            KelinColor.accentSurface,
            KelinColor.accent.copy(alpha = 0.3f),
        )
        1 -> Quad(
            Color(0xFFFFBA49),
            listOf(KelinColor.accent, Color(0xFFE59866)),
            Color(0xFF231F3D),
            KelinColor.accent.copy(alpha = 0.3f),
        )
        else -> Quad(
            KelinColor.accentWarm,
            listOf(Color(0xFFE59866), KelinColor.danger),
            Color(0xFF2D231E),
            KelinColor.accentWarm.copy(alpha = 0.3f),
        )
    }
    val shape = RoundedCornerShape(16.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(Color(0xFF171B2A), Color(0xFF141824))))
            .border(1.dp, Color.White.copy(alpha = 0.07f), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 14.dp)
            .testTag(WizardFormTags.HISTORY_ROW_PREFIX + index),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(44.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Brush.verticalGradient(barColors)),
        )
        Column(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(badgeBg)
                .border(1.dp, badgeBorder, RoundedCornerShape(11.dp)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            WizardSparkleIcon(color = omen, size = 11.dp)
            Text("签", color = omen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = line.primary,
                color = KelinColor.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (line.dateLine.isNotEmpty()) {
                Text(
                    text = line.dateLine,
                    color = KelinColor.textSecondary.copy(alpha = 0.65f),
                    fontSize = 12.sp,
                    maxLines = 1,
                )
            }
        }
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.03f)),
            contentAlignment = Alignment.Center,
        ) {
            Text("›", color = KelinColor.textSecondary.copy(alpha = 0.55f), fontSize = 16.sp)
        }
    }
}

@Composable
private fun WizardTarotArchiveCard(
    line: WizardHistoryLine,
    index: Int,
    onClick: () -> Unit,
) {
    val (barColors, badgeBg, badgeBorder, nameColor, orientationColor) = when (index % 3) {
        0 -> Quint(
            listOf(KelinColor.accent, KelinColor.accentCold),
            KelinColor.accent.copy(alpha = 0.1f),
            KelinColor.accent.copy(alpha = 0.2f),
            KelinColor.primaryTint,
            KelinColor.accentCold.copy(alpha = 0.9f),
        )
        1 -> Quint(
            listOf(Color(0xFFFBBF24), Color(0xFFF97316)),
            Color(0xFFFBBF24).copy(alpha = 0.1f),
            Color(0xFFFBBF24).copy(alpha = 0.2f),
            Color(0xFFFCD34D),
            KelinColor.accentWarm.copy(alpha = 0.9f),
        )
        else -> Quint(
            listOf(KelinColor.accentCold, KelinColor.accent),
            KelinColor.accentCold.copy(alpha = 0.1f),
            KelinColor.accentCold.copy(alpha = 0.25f),
            KelinColor.accentCold,
            KelinColor.textSecondary,
        )
    }
    val badgeTitle = line.primary.take(2).ifEmpty { "牌" }
    val shape = RoundedCornerShape(16.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color(0xFF141824).copy(alpha = 0.85f))
            .border(1.dp, Color.White.copy(alpha = 0.05f), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(14.dp)
            .testTag(WizardFormTags.HISTORY_ROW_PREFIX + index),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(44.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Brush.verticalGradient(barColors)),
        )
        Column(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(badgeBg)
                .border(1.dp, badgeBorder, RoundedCornerShape(12.dp)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(badgeTitle, color = nameColor, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text("牌阵", color = orientationColor, fontSize = 9.sp, fontWeight = FontWeight.Medium)
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = line.primary,
                color = KelinColor.textPrimary.copy(alpha = 0.9f),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (line.dateLine.isNotEmpty()) {
                Text(
                    text = line.dateLine,
                    color = KelinColor.accentCold.copy(alpha = 0.8f),
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }
        Text("›", color = KelinColor.textSecondary.copy(alpha = 0.45f), fontSize = 18.sp)
    }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
private data class Quint<A, B, C, D, E>(val a: A, val b: B, val c: C, val d: D, val e: E)

private fun startTitle(kind: WizardKind): String = when (kind) {
    WizardKind.PEACH -> "启盘排演 · 测算正缘"
    WizardKind.ZIWEI -> "启盘排演 · 推演紫微"
    WizardKind.DIVINATION -> "开始解卦 · 灵数定爻"
    WizardKind.TAROT -> "开始抽牌 · 感应牌阵"
}
