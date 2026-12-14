package com.kelin.app.feature.spiritchat

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.core.session.SessionSnapshotReader
import com.kelin.app.data.spiritchat.SpiritChatService
import com.kelin.app.data.spiritchat.SpiritChatSocket
import com.kelin.app.data.spiritchat.SpiritChatSocketListener
import com.kelin.app.domain.model.SpiritChatMessage
import com.kelin.app.domain.model.SpiritChatSocketEvent
import com.kelin.app.domain.rules.SpiritChatSendRules
import com.kelin.app.domain.rules.V3SpiritGateRules
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/**
 * State model for a single Spirit Chat conversation (`SpiritChatViewModel`).
 * Opens via `GET /spirit-chats/by-spirit/{spirit_id}?limit=30`, loads history via
 * `GET /spirit-chats/{thread_id}/messages?limit=30`, sends over WebSocket `message.send`,
 * deduplicates by `id`/`seq`/`pendingClientId`, and enforces replay/rollback rules on `message.ack`.
 */
class SpiritChatModel(
    val peerSpiritId: UUID,
    private val session: SessionSnapshotReader,
    private val service: SpiritChatService,
    private val socket: SpiritChatSocket? = null,
    initialDisplayName: String = "",
    private val idGenerator: () -> UUID = UUID::randomUUID,
    var isOffline: Boolean = false,
) {
    var threadId: UUID? = null
        private set

    var displayName: String = initialDisplayName
        private set

    var avatarUrl: String? = null
        private set

    var ownDisplayName: String = ""
        private set

    var ownAvatarUrl: String? = null
        private set

    var peerAvailable: Boolean = true
        private set

    var missing: Boolean = false
        private set

    var messages: List<SpiritChatMessage> = emptyList()
        private set

    var hasMore: Boolean = false
        private set

    var nextCursor: String? = null
        private set

    var draftText: String = ""

    var isLoading: Boolean = false
        private set

    var isLoadingOlder: Boolean = false
        private set

    var loadError: AppError? = null
        private set

    var olderFailed: AppError? = null
        private set

    var sendErrorMessage: String? = null
        private set

    var suspended: Boolean = false
        private set

    var isVisible: Boolean = true

    val canSend: Boolean
        get() = !missing && peerAvailable && !isOffline && !suspended &&
            V3SpiritGateRules.hasSpirit(session.snapshot) &&
            SpiritChatSendRules.canSend(draftText)

    private val _updates = MutableStateFlow(0)
    val updates: StateFlow<Int> = _updates.asStateFlow()

    private val socketListener = object : SpiritChatSocketListener {
        override fun onEvent(event: SpiritChatSocketEvent) {
            handleEvent(event)
        }

        override fun onConnected(isReconnect: Boolean) {
            if (isReconnect) {
                sendReadIfVisible()
            } else {
                sendReadIfVisible()
            }
            notifyChanged()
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

    fun updateDraft(raw: String) {
        draftText = SpiritChatSendRules.clampInput(raw)
        notifyChanged()
    }

    suspend fun load() {
        if (!V3SpiritGateRules.hasSpirit(session.snapshot)) {
            messages = emptyList()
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
            val opened = service.openBySpirit(peerSpiritId)
            missing = false
            threadId = opened.threadId
            peerAvailable = opened.peerAvailable
            displayName = opened.displayName
            avatarUrl = opened.avatarUrl
            ownDisplayName = opened.ownDisplayName
            ownAvatarUrl = opened.ownAvatarUrl
            messages = SpiritChatSendRules.mergeMessages(messages, opened.messages)
            hasMore = opened.hasMore && !opened.nextCursor.isNullOrEmpty()
            nextCursor = opened.nextCursor

            val activeThreadId = opened.threadId
            if (activeThreadId != null) {
                val page = service.listMessages(activeThreadId, cursor = null)
                messages = SpiritChatSendRules.mergeMessages(messages, page.items)
                hasMore = page.hasMore && !page.nextCursor.isNullOrEmpty()
                nextCursor = page.nextCursor
                sendReadIfVisible()
            }
            loadError = null
        } catch (error: ApiRequestException) {
            if (error.error == AppError.NotFound) {
                missing = true
                peerAvailable = false
            }
            loadError = error.error
        } finally {
            isLoading = false
            notifyChanged()
        }
    }

    suspend fun loadOlder() {
        val activeThreadId = threadId ?: return
        val cursor = nextCursor
        if (!hasMore || cursor.isNullOrEmpty() || isLoadingOlder || isLoading) return
        if (isOffline) {
            olderFailed = AppError.NetworkUnavailable
            notifyChanged()
            return
        }
        isLoadingOlder = true
        olderFailed = null
        notifyChanged()
        try {
            val page = service.listMessages(activeThreadId, cursor = cursor)
            messages = SpiritChatSendRules.mergeMessages(messages, page.items)
            hasMore = page.hasMore && !page.nextCursor.isNullOrEmpty()
            nextCursor = page.nextCursor
            olderFailed = null
        } catch (error: ApiRequestException) {
            olderFailed = error.error
        } finally {
            isLoadingOlder = false
            notifyChanged()
        }
    }

    fun send(rawText: String = draftText): UUID? {
        if (missing || !peerAvailable || isOffline || suspended) return null
        if (!V3SpiritGateRules.hasSpirit(session.snapshot)) return null
        val text = SpiritChatSendRules.normalizedTextOrNull(rawText) ?: return null
        val clientId = idGenerator()
        socket?.sendQueue?.enqueue(peerSpiritId = peerSpiritId, text = text, clientId = clientId)
        val pending = SpiritChatMessage(
            id = null,
            seq = null,
            mine = true,
            text = text,
            createdAt = null,
            pendingClientId = clientId,
        )
        messages = SpiritChatSendRules.mergeMessages(messages, listOf(pending))
        draftText = ""
        sendErrorMessage = null
        socket?.sendMessage(clientId = clientId, peerSpiritId = peerSpiritId, text = text)
        notifyChanged()
        return clientId
    }

    fun sendReadIfVisible() {
        val activeThreadId = threadId ?: return
        if (!isVisible) return
        socket?.sendRead(activeThreadId)
    }

    fun handleEvent(event: SpiritChatSocketEvent) {
        when (event) {
            is SpiritChatSocketEvent.MessageAckSuccess -> handleAckSuccess(event)
            is SpiritChatSocketEvent.MessageAckError -> handleAckError(event)
            is SpiritChatSocketEvent.MessageCreated -> handleMessageCreated(event)
            is SpiritChatSocketEvent.ThreadUpdated -> handleThreadUpdated(event)
        }
    }

    suspend fun onGapFill() {
        load()
    }

    private fun handleAckSuccess(event: SpiritChatSocketEvent.MessageAckSuccess) {
        val hasPending = messages.any { it.pendingClientId == event.eventId }
        if (!hasPending && event.peerSpiritId != peerSpiritId && event.threadId != threadId) return

        socket?.sendQueue?.acknowledge(event.eventId)
        if (event.threadId != null) {
            threadId = event.threadId
        }
        displayName = event.displayName
        avatarUrl = event.avatarUrl ?: avatarUrl
        peerAvailable = event.available
        val confirmed = SpiritChatMessage(
            id = event.messageId,
            seq = event.seq,
            mine = true,
            text = event.text,
            createdAt = event.createdAt,
            pendingClientId = event.eventId,
        )
        messages = SpiritChatSendRules.mergeMessages(
            existing = messages.filterNot { it.pendingClientId == event.eventId },
            incoming = listOf(confirmed),
        )
        sendErrorMessage = null
        sendReadIfVisible()
        notifyChanged()
    }

    private fun handleAckError(event: SpiritChatSocketEvent.MessageAckError) {
        val pendingInMessages = messages.firstOrNull { it.pendingClientId == event.eventId }
        val queued = socket?.sendQueue?.get(event.eventId)
        if (pendingInMessages == null && queued == null) return

        if (SpiritChatSendRules.replays(event.code)) {
            val text = queued?.text ?: pendingInMessages?.text ?: return
            socket?.sendMessage(clientId = event.eventId, peerSpiritId = peerSpiritId, text = text)
            notifyChanged()
            return
        }

        socket?.sendQueue?.remove(event.eventId)
        val failedText = queued?.text ?: pendingInMessages?.text.orEmpty()
        messages = messages.filterNot { it.pendingClientId == event.eventId }
        if (draftText.isBlank() && failedText.isNotEmpty()) {
            draftText = failedText
        }
        if (SpiritChatSendRules.isSpiritUnavailable(event.code)) {
            peerAvailable = false
        }
        sendErrorMessage = SpiritChatSendRules.errorMessage(event.code)
        notifyChanged()
    }

    private fun handleMessageCreated(event: SpiritChatSocketEvent.MessageCreated) {
        if (event.threadId != threadId) return
        val incoming = SpiritChatMessage(
            id = event.messageId,
            seq = event.seq,
            mine = event.mine,
            text = event.text,
            createdAt = event.createdAt,
            pendingClientId = null,
        )
        messages = SpiritChatSendRules.mergeMessages(messages, listOf(incoming))
        if (!event.mine) {
            sendReadIfVisible()
        }
        notifyChanged()
    }

    private fun handleThreadUpdated(event: SpiritChatSocketEvent.ThreadUpdated) {
        if (event.threadId != threadId) return
        event.displayName?.let { displayName = it }
        event.avatarUrl?.let { avatarUrl = it }
        event.ownAvatarUrl?.let { ownAvatarUrl = it }
        event.available?.let { peerAvailable = it }
        notifyChanged()
    }

    private fun notifyChanged() {
        _updates.value += 1
    }

    companion object {
        const val MISSING_COPY: String = "找不到这场对话"
    }
}
