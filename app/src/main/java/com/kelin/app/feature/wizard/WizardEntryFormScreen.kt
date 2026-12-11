package com.kelin.app.feature.wizard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kelin.app.core.error.AppError
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.rules.WizardCalendar
import com.kelin.app.domain.rules.WizardFormRules
import com.kelin.app.domain.rules.WizardGender
import com.kelin.app.domain.rules.WizardHistoryLine
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinConstrainedContentWidth
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography
import kotlinx.coroutines.flow.first

object WizardFormTags {
    const val SCREEN: String = "wizard_form"
    const val BACK: String = "wizard_form_back"
    const val START: String = "wizard_form_start"
    const val HISTORY_EMPTY: String = "wizard_form_history_empty"
    const val HISTORY_ROW_PREFIX: String = "wizard_form_history_row_"
    const val HISTORY_END: String = "wizard_form_history_end"
}

/**
 * One entry's start form (A5X-T31 / A5X-T34).
 * Calendar, gender, and hour begin unset. The start button stays closed until the draft is ready.
 * History rows use the server summary and the local month and day.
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
    val listState = rememberLazyListState()
    val loadMore by rememberUpdatedState(onLoadMore)
    LaunchedEffect(kind, listState, historyCursor, historyLoading, historyError) {
        if (historyCursor != null && !historyLoading && historyError == null) {
            snapshotFlow {
                listState.layoutInfo.visibleItemsInfo.any { it.key == WizardFormTags.HISTORY_END }
            }.first { it }
            loadMore?.invoke()
        }
    }
    KelinConstrainedContentWidth(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(KelinColor.backgroundBase)
                .testTag(WizardFormTags.SCREEN),
        ) {
            WizardFormHeader(title = title, onBack = onBack)
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                state = listState,
                contentPadding = PaddingValues(
                    start = KelinSpacing.pageHorizontal,
                    end = KelinSpacing.pageHorizontal,
                    top = KelinSpacing.compact,
                    bottom = KelinSpacing.section,
                ),
                verticalArrangement = Arrangement.spacedBy(KelinSpacing.standard),
            ) {
                item("fields") {
                    when (kind) {
                        WizardKind.PEACH, WizardKind.ZIWEI -> WizardBirthFields(birth)
                        WizardKind.DIVINATION -> WizardDivinationFields(divination)
                        WizardKind.TAROT -> WizardTarotFields(tarot)
                    }
                }
                item("start") {
                    Column(verticalArrangement = Arrangement.spacedBy(KelinSpacing.small)) {
                        submissionMessage?.let { Text(it, color = KelinColor.textSecondary) }
                        onReloadSubmission?.let { TextButton(onClick = it) { Text("重试读取上次请求") } }
                        WizardStartButton(
                            title = if (recoverSubmission) "继续上次求测" else startTitle(kind),
                            enabled = submissionReady && (recoverSubmission || canStart),
                            onClick = onStart,
                        )
                        onStopRetrying?.let { TextButton(onClick = it) { Text("不再重试上次请求") } }
                    }
                }
                itemsIndexed(historyLines) { index, line ->
                    WizardHistoryRow(line, index, onOpenHistory)
                }
                item(WizardFormTags.HISTORY_END) {
                    Column {
                        when {
                            historyLoading -> Text("正在读取记录…", color = KelinColor.textSecondary)
                            historyError != null -> {
                                Text(ErrorCopy.app(historyError).message, color = KelinColor.textSecondary)
                                onRetryHistory?.let { TextButton(onClick = it) { Text("重试读取记录") } }
                            }
                            historyLines.isEmpty() && historyEmpty != null ->
                                Text(historyEmpty, color = KelinColor.textSecondary,
                                    modifier = Modifier.testTag(WizardFormTags.HISTORY_EMPTY))
                            historyCursor != null && onLoadMore != null ->
                                TextButton(onClick = onLoadMore) { Text("加载更多记录") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WizardHistoryRow(
    line: WizardHistoryLine,
    index: Int,
    onOpen: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .clip(RoundedCornerShape(KelinRadius.small))
            .background(KelinColor.surfacePrimary)
            .clickable(role = Role.Button, onClick = { onOpen(index) })
            .padding(KelinSpacing.compact)
            .testTag(WizardFormTags.HISTORY_ROW_PREFIX + index),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(line.primary, color = KelinColor.textPrimary, fontSize = KelinTypography.body.size,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (line.dateLine.isNotEmpty()) {
                Spacer(modifier = Modifier.height(KelinSpacing.xSmall))
                Text(line.dateLine, color = KelinColor.textSecondary, fontSize = KelinTypography.label.size)
            }
        }
        Text("›", color = KelinColor.textSecondary)
    }
}

@Composable
private fun WizardFormHeader(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = KelinSize.pageHeaderHeight)
            .padding(horizontal = KelinSpacing.pageHorizontal),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "返回",
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.body.size,
            modifier = Modifier
                .clip(RoundedCornerShape(KelinRadius.small))
                .clickable(role = Role.Button, onClick = onBack)
                .padding(horizontal = KelinSpacing.small, vertical = KelinSpacing.xSmall)
                .testTag(WizardFormTags.BACK),
        )
        Text(
            text = title,
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.pageTitle.size,
            lineHeight = KelinTypography.pageTitle.lineHeight,
            modifier = Modifier
                .weight(1f)
                .padding(start = KelinSpacing.small),
        )
    }
}

@Composable
private fun WizardBirthFields(form: WizardBirthForm) {
    val year = WizardFormRules.parsedYear(form.yearText)
    val month = WizardFormRules.parsedMonth(form.monthText)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(KelinRadius.standard))
            .background(KelinColor.surfaceSecondary)
            .padding(KelinSpacing.standard),
        verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
    ) {
        Text(
            text = "历法基准",
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.label.size,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(KelinSpacing.small)) {
            WizardChoiceChip(
                label = "阳历",
                selected = form.calendar == WizardCalendar.SOLAR,
                onClick = {
                    form.calendar = WizardCalendar.SOLAR
                    form.leapRequested = false
                },
            )
            WizardChoiceChip(
                label = "阴历",
                selected = form.calendar == WizardCalendar.LUNAR,
                onClick = { form.calendar = WizardCalendar.LUNAR },
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(KelinSpacing.small)) {
            WizardField(label = "年", value = form.yearText, onValueChange = {
                form.yearText = it.filter(Char::isDigit).take(4)
            }, modifier = Modifier.weight(1f))
            WizardField(label = "月", value = form.monthText, onValueChange = {
                form.monthText = it.filter(Char::isDigit).take(2)
            }, modifier = Modifier.weight(1f))
            WizardField(label = "日", value = form.dayText, onValueChange = {
                form.dayText = it.filter(Char::isDigit).take(2)
            }, modifier = Modifier.weight(1f))
        }
        if (WizardFormRules.showsLeapSwitch(form.calendar)) {
            val leapEnabled = WizardFormRules.leapSwitchEnabled(form.calendar, year, month)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "闰月",
                    color = if (leapEnabled) KelinColor.textPrimary else KelinColor.textSecondary,
                    fontSize = KelinTypography.body.size,
                )
                Switch(
                    checked = form.leapRequested && leapEnabled,
                    onCheckedChange = { if (leapEnabled) form.leapRequested = it },
                    enabled = leapEnabled,
                )
            }
        }
        Text(
            text = "时刻",
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.label.size,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(KelinSpacing.small),
        ) {
            (0..23).forEach { hour ->
                WizardChoiceChip(
                    label = WizardFormRules.hourLabel(hour).orEmpty(),
                    selected = form.hour == hour,
                    onClick = { form.hour = hour },
                )
            }
        }
        Text(
            text = "性别",
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.label.size,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(KelinSpacing.small)) {
            WizardChoiceChip(
                label = "女",
                selected = form.gender == WizardGender.FEMALE,
                onClick = { form.gender = WizardGender.FEMALE },
            )
            WizardChoiceChip(
                label = "男",
                selected = form.gender == WizardGender.MALE,
                onClick = { form.gender = WizardGender.MALE },
            )
        }
    }
}

@Composable
private fun WizardDivinationFields(form: WizardDivinationForm) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(KelinRadius.standard))
            .background(KelinColor.surfaceSecondary)
            .padding(KelinSpacing.standard),
        verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
    ) {
        Text(
            text = "感应灵数（1 - 999）",
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.label.size,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(KelinSpacing.small)) {
            WizardField(
                label = "上",
                value = form.firstText,
                onValueChange = form::setFirst,
                modifier = Modifier.weight(1f),
            )
            WizardField(
                label = "下",
                value = form.secondText,
                onValueChange = form::setSecond,
                modifier = Modifier.weight(1f),
            )
        }
        WizardQuestionField(
            value = form.question,
            onValueChange = { form.question = it },
        )
    }
}

@Composable
private fun WizardTarotFields(form: WizardTarotForm) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(KelinRadius.standard))
            .background(KelinColor.surfaceSecondary)
            .padding(KelinSpacing.standard),
        verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
    ) {
        WizardQuestionField(
            value = form.question,
            onValueChange = { form.question = it },
        )
    }
}

@Composable
private fun WizardQuestionField(value: String, onValueChange: (String) -> Unit) {
    val danger = WizardFormRules.questionCounterIsDanger(value)
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        placeholder = {
            Text(
                text = WizardFormRules.QUESTION_PLACEHOLDER,
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.body.size,
            )
        },
        colors = fieldColors(),
        minLines = 3,
    )
    Text(
        text = WizardFormRules.questionCounter(value),
        color = if (danger) KelinColor.danger else KelinColor.textSecondary,
        fontSize = KelinTypography.label.size,
    )
}

@Composable
private fun WizardField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = {
            Text(text = label, color = KelinColor.textSecondary, fontSize = KelinTypography.label.size)
        },
        singleLine = true,
        colors = fieldColors(),
    )
}

@Composable
private fun WizardChoiceChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        color = if (selected) KelinColor.textPrimary else KelinColor.textSecondary,
        fontSize = KelinTypography.secondary.size,
        modifier = Modifier
            .clip(RoundedCornerShape(KelinRadius.small))
            .background(
                if (selected) KelinColor.accentSurface else KelinColor.surfacePrimary,
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = KelinSpacing.compact, vertical = KelinSpacing.small),
    )
}

@Composable
private fun WizardStartButton(title: String, enabled: Boolean, onClick: () -> Unit) {
    Text(
        text = title,
        color = KelinColor.textPrimary,
        fontSize = KelinTypography.body.size,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = KelinSize.primaryButtonHeight)
            .clip(RoundedCornerShape(KelinRadius.standard))
            .background(KelinColor.accent.copy(alpha = if (enabled) 0.9f else 0.35f))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = KelinSpacing.standard, vertical = KelinSpacing.compact)
            .testTag(WizardFormTags.START),
    )
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = KelinColor.textPrimary,
    unfocusedTextColor = KelinColor.textPrimary,
    focusedBorderColor = KelinColor.borderSubtle,
    unfocusedBorderColor = KelinColor.borderSubtle,
    focusedContainerColor = KelinColor.surfacePrimary,
    unfocusedContainerColor = KelinColor.surfacePrimary,
    cursorColor = KelinColor.accent,
)

private fun startTitle(kind: WizardKind): String = when (kind) {
    WizardKind.PEACH -> "启盘排演 · 测算正缘"
    WizardKind.ZIWEI -> "启盘排演 · 推演紫微"
    WizardKind.DIVINATION -> "开始解卦 · 灵数定爻"
    WizardKind.TAROT -> "开始抽牌 · 感应牌阵"
}
