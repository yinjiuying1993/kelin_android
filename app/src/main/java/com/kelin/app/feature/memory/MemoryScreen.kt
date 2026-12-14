package com.kelin.app.feature.memory

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelin.app.core.error.MemoryErrorCopy
import com.kelin.app.domain.model.MemoryConfirm
import com.kelin.app.domain.model.MemoryFilter
import com.kelin.app.domain.model.MemoryListUiState
import com.kelin.app.domain.model.MemoryStatus
import com.kelin.app.domain.model.MemoryTimelineItem
import com.kelin.app.domain.model.RoomHostUiState
import com.kelin.app.domain.rules.MemoryMutationRules
import com.kelin.app.domain.rules.MemoryPresentationRules
import com.kelin.app.ui.components.KelinPageHeader
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinConstrainedContentWidth
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

object MemoryScreenTags {
    const val ROOT = "memory_screen"
    const val FILTER_BAR = "memory_filter_bar"
    const val TIMELINE = "memory_timeline"
    const val CLEAR_ALL = "memory_clear_all"
    const val FOOTER = "memory_footer"
}

private data class TimelineFlatRow(
    val item: MemoryTimelineItem,
    val dayTitle: String?,
)

/**
 * 1:1 Compose implementation of iOS `MemoryView`.
 */
@Composable
internal fun MemoryScreen(
    model: MemoryFeatureModel,
    roomState: RoomHostUiState,
    scope: CoroutineScope,
    onBack: () -> Unit,
    onTalk: (() -> Unit)?,
    onReconnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val update by model.updates.collectAsState()
    update
    val offline = roomState !is RoomHostUiState.Ready || roomState.isRefreshing
    LaunchedEffect(model, offline) {
        model.isOffline = offline
        model.reload()
    }

    val detail = model.selectedDetail
    if (detail != null) {
        BackHandler { if (!model.isMutating) model.dismissDetail() }
    }

    val groups = model.groups()
    val flatRows = groups.flatMap { group ->
        group.items.mapIndexed { index, item ->
            TimelineFlatRow(
                item = item,
                dayTitle = if (index == 0) group.section.title else null,
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(KelinColor.backgroundBase)
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            KelinColor.backgroundCenter,
                            KelinColor.backgroundBase,
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.2f),
                        radius = 420.dp.toPx(),
                    ),
                )
            }
            .imePadding()
            .testTag(MemoryScreenTags.ROOT),
    ) {
        KelinConstrainedContentWidth {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = KelinSpacing.small),
            ) {
                KelinPageHeader(
                    title = "记忆",
                    backTitle = "房间",
                    backEnabled = !model.isMutating,
                    onBack = onBack,
                    trailing = { MemoryHeaderFilterBadge() },
                )

                MemoryFilterBar(
                    selectedFilter = model.filter,
                    enabled = !model.isMutating,
                    onSelect = { filter -> scope.launch { model.setFilter(filter) } },
                    modifier = Modifier.padding(top = KelinSpacing.small),
                )

                if (offline) {
                    MemoryOfflineBanner(
                        message = MemoryErrorCopy.offline.message,
                        onClick = onReconnect,
                    )
                }

                model.loadError?.let { error ->
                    MemoryErrorLine(
                        message = MemoryErrorCopy.load(error).message,
                        tag = MemoryEmptyTags.ERROR_BANNER,
                        onClick = { scope.launch { model.reload() } },
                    )
                }

                if (detail == null && model.confirm != MemoryConfirm.CLEAR_ALL) {
                    model.mutationError?.let { error ->
                        MemoryErrorLine(
                            message = MemoryErrorCopy.mutation(error).message,
                            tag = "memory_mutation_error",
                            onClick = { scope.launch { model.reload() } },
                        )
                    }
                }

                when (val state = model.uiState) {
                    MemoryListUiState.Loading -> {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            CircularProgressIndicator(
                                color = KelinColor.accent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(28.dp),
                            )
                            Spacer(modifier = Modifier.height(KelinSpacing.compact))
                            Text(
                                text = "正在加载记忆…",
                                color = KelinColor.textSecondary,
                                fontSize = KelinTypography.secondary.size,
                            )
                        }
                    }
                    is MemoryListUiState.Empty -> {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(bottom = 40.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (offline) {
                                Text(
                                    text = "本机没有可显示的记忆。",
                                    color = KelinColor.textSecondary,
                                    fontSize = KelinTypography.secondary.size,
                                    textAlign = TextAlign.Center,
                                )
                            } else {
                                MemoryEmptyStateView(copy = state.copy, onTalk = onTalk)
                            }
                        }
                    }
                    is MemoryListUiState.FilterEmpty -> {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        ) {
                            MemoryFilterEmptyView(copy = state.copy)
                        }
                    }
                    is MemoryListUiState.Error -> {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                    is MemoryListUiState.Ready -> {
                        if (flatRows.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(bottom = 40.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (model.filter == MemoryFilter.ALL) {
                                    MemoryEmptyStateView(
                                        copy = MemoryErrorCopy.empty(model.spiritName),
                                        onTalk = onTalk,
                                    )
                                } else {
                                    MemoryFilterEmptyView(copy = MemoryErrorCopy.noFilterMatches)
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .testTag(MemoryScreenTags.TIMELINE),
                                contentPadding = PaddingValues(
                                    start = KelinSpacing.pageHorizontal,
                                    end = KelinSpacing.pageHorizontal,
                                    top = KelinSpacing.compact,
                                    bottom = KelinSpacing.largeSection,
                                ),
                            ) {
                                itemsIndexed(
                                    items = flatRows,
                                    key = { _, row -> row.item.id },
                                ) { index, row ->
                                    val isLast = index == flatRows.lastIndex
                                    if (isLast && model.hasMore && !offline && !model.isLoading && !model.isMutating) {
                                        LaunchedEffect(row.item.id, model.hasMore, offline) {
                                            model.loadMore()
                                        }
                                    }
                                    MemoryTimelineCard(
                                        item = row.item,
                                        dayTitle = row.dayTitle,
                                        isFirst = index == 0,
                                        isLast = isLast,
                                        enabled = !model.isMutating,
                                        onClick = { model.select(row.item.id) },
                                    )
                                }
                                if (model.isLoading && model.hasMore && !offline) {
                                    item(key = "memory_loading_more") {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = KelinSpacing.standard),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = "正在加载…",
                                                color = KelinColor.textSecondary,
                                                fontSize = KelinTypography.label.size,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (model.canClearAll) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = KelinSpacing.pageHorizontal)
                            .height(KelinSize.minimumTouchTarget)
                            .semantics { contentDescription = "清除全部记忆" }
                            .clickable(
                                enabled = !offline && model.canClearAll,
                                role = Role.Button,
                                onClick = { model.confirm = MemoryConfirm.CLEAR_ALL },
                            )
                            .testTag(MemoryScreenTags.CLEAR_ALL),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "清除全部记忆",
                            color = KelinColor.danger,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }

                Text(
                    text = "记忆可以纠正、封存或删除",
                    color = KelinColor.textSecondary.copy(alpha = 0.7f),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = KelinSpacing.pageHorizontal)
                        .testTag(MemoryScreenTags.FOOTER),
                )
            }
        }

        if (detail != null) {
            MemoryDetailSheet(
                detail = detail,
                confirm = model.confirm,
                correctionDraft = model.correctionDraft,
                onCorrectionDraftChange = { model.correctionDraft = it },
                onConfirmChange = { model.confirm = it },
                onSubmitCorrect = { scope.launch { model.submitCorrect() } },
                onSubmitSeal = { scope.launch { model.submitSeal() } },
                onSubmitDelete = { scope.launch { model.submitDelete() } },
                onDismiss = model::dismissDetail,
                mutationErrorMessage = model.mutationError?.let { MemoryErrorCopy.mutation(it).message },
                isMutating = model.isMutating,
                managementEnabled = !offline && detail.memory.status == MemoryStatus.ACTIVE,
            )
        }
    }

    if (model.confirm == MemoryConfirm.CLEAR_ALL) {
        AlertDialog(
            onDismissRequest = { if (!model.isMutating) model.confirm = null },
            containerColor = KelinColor.surfacePrimary,
            titleContentColor = KelinColor.textPrimary,
            textContentColor = KelinColor.textSecondary,
            title = {
                Text(
                    text = "清除所有记忆？",
                    color = KelinColor.textPrimary,
                    fontSize = KelinTypography.cardTitle.size,
                    fontWeight = FontWeight.SemiBold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(KelinSpacing.small)) {
                    Text(
                        text = MemoryMutationRules.clearAllConfirmMessage(),
                        color = KelinColor.textSecondary,
                        fontSize = KelinTypography.secondary.size,
                    )
                    model.mutationError?.let { error ->
                        Text(
                            text = MemoryErrorCopy.mutation(error).message,
                            color = KelinColor.danger,
                            fontSize = KelinTypography.secondary.size,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { scope.launch { model.submitClearAll() } },
                    enabled = !offline && model.canClearAll,
                ) {
                    Text(
                        text = "全部清除",
                        color = KelinColor.danger,
                        fontWeight = FontWeight.Medium,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { model.confirm = null },
                    enabled = !model.isMutating,
                ) {
                    Text(
                        text = "取消",
                        color = KelinColor.textSecondary,
                    )
                }
            },
        )
    }
}

@Composable
private fun MemoryHeaderFilterBadge() {
    Box(
        modifier = Modifier
            .size(KelinSize.minimumTouchTarget)
            .semantics { contentDescription = "筛选" },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(KelinColor.surfacePrimary.copy(alpha = 0.7f)),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(18.dp)) {
                val stroke = 1.6.dp.toPx()
                val knobRadius = 2.1.dp.toPx()
                val color = KelinColor.textSecondary
                val rows = listOf(
                    0.24f to 0.34f,
                    0.50f to 0.68f,
                    0.76f to 0.42f,
                )
                for ((yRatio, knobRatio) in rows) {
                    val y = size.height * yRatio
                    val knobX = size.width * knobRatio
                    drawLine(
                        color = color,
                        start = Offset(size.width * 0.12f, y),
                        end = Offset(size.width * 0.88f, y),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                    drawCircle(
                        color = KelinColor.surfacePrimary,
                        radius = knobRadius + 0.6.dp.toPx(),
                        center = Offset(knobX, y),
                    )
                    drawCircle(
                        color = color,
                        radius = knobRadius,
                        center = Offset(knobX, y),
                    )
                }
            }
        }
    }
}

@Composable
private fun MemoryFilterBar(
    selectedFilter: MemoryFilter,
    enabled: Boolean,
    onSelect: (MemoryFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = KelinSpacing.pageHorizontal)
            .testTag(MemoryScreenTags.FILTER_BAR),
        horizontalArrangement = Arrangement.spacedBy(KelinSpacing.small),
    ) {
        MemoryPresentationRules.uiFilters.forEach { filter ->
            val isSelected = selectedFilter == filter
            val label = MemoryPresentationRules.filterTitle(filter)
            Box(
                modifier = Modifier
                    .height(MemoryLayout.filterChipHeight)
                    .clip(CircleShape)
                    .background(if (isSelected) KelinColor.accentSurface else KelinColor.surfacePrimary)
                    .border(
                        width = 1.dp,
                        color = if (isSelected) {
                            KelinColor.accent.copy(alpha = 0.4f)
                        } else {
                            Color.White.copy(alpha = 0.05f)
                        },
                        shape = CircleShape,
                    )
                    .semantics {
                        contentDescription = label
                        selected = isSelected
                    }
                    .clickable(enabled = enabled, role = Role.Tab) { onSelect(filter) }
                    .padding(horizontal = KelinSpacing.standard)
                    .testTag("memory_filter_${filter.name.lowercase()}"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    color = if (isSelected) KelinColor.accent else KelinColor.textSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun MemoryOfflineBanner(
    message: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = KelinSpacing.pageHorizontal)
            .padding(top = KelinSpacing.small)
            .clip(CircleShape)
            .background(KelinColor.surfaceSecondary.copy(alpha = 0.85f))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = KelinSpacing.compact, vertical = KelinSpacing.xSmall)
            .testTag(MemoryEmptyTags.OFFLINE_BANNER),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = message,
            color = KelinColor.accentWarm,
            fontSize = KelinTypography.label.size,
            lineHeight = KelinTypography.label.lineHeight,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun MemoryErrorLine(
    message: String,
    tag: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = KelinSpacing.pageHorizontal)
            .padding(top = KelinSpacing.small)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = KelinSpacing.xSmall)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = message,
            color = KelinColor.danger,
            fontSize = KelinTypography.label.size,
            lineHeight = KelinTypography.label.lineHeight,
            textAlign = TextAlign.Center,
        )
    }
}
