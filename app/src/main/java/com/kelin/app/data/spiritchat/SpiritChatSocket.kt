package com.kelin.app.data.spiritchat

import com.kelin.app.data.network.AccessTokenProvider
import com.kelin.app.domain.model.SpiritChatSocketEvent
import com.kelin.app.domain.rules.SpiritChatCloseRules
import com.kelin.app.domain.rules.SpiritChatSendRules
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.net.URI
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList

interface SpiritChatSocketListener {
    fun onEvent(event: SpiritChatSocketEvent) {}
    fun onConnected(isReconnect: Boolean) {}
    fun onSuspended() {}
}

interface SpiritChatSocket {
    val isConnected: Boolean
    val isSuspended: Boolean
    val sendQueue: SpiritChatSendQueue
    val clearQueue: SpiritChatClearQueue
    val readGate: SpiritChatReadGate

    fun connect()
    fun disconnect()
    fun sendMessage(clientId: UUID, peerSpiritId: UUID, text: String): Boolean
    fun sendRead(threadId: UUID): Boolean
    fun sendClear(clientId: UUID, threadId: UUID): Boolean
    fun flushPendingSends()
    fun flushPendingClears()
    fun addListener(listener: SpiritChatSocketListener)
    fun removeListener(listener: SpiritChatSocketListener)
}

internal data class SpiritChatStreamTransport(
    val baseUrl: URI,
    val accessToken: AccessTokenProvider,
    val http: OkHttpClient,
)

/**
 * Authenticated WebSocket client for `/api/v1/spirit-chats/stream`.
 * Handles 30s ping heartbeats, 10s resend loops for pending sends/clears,
 * token refresh on HTTP 401/403 or close 4402, suspension on non-local close 1000,
 * and exponential backoff (1s..15s) reconnect with gap-fill notification.
 */
internal class OkHttpSpiritChatSocket(
    private val transport: SpiritChatStreamTransport,
    private val isCurrentSession: () -> Boolean = { true },
    override val sendQueue: SpiritChatSendQueue = SpiritChatSendQueue(),
    override val clearQueue: SpiritChatClearQueue = SpiritChatClearQueue(),
    override val readGate: SpiritChatReadGate = SpiritChatReadGate(),
) : SpiritChatSocket {
    private val listeners = CopyOnWriteArrayList<SpiritChatSocketListener>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var activeSocket: WebSocket? = null

    @Volatile
    private var activeToken: String? = null

    @Volatile
    private var connectedOnce: Boolean = false

    @Volatile
    private var localDisconnect: Boolean = false

    @Volatile
    private var reconnectAttempt: Int = 0

    @Volatile
    override var isConnected: Boolean = false
        private set

    @Volatile
    override var isSuspended: Boolean = false
        private set

    private var heartbeatJob: Job? = null
    private var resendJob: Job? = null
    private var reconnectJob: Job? = null

    override fun connect() {
        if (!isCurrentSession()) return
        localDisconnect = false
        isSuspended = false
        if (activeSocket != null) return
        reconnectJob?.cancel()
        scope.launch { openSocket(forceRefreshToken = false) }
    }

    override fun disconnect() {
        localDisconnect = true
        isConnected = false
        heartbeatJob?.cancel()
        resendJob?.cancel()
        reconnectJob?.cancel()
        activeSocket?.close(SpiritChatCloseRules.REPLACED_CLOSE, "client_disconnect")
        activeSocket = null
    }

    fun close() {
        disconnect()
        scope.cancel()
    }

    override fun sendMessage(clientId: UUID, peerSpiritId: UUID, text: String): Boolean {
        val socket = activeSocket ?: return false
        if (!isConnected) return false
        return socket.send(SpiritChatMapper.encodeSend(clientId, peerSpiritId, text))
    }

    override fun sendRead(threadId: UUID): Boolean {
        if (!readGate.shouldSend(threadId)) return false
        val socket = activeSocket ?: return false
        if (!isConnected) return false
        val sent = socket.send(SpiritChatMapper.encodeRead(threadId))
        if (sent) readGate.markSent(threadId)
        return sent
    }

    override fun sendClear(clientId: UUID, threadId: UUID): Boolean {
        val socket = activeSocket ?: return false
        if (!isConnected) return false
        return socket.send(SpiritChatMapper.encodeClear(clientId, threadId))
    }

    override fun flushPendingSends() {
        if (!isConnected) return
        sendQueue.all().forEach { item ->
            sendMessage(item.clientId, item.peerSpiritId, item.text)
        }
    }

    override fun flushPendingClears() {
        if (!isConnected) return
        clearQueue.all().forEach { item ->
            sendClear(item.clientId, item.threadId)
        }
    }

    override fun addListener(listener: SpiritChatSocketListener) {
        listeners.addIfAbsent(listener)
    }

    override fun removeListener(listener: SpiritChatSocketListener) {
        listeners.remove(listener)
    }

    private suspend fun openSocket(forceRefreshToken: Boolean) {
        if (localDisconnect || isSuspended || !isCurrentSession()) return
        val token = resolveToken(forceRefreshToken)
        if (token.isNullOrEmpty()) {
            scheduleReconnect(refreshToken = true)
            return
        }
        activeToken = token
        val request = Request.Builder()
            .url(SpiritChatPaths.streamUrl(transport.baseUrl))
            .header("Authorization", "Bearer $token")
            .build()
        activeSocket = transport.http.newWebSocket(request, socketListener)
    }

    private suspend fun resolveToken(forceRefresh: Boolean): String? {
        val previous = activeToken
        if (forceRefresh && !previous.isNullOrEmpty()) {
            val refreshed = runCatching {
                transport.accessToken.refreshAfterUnauthorized(previous)?.trim()
            }.getOrNull()
            if (!refreshed.isNullOrEmpty()) return refreshed
        }
        return runCatching { transport.accessToken.currentAccessToken().trim() }
            .getOrNull()
            ?.takeIf { it.isNotEmpty() }
    }

    private fun startLoops() {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive && isConnected) {
                delay(SpiritChatSendRules.HEARTBEAT_INTERVAL_MS)
                activeSocket?.send(SpiritChatMapper.encodePing())
            }
        }
        resendJob?.cancel()
        resendJob = scope.launch {
            while (isActive && isConnected) {
                delay(SpiritChatSendRules.RESEND_INTERVAL_MS)
                flushPendingSends()
                flushPendingClears()
            }
        }
    }

    private fun scheduleReconnect(refreshToken: Boolean) {
        if (localDisconnect || isSuspended || !isCurrentSession()) return
        reconnectJob?.cancel()
        val delayMs = SpiritChatCloseRules.reconnectDelayMillis(reconnectAttempt)
        reconnectAttempt += 1
        reconnectJob = scope.launch {
            delay(delayMs)
            openSocket(forceRefreshToken = refreshToken)
        }
    }

    private val socketListener = object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            if (activeSocket !== webSocket) return
            val isReconnect = connectedOnce
            connectedOnce = true
            reconnectAttempt = 0
            isConnected = true
            readGate.resetForReconnect()
            startLoops()
            flushPendingSends()
            flushPendingClears()
            listeners.forEach { it.onConnected(isReconnect = isReconnect) }
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            if (activeSocket !== webSocket) return
            val event = SpiritChatMapper.decodeSocketEvent(text) ?: return
            when (event) {
                is SpiritChatSocketEvent.MessageAckSuccess -> sendQueue.acknowledge(event.eventId)
                is SpiritChatSocketEvent.ThreadUpdated -> {
                    if (event.hidden == true) {
                        clearQueue.acknowledgeHidden(event.threadId)
                    }
                }
                else -> Unit
            }
            listeners.forEach { it.onEvent(event) }
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            if (activeSocket !== webSocket) return
            activeSocket = null
            isConnected = false
            heartbeatJob?.cancel()
            resendJob?.cancel()
            if (SpiritChatCloseRules.shouldSuspendOnClose(code, localDisconnect)) {
                isSuspended = true
                listeners.forEach { it.onSuspended() }
                return
            }
            scheduleReconnect(refreshToken = SpiritChatCloseRules.shouldRefreshTokenOnClose(code))
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            if (activeSocket !== webSocket) return
            activeSocket = null
            isConnected = false
            heartbeatJob?.cancel()
            resendJob?.cancel()
            val status = response?.code ?: 0
            scheduleReconnect(refreshToken = SpiritChatCloseRules.shouldRefreshTokenOnHttpStatus(status))
        }
    }
}
