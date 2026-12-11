package com.kelin.app.feature.ask

import com.kelin.app.core.error.AppError
import com.kelin.app.core.session.SessionSnapshotReader
import com.kelin.app.data.ask.AskService
import com.kelin.app.domain.model.AskHistoryFilter
import com.kelin.app.domain.model.AskQuestionSummary
import com.kelin.app.domain.model.CraftRequestException
import com.kelin.app.domain.rules.V3SpiritGateCopy
import com.kelin.app.domain.rules.V3SpiritGateRules

/**
 * Recent three questions and the paged history (A3X-T12).
 * Order is the server order. Changing the filter drops the cursor.
 * Recent uses the literal path and has no cursor.
 */
class AskHistoryModel(
    private val session: SessionSnapshotReader,
    private val askService: AskService? = null,
    var isOffline: Boolean = false,
) {
    var recent: List<AskQuestionSummary> = emptyList()
        private set

    var items: List<AskQuestionSummary> = emptyList()
        private set

    var filter: AskHistoryFilter = AskHistoryFilter.ALL
        private set

    var nextCursor: String? = null
        private set

    var hasMore: Boolean = false
        private set

    var loadError: AppError? = null
        private set

    var statusMessage: String? = null
        private set

    private var didRetryInvalidCursor: Boolean = false

    suspend fun refreshRecent() {
        if (!ready()) return
        if (offline()) return
        try {
            recent = requireService().recentQuestions().take(RECENT_LIMIT)
            loadError = null
        } catch (error: CraftRequestException) {
            loadError = error.error
            recent = emptyList()
        }
    }

    suspend fun refresh() {
        didRetryInvalidCursor = false
        load(reset = true)
    }

    suspend fun loadMore() {
        if (!hasMore || nextCursor.isNullOrEmpty()) return
        load(reset = false)
    }

    suspend fun setFilter(next: AskHistoryFilter) {
        if (filter == next) return
        filter = next
        nextCursor = null
        hasMore = false
        didRetryInvalidCursor = false
        load(reset = true)
    }

    private suspend fun load(reset: Boolean) {
        if (!ready()) return
        if (offline()) return
        try {
            val page = requireService().listQuestions(
                filter = filter,
                cursor = if (reset) null else nextCursor,
            )
            items = if (reset) page.items else items + page.items
            nextCursor = page.nextCursor
            hasMore = page.hasMore && !page.nextCursor.isNullOrEmpty()
            loadError = null
        } catch (error: CraftRequestException) {
            if (error.error is AppError.InvalidCursor) {
                nextCursor = null
                hasMore = false
                if (!didRetryInvalidCursor) {
                    didRetryInvalidCursor = true
                    load(reset = true)
                } else {
                    loadError = AppError.InvalidCursor
                }
            } else {
                loadError = error.error
                if (reset) items = emptyList()
            }
        }
    }

    private fun ready(): Boolean {
        if (V3SpiritGateRules.hasSpirit(session.snapshot)) return true
        statusMessage = V3SpiritGateCopy.askBlocked.title
        recent = emptyList()
        items = emptyList()
        nextCursor = null
        hasMore = false
        return false
    }

    private fun offline(): Boolean {
        if (!isOffline) return false
        loadError = AppError.NetworkUnavailable
        return true
    }

    private fun requireService(): AskService = requireNotNull(askService)

    private companion object {
        const val RECENT_LIMIT: Int = 3
    }
}
