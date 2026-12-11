package com.kelin.app.data.spiritchat

import com.kelin.app.domain.rules.SpiritChatSendRules
import java.net.URI
import java.net.URLEncoder
import java.util.UUID

/** Paths under `/api/v1` for Spirit Chat HTTP endpoints, plus full WebSocket path. */
object SpiritChatPaths {
    const val THREADS: String = "/spirit-chats"
    const val STREAM_PATH: String = "/api/v1/spirit-chats/stream"

    fun listPath(
        limit: Int = SpiritChatSendRules.PAGE_LIMIT,
        cursor: String? = null,
    ): String {
        val base = "$THREADS?limit=$limit"
        return if (cursor.isNullOrEmpty()) {
            base
        } else {
            "$base&cursor=${URLEncoder.encode(cursor, Charsets.UTF_8.name())}"
        }
    }

    fun openBySpiritPath(
        spiritId: UUID,
        limit: Int = SpiritChatSendRules.PAGE_LIMIT,
    ): String = "$THREADS/by-spirit/${spiritId.toString().lowercase()}?limit=$limit"

    fun messagesPath(
        threadId: UUID,
        limit: Int = SpiritChatSendRules.PAGE_LIMIT,
        cursor: String? = null,
    ): String {
        val base = "$THREADS/${threadId.toString().lowercase()}/messages?limit=$limit"
        return if (cursor.isNullOrEmpty()) {
            base
        } else {
            "$base&cursor=${URLEncoder.encode(cursor, Charsets.UTF_8.name())}"
        }
    }

    fun streamUrl(baseUrl: URI): String {
        require(baseUrl.rawUserInfo == null && baseUrl.rawQuery == null && baseUrl.rawFragment == null) {
            "Expected an API base URL without credentials, query, or fragment"
        }
        val raw = baseUrl.toString().trimEnd('/')
        val wsBase = when {
            raw.startsWith("https://", ignoreCase = true) -> "wss://" + raw.substring("https://".length)
            raw.startsWith("http://", ignoreCase = true) -> "ws://" + raw.substring("http://".length)
            raw.startsWith("wss://", ignoreCase = true) || raw.startsWith("ws://", ignoreCase = true) -> raw
            else -> throw IllegalArgumentException("Unsupported base URL scheme for WebSocket: $raw")
        }
        return "$wsBase$STREAM_PATH"
    }
}
