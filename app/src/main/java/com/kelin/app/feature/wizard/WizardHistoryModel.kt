package com.kelin.app.feature.wizard

import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.dto.WizardReadingKindDto
import com.kelin.app.data.wizard.WizardPaths
import com.kelin.app.data.wizard.WizardService
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.model.WizardReadingListItem
import com.kelin.app.domain.model.WizardRequestException
import com.kelin.app.domain.rules.WizardHistoryLine
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.ZoneId

data class WizardHistoryState(
    val items: List<WizardReadingListItem> = emptyList(),
    val nextCursor: String? = null,
    val isLoading: Boolean = false,
    val hasLoaded: Boolean = false,
    val error: AppError? = null,
)

/**
 * One kind's reading list (A5X-T20).
 * Rows keep the server summary and timestamp. A bad cursor reloads the first page once.
 */
class WizardHistoryModel(
    private val service: WizardService,
    kind: WizardKind,
) {
    private val current = MutableStateFlow(WizardHistoryState())
    val state = current.asStateFlow()
    private var generation = 0
    private var recoveredCursor = false
    private val usedCursors = mutableSetOf<String>()

    var kind: WizardKind = kind
        private set

    val items: List<WizardReadingListItem> get() = current.value.items
    val hasMore: Boolean get() = current.value.nextCursor != null
    val loadError: AppError? get() = current.value.error

    fun lines(zone: ZoneId): List<WizardHistoryLine> = WizardHistoryLines.rows(items, zone)

    fun emptyLine(): String? = WizardHistoryLines.placeholder(items, loadError)

    suspend fun refresh() {
        usedCursors.clear()
        recoveredCursor = false
        current.value = current.value.copy(nextCursor = null)
        fetch(null)
    }

    suspend fun loadMore() {
        if (current.value.isLoading || loadError != null) return
        current.value.nextCursor?.let { fetch(it) }
    }

    suspend fun retry() {
        if (current.value.isLoading || loadError == null) return
        val cursor = current.value.nextCursor
        if (cursor == null) refresh() else fetch(cursor)
    }

    suspend fun switchKind(next: WizardKind) {
        if (kind == next) return
        kind = next
        current.value = WizardHistoryState()
        refresh()
    }

    private suspend fun fetch(initialCursor: String?) {
        val request = ++generation
        val requestedKind = kind
        var cursor = initialCursor
        current.value = current.value.copy(isLoading = true, error = null)
        try {
            while (true) {
                try {
                    val page = service.list(wireKind(requestedKind), cursor, WizardPaths.DEFAULT_PAGE_LIMIT)
                    currentCoroutineContext().ensureActive()
                    if (request != generation) return
                    cursor?.let(usedCursors::add)
                    val previous = if (cursor == null) emptyList() else items
                    val rows = (previous + page.items.filter { it.kind == requestedKind }).distinctBy { it.id }
                    current.value = WizardHistoryState(
                        items = rows,
                        nextCursor = page.nextCursor?.takeIf { page.hasMore && it.isNotEmpty() && it !in usedCursors },
                        hasLoaded = true,
                    )
                    return
                } catch (failure: WizardRequestException) {
                    currentCoroutineContext().ensureActive()
                    if (request != generation) return
                    if (failure.error == AppError.InvalidCursor) {
                        current.value = current.value.copy(nextCursor = null)
                        if (!recoveredCursor) {
                            recoveredCursor = true
                            usedCursors.clear()
                            cursor = null
                            continue
                        }
                    }
                    current.value = current.value.copy(error = failure.error)
                    return
                }
            }
        } finally {
            if (request == generation && current.value.isLoading) current.value = current.value.copy(isLoading = false)
        }
    }

    private fun wireKind(kind: WizardKind): WizardReadingKindDto = when (kind) {
        WizardKind.PEACH -> WizardReadingKindDto.PEACH_BLOSSOM
        WizardKind.ZIWEI -> WizardReadingKindDto.ZIWEI
        WizardKind.DIVINATION -> WizardReadingKindDto.DIVINATION
        WizardKind.TAROT -> WizardReadingKindDto.TAROT
    }
}
