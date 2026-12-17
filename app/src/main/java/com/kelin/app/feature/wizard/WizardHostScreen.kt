package com.kelin.app.feature.wizard

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.kelin.app.core.error.AppError
import com.kelin.app.domain.model.WizardRequestException
import com.kelin.app.data.wizard.WizardService
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.model.WizardPhase
import com.kelin.app.domain.model.WizardReadingListItem
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import java.time.ZoneId

private enum class WizardHostPlace {
    HUB,
    FORM,
    WAITING,
    RESULT,
    RECORD,
}

/**
 * Wizard tab host (A5X-T30 … A5X-T34).
 * The form loads this entry's history. Opening a row only reads that detail.
 */
@Composable
internal fun WizardHostScreen(
    hasSpirit: Boolean,
    service: WizardService,
    zone: ZoneId = remember { ZoneId.systemDefault() },
    onOpenEntry: (WizardKind) -> Unit = {},
    onStartEntry: (WizardKind) -> Unit = {},
    modifier: Modifier = Modifier,
    onSpiritMissing: () -> Unit = {},
    journal: WizardJournal? = null,
    onRootChanged: (Boolean) -> Unit = {},
) {
    if (!hasSpirit) {
        LaunchedEffect(Unit) { onRootChanged(true) }
        WizardHubScreen(canOpen = false, statusLine = WizardHub.NO_SPIRIT, onOpen = {}, modifier = modifier)
        return
    }

    val refreshSpirit by rememberUpdatedState(onSpiritMissing)
    val hub = remember(service) { WizardHub() }
    val drafts = remember(service) { WizardDrafts() }
    val flows = remember(service, journal) {
        WizardKind.entries.associateWith { kind ->
            WizardEntryFlow(
                service, hub, drafts.birth(kind), drafts.divination, drafts.tarot, kind,
                onSpiritMissing = { refreshSpirit() },
            ).also { it.useJournal(journal) }
        }
    }
    var revision by remember(service) { mutableIntStateOf(0) }
    var historyVisit by remember(service) { mutableIntStateOf(0) }
    var place by remember(service) { mutableStateOf(WizardHostPlace.HUB) }
    var activeKind by remember(service) { mutableStateOf<WizardKind?>(null) }
    var selectedRecord by remember(service) { mutableStateOf<WizardReadingListItem?>(null) }
    var writeVisit by remember(service) { mutableIntStateOf(0) }
    var replay by remember(service) { mutableStateOf(false) }
    revision
    val atRoot = place == WizardHostPlace.HUB
    LaunchedEffect(atRoot) { onRootChanged(atRoot) }

    fun bump() {
        revision += 1
    }

    fun showForm(kind: WizardKind) {
        selectedRecord = null
        activeKind = kind
        place = WizardHostPlace.FORM
        historyVisit += 1
        bump()
    }

    fun afterWrite(entry: WizardEntryFlow) {
        when (entry.submit.phase) {
            WizardPhase.RESULT -> {
                place = WizardHostPlace.RESULT
                bump()
            }
            WizardPhase.FORM -> {
                if (hub.route == null) {
                    activeKind = null
                    place = WizardHostPlace.HUB
                    bump()
                } else {
                    showForm(requireNotNull(activeKind))
                }
            }
            WizardPhase.FAILED, WizardPhase.WAITING -> bump()
        }
    }

    when (place) {
        WizardHostPlace.HUB -> WizardHubScreen(
            canOpen = hub.canOpen(hasSpirit),
            statusLine = hub.statusLine(hasSpirit),
            onOpen = { kind ->
                if (hub.open(kind, hasSpirit)) {
                    showForm(kind)
                    onOpenEntry(kind)
                }
            },
            modifier = modifier,
        )
        WizardHostPlace.FORM -> {
            val kind = activeKind
            if (kind == null) {
                place = WizardHostPlace.HUB
            } else {
                val entry = flows.getValue(kind)
                val history by entry.history.state.collectAsState()
                val historyRows = history.items
                val formScope = rememberCoroutineScope()
                LaunchedEffect(entry, historyVisit) { entry.loadHistory() }
                var restoreVisit by remember(entry) { mutableIntStateOf(0) }
                var restoreReady by remember(entry, restoreVisit) { mutableStateOf(false) }
                var restoreFailed by remember(entry, restoreVisit) { mutableStateOf(false) }
                LaunchedEffect(entry, restoreVisit) {
                    try {
                        entry.restoreSubmission()
                        restoreReady = true
                    } catch (_: WizardRequestException) {
                        restoreFailed = true
                    }
                }
                val back = {
                    hub.close()
                    activeKind = null
                    place = WizardHostPlace.HUB
                    bump()
                }
                BackHandler(onBack = back)
                WizardEntryFormScreen(
                    kind = kind,
                    birth = entry.birth,
                    divination = entry.divination,
                    tarot = entry.tarot,
                    historyLines = WizardHistoryLines.rows(historyRows, zone),
                    historyEmpty = WizardHistoryLines.placeholder(historyRows, history.error),
                    historyLoading = history.isLoading || (!history.hasLoaded && history.error == null),
                    historyError = history.error,
                    historyCursor = history.nextCursor,
                    onLoadMore = { formScope.launch { entry.history.loadMore() } },
                    onRetryHistory = { formScope.launch { entry.history.retry() } },
                    submissionReady = restoreReady,
                    recoverSubmission = restoreReady && entry.submit.showsRetry,
                    submissionMessage = when {
                        restoreFailed -> "无法读取上次请求。"
                        !restoreReady -> "正在检查上次请求…"
                        entry.submit.showsRetry -> "上次求测尚未确认。继续会沿用原请求；如果已写入，可从历史查看。"
                        entry.submit.failure == AppError.ModerationRejected -> "这句话不能发，请修改问题。"
                        entry.submit.failure == AppError.IdempotencyConflict -> "上次请求已失效，请重新开始。"
                        else -> null
                    },
                    onReloadSubmission = if (restoreFailed) {
                        { restoreVisit += 1 }
                    } else null,
                    onStopRetrying = if (restoreReady && entry.submit.showsRetry) {
                        {
                            if (restoreReady && place == WizardHostPlace.FORM) {
                                restoreReady = false
                                formScope.launch {
                                    try {
                                        entry.stopRetrying()
                                        restoreReady = true
                                    } catch (_: WizardRequestException) {
                                        restoreFailed = true
                                    }
                                }
                            }
                        }
                    } else null,
                    onBack = back,
                    onStart = {
                        if (!restoreReady || place != WizardHostPlace.FORM) return@WizardEntryFormScreen
                        replay = entry.submit.showsRetry
                        writeVisit += 1
                        place = WizardHostPlace.WAITING
                        bump()
                        if (!replay) onStartEntry(kind)
                    },
                    onOpenHistory = { index ->
                        if (place != WizardHostPlace.FORM || activeKind != kind) return@WizardEntryFormScreen
                        selectedRecord = historyRows.getOrNull(index) ?: return@WizardEntryFormScreen
                        place = WizardHostPlace.RECORD
                    },
                    modifier = modifier,
                )
            }
        }
        WizardHostPlace.WAITING -> {
            val kind = activeKind
            if (kind == null) {
                place = WizardHostPlace.HUB
            } else {
                val entry = flows.getValue(kind)
                var sending by remember(entry, writeVisit) { mutableStateOf(true) }
                BackHandler { showForm(kind) }
                LaunchedEffect(entry, writeVisit) {
                    if (replay) entry.retry() else entry.send()
                    currentCoroutineContext().ensureActive()
                    if (place == WizardHostPlace.WAITING && activeKind == kind) {
                        sending = false
                        afterWrite(entry)
                    }
                }
                WizardWaitingScreen(
                    kind = kind,
                    failure = entry.submit.failure.takeUnless { sending },
                    showsRetry = !sending && entry.submit.showsRetry,
                    onRetry = {
                        if (!sending && entry.submit.showsRetry) {
                            replay = true
                            writeVisit += 1
                        }
                    },
                    modifier = modifier,
                )
            }
        }
        WizardHostPlace.RESULT -> {
            val kind = activeKind
            if (kind == null) {
                place = WizardHostPlace.HUB
            } else {
                val entry = flows.getValue(kind)
                BackHandler { showForm(kind) }
                WizardResultScreen(
                    kind = kind,
                    presented = entry.presented,
                    onBack = {
                        showForm(kind)
                    },
                    modifier = modifier,
                )
            }
        }
        WizardHostPlace.RECORD -> {
            val item = selectedRecord ?: return
            val entry = flows.getValue(item.kind)
            var attempt by remember(entry, item.id) { mutableIntStateOf(0) }
            var isLoading by remember(entry, item.id, attempt) { mutableStateOf(true) }
            val back = { showForm(item.kind) }
            BackHandler(onBack = back)
            LaunchedEffect(entry, item.id, attempt) {
                entry.openRecord(item)
                isLoading = false
            }
            val error = entry.detail.loadError.takeUnless { isLoading }
            WizardResultScreen(
                kind = item.kind,
                presented = entry.presented,
                onBack = back,
                modifier = modifier,
                readingLoading = isLoading,
                readingError = error,
                onRetryReading = if (error != null && error != AppError.NotFound) {
                    { attempt += 1 }
                } else null,
            )
        }
    }
}
