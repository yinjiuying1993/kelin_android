package com.kelin.app.feature.memory

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kelin.app.core.error.MemoryErrorCopy
import com.kelin.app.domain.model.MemoryConfirm
import com.kelin.app.domain.model.MemoryFilter
import com.kelin.app.domain.model.MemoryListUiState
import com.kelin.app.domain.model.MemoryStatus
import com.kelin.app.domain.model.MemoryType
import com.kelin.app.domain.model.RoomHostUiState
import com.kelin.app.domain.rules.MemoryMutationRules
import com.kelin.app.domain.rules.MemoryPresentationRules
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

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
    Box(modifier.fillMaxSize().imePadding()) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = onBack, enabled = !model.isMutating) { Text("返回") }
                TextButton(
                    onClick = { if (offline) onReconnect() else scope.launch { model.reload() } },
                    enabled = !model.isMutating,
                ) { Text(if (offline) "重新连接" else "刷新") }
                TextButton(
                    onClick = { model.confirm = MemoryConfirm.CLEAR_ALL },
                    enabled = !offline && model.canClearAll,
                ) { Text("清空全部") }
            }
            Text("记忆", style = MaterialTheme.typography.titleLarge)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MemoryFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = model.filter == filter,
                        onClick = { scope.launch { model.setFilter(filter) } },
                        label = { Text(filter.label()) },
                        enabled = !model.isMutating,
                    )
                }
            }
            if (offline) MemoryBanner(MemoryErrorCopy.offline, MemoryEmptyTags.OFFLINE_BANNER)
            model.loadError?.let { MemoryBanner(MemoryErrorCopy.load(it), MemoryEmptyTags.ERROR_BANNER) }
            if (detail == null && model.confirm != MemoryConfirm.CLEAR_ALL) model.mutationError?.let {
                MemoryBanner(MemoryErrorCopy.mutation(it), "memory_mutation_error")
            }
            when (val state = model.uiState) {
                MemoryListUiState.Loading -> Text("正在加载记忆…")
                is MemoryListUiState.Empty -> if (offline) {
                    Text("本机没有可显示的记忆。")
                } else {
                    MemoryEmptyStateView(state.copy, onTalk)
                }
                is MemoryListUiState.FilterEmpty -> MemoryFilterEmptyView(state.copy)
                is MemoryListUiState.Error -> Unit // The actionable error is already shown above.
                is MemoryListUiState.Ready -> LazyColumn(Modifier.weight(1f)) {
                    items(model.items, key = { it.id }) { row ->
                        Column(
                            Modifier.fillMaxWidth().clickable(enabled = !model.isMutating) { model.select(row.id) }
                                .padding(vertical = 12.dp),
                        ) {
                            Text(row.summary, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "${MemoryPresentationRules.typeTitle(row.type)} · ${MemoryPresentationRules.formattedTime(row.createdAt)}",
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                    if (model.hasMore && !offline) item {
                        TextButton(
                            onClick = { scope.launch { model.loadMore() } },
                            enabled = !model.isLoading && !model.isMutating,
                        ) { Text(if (model.isLoading) "正在加载…" else "加载更多") }
                    }
                }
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
            title = { Text("清空全部记忆？") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(MemoryMutationRules.clearAllConfirmMessage())
                    model.mutationError?.let { Text(MemoryErrorCopy.mutation(it).message, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { scope.launch { model.submitClearAll() } },
                    enabled = !offline && model.canClearAll,
                ) { Text("清空") }
            },
            dismissButton = {
                TextButton(onClick = { model.confirm = null }, enabled = !model.isMutating) { Text("取消") }
            },
        )
    }
}

private fun MemoryFilter.label(): String =
    if (this == MemoryFilter.ALL) "全部" else MemoryPresentationRules.typeTitle(MemoryType.valueOf(name))
