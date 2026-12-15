package com.kelin.app.feature.spiritchat

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.core.session.SessionSnapshotReader
import com.kelin.app.data.spiritchat.SpiritChatService
import com.kelin.app.data.spiritchat.SpiritChatSocket
import com.kelin.app.data.spiritchat.SpiritChatSocketListener
import com.kelin.app.domain.model.SpiritChatSocketEvent
import com.kelin.app.domain.model.SpiritChatThreadSummary
import com.kelin.app.domain.rules.SpiritChatClearRules
import com.kelin.app.domain.rules.SpiritChatUnreadRules
import com.kelin.app.domain.rules.V3SpiritGateRules
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/**
 * State model for Spirit Chat thread list (`SpiritChatListViewModel`).
 * Supports `limit=30` cursor pagination with `thread_id` deduplication,
 * WebSocket `thread.clear` with `client_id` queue, and reconnect gap-fill.
 */
class SpiritChatListModel(
    private val session: SessionSnapshotReader,
    private val service: SpiritChatService,
    private val socket: SpiritChatSocket? = null,
    private val idGenerator: () -> UUID = UUID::randomUUID,
    var isOffline: Boolean = false,
) {
    var items: List<SpiritChatThreadSummary> = emptyList()
        private set

    var unreadTotal: Int = 0
        private set

    var hasMore: Boolean = false
        private set

    var nextCursor: String? = null
        private set

    var isLoading: Boolean = false
        private set

    var isLoadingMore: Boolean = false
        private set

    var loadError: AppError? = null
        private set

    var suspended: Boolean = false
        private set

    private val _updates = MutableStateFlow(0)
    val updates: StateFlow<Int> = _updates.asStateFlow()

    private val socketListener = object : SpiritChatSocketListener {
        override fun onEvent(event: SpiritChatSocketEvent) {
            handleEvent(event)
        }

        override fun onSuspended() {
            suspended = true
            notifyChanged()
        }
    }

    fun attachSocket() {
        socket?.addListener(socketListener)
    }

    fun detachSocket() {
        socket?.removeListener(socketListener)
    }

    suspend fun load() {
        if (!V3SpiritGateRules.hasSpirit(session.snapshot)) {
            items = emptyList()
            unreadTotal = 0
            hasMore = false
            nextCursor = null
            notifyChanged()
            return
        }
        if (isOffline) {
            loadError = AppError.NetworkUnavailable
            notifyChanged()
            return
        }
        isLoading = true
        loadError = null
        notifyChanged()
        try {
            val page = service.listThreads(cursor = null)
            items = dedupeByThreadId(page.items)
            unreadTotal = page.unreadTotal
            hasMore = page.hasMore && !page.nextCursor.isNullOrEmpty()
            nextCursor = page.nextCursor
            loadError = null
        } catch (error: ApiRequestException) {
            loadError = error.error
        } finally {
            isLoading = false
            notifyChanged()
        }
    }

    suspend fun loadMore() {
        val cursor = nextCursor
        if (!hasMore || cursor.isNullOrEmpty() || isLoadingMore || isLoading) return
        if (!V3SpiritGateRules.hasSpirit(session.snapshot)) return
        if (isOffline) {
            loadError = AppError.NetworkUnavailable
            notifyChanged()
            return
        }
        isLoadingMore = true
        notifyChanged()
        try {
            val page = service.listThreads(cursor = cursor)
            items = dedupeByThreadId(items + page.items)
            unreadTotal = page.unreadTotal
            hasMore = page.hasMore && !page.nextCursor.isNullOrEmpty()
            nextCursor = page.nextCursor
            loadError = null
        } catch (error: ApiRequestException) {
            loadError = error.error
        } finally {
            isLoadingMore = false
            notifyChanged()
        }
    }

    fun clearThread(threadId: UUID, confirmed: Boolean = true): UUID? {
        if (!SpiritChatClearRules.canClear(threadId, confirmed)) return null
        val activeSocket = socket ?: return null
        val pending = activeSocket.clearQueue.enqueue(threadId = threadId, clientId = idGenerator())
        activeSocket.sendClear(pending.clientId, pending.threadId)
        notifyChanged()
        return pending.clientId
    }

    fun handleEvent(event: SpiritChatSocketEvent) {
        when (event) {
            is SpiritChatSocketEvent.ThreadUpdated -> applyThreadUpdated(event)
            is SpiritChatSocketEvent.MessageCreated -> applyMessageCreated(event)
            is SpiritChatSocketEvent.MessageAckSuccess -> applyMessageAck(event)
            is SpiritChatSocketEvent.MessageAckError -> Unit
        }
    }

    suspend fun onGapFill() {
        load()
    }

    private fun applyThreadUpdated(event: SpiritChatSocketEvent.ThreadUpdated) {
        if (event.hidden == true) {
            socket?.clearQueue?.acknowledgeHidden(event.threadId)
            items = items.filterNot { it.threadId == event.threadId }
            unreadTotal = SpiritChatUnreadRules.totalUnread(items)
            notifyChanged()
            return
        }
        val existingIndex = items.indexOfFirst { it.threadId == event.threadId }
        if (existingIndex >= 0) {
            val current = items[existingIndex]
            val updated = current.copy(
                displayName = event.displayName ?: current.displayName,
                avatarUrl = event.avatarUrl ?: current.avatarUrl,
                peerAvailable = event.available ?: current.peerAvailable,
                text = event.text ?: current.text,
                createdAt = event.createdAt ?: current.createdAt,
                unread = (event.unread ?: current.unread).coerceAtLeast(0),
            )
            items = items.toMutableList().also { it[existingIndex] = updated }
            unreadTotal = SpiritChatUnreadRules.totalUnread(items)
            notifyChanged()
        } else if (event.peerSpiritId != null && event.displayName != null) {
            val added = SpiritChatThreadSummary(
                threadId = event.threadId,
                spiritId = event.peerSpiritId,
                displayName = event.displayName,
                avatarUrl = event.avatarUrl,
                peerAvailable = event.available ?: true,
                text = event.text.orEmpty(),
                createdAt = event.createdAt.orEmpty(),
                unread = (event.unread ?: 0).coerceAtLeast(0),
            )
            items = listOf(added) + items
            unreadTotal = SpiritChatUnreadRules.totalUnread(items)
            notifyChanged()
        }
    }

    private fun applyMessageCreated(event: SpiritChatSocketEvent.MessageCreated) {
        val index = items.indexOfFirst { it.threadId == event.threadId }
        if (index < 0) return
        val current = items[index]
        val updated = current.copy(
            text = event.text,
            createdAt = event.createdAt ?: current.createdAt,
            unread = if (event.mine) current.unread else current.unread + 1,
        )
        val reordered = items.toMutableList().also {
            it.removeAt(index)
            it.add(0, updated)
        }
        items = reordered
        unreadTotal = SpiritChatUnreadRules.totalUnread(items)
        notifyChanged()
    }

    private fun applyMessageAck(event: SpiritChatSocketEvent.MessageAckSuccess) {
        val threadId = event.threadId ?: return
        val index = items.indexOfFirst { it.threadId == threadId }
        if (index < 0) return
        val current = items[index]
        val updated = current.copy(
            displayName = event.displayName,
            avatarUrl = event.avatarUrl ?: current.avatarUrl,
            peerAvailable = event.available,
            text = event.text,
            createdAt = event.createdAt,
        )
        val reordered = items.toMutableList().also {
            it.removeAt(index)
            it.add(0, updated)
        }
        items = reordered
        notifyChanged()
    }

    private fun dedupeByThreadId(source: List<SpiritChatThreadSummary>): List<SpiritChatThreadSummary> {
        val byId = LinkedHashMap<UUID, SpiritChatThreadSummary>()
        source.forEach { item -> byId.putIfAbsent(item.threadId, item) }
        return byId.values.toList()
    }

    private fun notifyChanged() {
        _updates.value += 1
    }
}
