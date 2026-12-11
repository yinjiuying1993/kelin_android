package com.kelin.app.feature.launch

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.domain.model.EggType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
internal fun HatchScreen(
    flow: HatchFlow,
    accountId: UUID,
    refresh: suspend () -> BootstrapDestination,
    onEnterRoom: (BootstrapDestination.Room) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<PendingHatch?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var loadFailed by remember { mutableStateOf(false) }
    var loadAttempt by remember { mutableIntStateOf(0) }
    var agreement by remember { mutableStateOf(HatchAgreement()) }
    var viewingDocument by remember { mutableStateOf<WhichDocument?>(null) }
    var choosing by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<EggType?>(null) }
    var busy by remember { mutableStateOf(false) }
    var outcome by remember { mutableStateOf<HatchOutcome?>(null) }

    suspend fun reload() {
        loadFailed = false
        try {
            pending = flow.pending(accountId)
            loaded = true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            loadFailed = true
        }
    }

    fun runAction(block: suspend () -> HatchOutcome) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                outcome = block()
                val entered = outcome as? HatchOutcome.EnterRoom
                if (entered != null) onEnterRoom(entered.destination) else reload()
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(loadAttempt) { reload() }

    Column(
        modifier = Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        when {
            loadFailed -> {
                Text("无法读取孵化进度。")
                Button(onClick = { loadAttempt++ }) { Text("重新读取") }
            }
            !loaded || busy -> {
                CircularProgressIndicator()
                Text(if (busy) "正在确认孵化结果…" else "正在读取孵化进度…")
            }
            pending != null -> {
                val saved = checkNotNull(pending)
                Text("继续孵化", style = MaterialTheme.typography.headlineSmall)
                Text("已选：${saved.request.egg.label}。")
                HatchError(outcome)
                Button(onClick = { runAction { flow.retry(accountId, refresh) } }) {
                    Text(if (saved.refreshOnly) "重新检查房间" else "重试原请求")
                }
            }
            choosing -> {
                Text("选一枚蛋", style = MaterialTheme.typography.headlineSmall)
                Text("以后不能重新选择蛋温。")
                Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EggType.entries.forEach { egg ->
                        val isSelected = selected == egg
                        OutlinedCard(
                            modifier = Modifier.weight(1f)
                                .selectable(isSelected, role = Role.RadioButton, onClick = { selected = egg }),
                            border = BorderStroke(
                                if (isSelected) 2.dp else 1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            ),
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Text(egg.label, style = MaterialTheme.typography.titleMedium)
                                Text(egg.description)
                            }
                        }
                    }
                }
                HatchError(outcome)
                Button(
                    enabled = selected != null,
                    onClick = { selected?.let { egg -> runAction { flow.submit(accountId, egg, agreement, refresh) } } },
                ) { Text("碰一碰它") }
                TextButton(onClick = { choosing = false }) { Text("返回协议") }
            }
            else -> {
                Text("刻灵", style = MaterialTheme.typography.headlineSmall)
                Text("相处，会在身上留下痕迹。")
                Row(
                    modifier = Modifier.toggleable(agreement.aiAccepted, role = Role.Checkbox) {
                        agreement = agreement.copy(aiAccepted = it)
                    }.padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = agreement.aiAccepted, onCheckedChange = null)
                    Text("我知道它是人工智能")
                }
                Row {
                    TextButton(onClick = { viewingDocument = WhichDocument.TERMS }) { Text("用户说明") }
                    TextButton(onClick = { viewingDocument = WhichDocument.NOTICE }) { Text("数据说明") }
                }
                Text("请打开两份说明，并确认你知道它是人工智能。")
                Button(
                    enabled = agreement.confirmed(flow.documents) != null,
                    onClick = { choosing = true },
                ) { Text("开始孵化") }
            }
        }
    }

    viewingDocument?.let { kind ->
        val document = when (kind) {
            WhichDocument.TERMS -> flow.documents.userTerms
            WhichDocument.NOTICE -> flow.documents.dataNotice
        }
        AlertDialog(
            onDismissRequest = { viewingDocument = null },
            title = { Text(kind.title) },
            text = {
                LaunchedEffect(kind, document) {
                    agreement = when (kind) {
                        WhichDocument.TERMS -> agreement.copy(termsDisplayed = true)
                        WhichDocument.NOTICE -> agreement.copy(noticeDisplayed = true)
                    }
                }
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("版本 ${document.version}")
                    Text(document.body)
                }
            },
            confirmButton = { TextButton(onClick = { viewingDocument = null }) { Text("关闭") } },
        )
    }
}

@Composable
private fun HatchError(outcome: HatchOutcome?) {
    val message = when (outcome) {
        is HatchOutcome.Retry -> outcome.error?.let { ErrorCopy.app(it).message } ?: "房间还未确认，请重试。"
        is HatchOutcome.Rejected -> ErrorCopy.app(outcome.error).message
        HatchOutcome.StorageUnavailable -> "无法保存孵化进度，请重试。"
        else -> null
    }
    if (message != null) Text(message, color = MaterialTheme.colorScheme.error)
}

private enum class WhichDocument(val title: String) {
    TERMS("用户说明"), NOTICE("数据说明"),
}

private val EggType.label: String
    get() = when (this) {
        EggType.WARM -> "暖"
        EggType.COLD -> "冷"
        EggType.WILD -> "不定"
    }

private val EggType.description: String
    get() = when (this) {
        EggType.WARM -> "更愿意靠近"
        EggType.COLD -> "更容易带刺"
        EggType.WILD -> "先不偏向"
    }
