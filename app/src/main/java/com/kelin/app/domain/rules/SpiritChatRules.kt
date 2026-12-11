package com.kelin.app.domain.rules

import com.kelin.app.domain.model.SpiritChatMessage
import kotlin.math.min

/**
 * Send, error-code, reconnect, and deduplication rules for Spirit Chat.
 * Mirrors iOS `SpiritChatSendRules` and `SpiritChatSocket`.
 */
object SpiritChatSendRules {
    const val MAX_TEXT_LENGTH: Int = 500
    const val PAGE_LIMIT: Int = 30
    const val HEARTBEAT_INTERVAL_MS: Long = 30_000L
    const val RESEND_INTERVAL_MS: Long = 10_000L

    private val replayableCodes: Set<String> = setOf(
        "IDEMPOTENCY_IN_PROGRESS",
        "PROVIDER_TIMEOUT",
        "DEPENDENCY_UNAVAILABLE",
    )

    fun codePointLength(raw: String): Int = raw.codePointCount(0, raw.length)

    fun clampInput(raw: String, maxCodePoints: Int = MAX_TEXT_LENGTH): String {
        if (maxCodePoints <= 0) return ""
        if (codePointLength(raw) <= maxCodePoints) return raw
        val endIndex = raw.offsetByCodePoints(0, maxCodePoints)
        return raw.substring(0, endIndex)
    }

    fun normalizedTextOrNull(raw: String): String? {
        val trimmed = raw.trim()
        val length = codePointLength(trimmed)
        return if (length in 1..MAX_TEXT_LENGTH) trimmed else null
    }

    fun canSend(raw: String): Boolean = normalizedTextOrNull(raw) != null

    fun replays(code: String): Boolean = code in replayableCodes

    fun isSpiritUnavailable(code: String): Boolean = code == "SPIRIT_UNAVAILABLE"

    fun errorMessage(code: String): String = when (code) {
        "MODERATION_REJECTED" -> "这句话不能发"
        else -> "这次没有送出"
    }

    /**
     * Triple deduplication by server `id`, `seq`, and `pendingClientId`.
     * Confirmed messages are sorted ascending by `seq`; pending messages stay at the end.
     */
    fun mergeMessages(
        existing: List<SpiritChatMessage>,
        incoming: List<SpiritChatMessage>,
    ): List<SpiritChatMessage> {
        val confirmedById = LinkedHashMap<java.util.UUID, SpiritChatMessage>()
        val confirmedBySeq = LinkedHashMap<Int, SpiritChatMessage>()
        val pendingByClientId = LinkedHashMap<java.util.UUID, SpiritChatMessage>()

        fun accept(message: SpiritChatMessage) {
            val id = message.id
            val seq = message.seq
            val clientId = message.pendingClientId
            if (id != null && seq != null) {
                if (clientId != null) {
                    pendingByClientId.remove(clientId)
                }
                confirmedById[id] = message.copy(pendingClientId = null)
                confirmedBySeq[seq] = message.copy(pendingClientId = null)
            } else if (clientId != null) {
                if (pendingByClientId[clientId] == null) {
                    pendingByClientId[clientId] = message
                }
            }
        }

        existing.forEach(::accept)
        incoming.forEach(::accept)

        val dedupedConfirmed = LinkedHashMap<Int, SpiritChatMessage>()
        confirmedById.values.forEach { msg ->
            val seq = msg.seq ?: return@forEach
            dedupedConfirmed[seq] = msg
        }
        confirmedBySeq.forEach { (seq, msg) ->
            dedupedConfirmed.putIfAbsent(seq, msg)
        }

        val sortedConfirmed = dedupedConfirmed.values.sortedBy { it.seq ?: Int.MAX_VALUE }
        return sortedConfirmed + pendingByClientId.values
    }
}

object SpiritChatCloseRules {
    const val REPLACED_CLOSE: Int = 1000
    const val TOKEN_EXPIRED_CLOSE: Int = 4402
    const val HEARTBEAT_CLOSE: Int = 4403

    const val MIN_BACKOFF_MS: Long = 1_000L
    const val MAX_BACKOFF_MS: Long = 15_000L

    fun shouldRefreshTokenOnHttpStatus(statusCode: Int): Boolean =
        statusCode == 401 || statusCode == 403

    fun shouldSuspendOnClose(code: Int, isLocalDisconnect: Boolean): Boolean =
        code == REPLACED_CLOSE && !isLocalDisconnect

    fun shouldRefreshTokenOnClose(code: Int): Boolean =
        code == TOKEN_EXPIRED_CLOSE

    /** Exponential backoff 1s..15s (attempt 0 -> 1s, 1 -> 2s, 2 -> 4s, 3 -> 8s, 4+ -> 15s). */
    fun reconnectDelayMillis(attempt: Int): Long {
        val clamped = attempt.coerceIn(0, 10)
        val raw = MIN_BACKOFF_MS shl clamped
        return min(raw, MAX_BACKOFF_MS)
    }
}
