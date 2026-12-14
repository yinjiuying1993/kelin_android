package com.kelin.app.data.spiritchat

import java.util.UUID

data class PendingSpiritChatSend(
    val clientId: UUID,
    val peerSpiritId: UUID,
    val text: String,
)

data class PendingSpiritChatClear(
    val clientId: UUID,
    val threadId: UUID,
)

/**
 * Tracks unacknowledged `message.send` frames by `clientId` for 10s periodic resend
 * and reconnect flush, until a matching `message.ack` (`event_id == client_id`) arrives.
 */
class SpiritChatSendQueue {
    private val pending = LinkedHashMap<UUID, PendingSpiritChatSend>()

    @Synchronized
    fun enqueue(peerSpiritId: UUID, text: String, clientId: UUID = UUID.randomUUID()): PendingSpiritChatSend {
        val item = PendingSpiritChatSend(clientId = clientId, peerSpiritId = peerSpiritId, text = text)
        pending[clientId] = item
        return item
    }

    @Synchronized
    fun get(clientId: UUID): PendingSpiritChatSend? = pending[clientId]

    @Synchronized
    fun acknowledge(eventId: UUID): PendingSpiritChatSend? = pending.remove(eventId)

    @Synchronized
    fun remove(clientId: UUID): PendingSpiritChatSend? = pending.remove(clientId)

    @Synchronized
    fun all(): List<PendingSpiritChatSend> = pending.values.toList()

    @Synchronized
    fun isEmpty(): Boolean = pending.isEmpty()
}

/**
 * Tracks unacknowledged `thread.clear` frames deduplicated by `threadId`.
 * Resent every 10s and on reconnect until `thread.updated` with `hidden == true` arrives.
 */
class SpiritChatClearQueue {
    private val byThread = LinkedHashMap<UUID, PendingSpiritChatClear>()

    @Synchronized
    fun enqueue(threadId: UUID, clientId: UUID = UUID.randomUUID()): PendingSpiritChatClear {
        val existing = byThread[threadId]
        if (existing != null) return existing
        val created = PendingSpiritChatClear(clientId = clientId, threadId = threadId)
        byThread[threadId] = created
        return created
    }

    @Synchronized
    fun acknowledgeHidden(threadId: UUID): PendingSpiritChatClear? = byThread.remove(threadId)

    @Synchronized
    fun all(): List<PendingSpiritChatClear> = byThread.values.toList()

    @Synchronized
    fun contains(threadId: UUID): Boolean = threadId in byThread

    @Synchronized
    fun isEmpty(): Boolean = byThread.isEmpty()
}

/**
 * Ensures `thread.read` is sent at most once per thread per WebSocket connection,
 * and automatically allows resend after a reconnect.
 */
class SpiritChatReadGate {
    private val sentInConnection = LinkedHashSet<UUID>()

    @Synchronized
    fun shouldSend(threadId: UUID): Boolean = threadId !in sentInConnection

    @Synchronized
    fun markSent(threadId: UUID) {
        sentInConnection += threadId
    }

    @Synchronized
    fun resetForReconnect() {
        sentInConnection.clear()
    }
}
