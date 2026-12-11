package com.kelin.app.domain.rules

import com.kelin.app.domain.model.ChatMessage
import com.kelin.app.domain.model.ChatMessageStatus
import com.kelin.app.domain.model.ChatRole
import com.kelin.app.domain.model.QuotaUsage

/**
 * A7-T06 voice admission. Cancel, short hold, and empty ASR never enter the send queue.
 * TTS speaks only an already stored spirit reply. No local extract, no Bailian.
 */
object VoiceRules {
    const val MIN_HOLD_SECONDS: Double = 0.8
    const val MAX_HOLD_SECONDS: Double = 30.0
    const val CANCEL_DISTANCE_DP: Float = 80f

    fun willCancel(verticalTranslationDp: Float): Boolean =
        verticalTranslationDp <= -CANCEL_DISTANCE_DP

    fun shouldDiscard(durationSeconds: Double): Boolean =
        durationSeconds < MIN_HOLD_SECONDS

    fun shouldAutoStop(durationSeconds: Double): Boolean =
        durationSeconds >= MAX_HOLD_SECONDS

    /**
     * Same chat queue as text, but only after a real transcript.
     * Cancelled, too short, or blank recognition stays out.
     */
    fun shouldEnqueue(
        durationSeconds: Double,
        transcript: String?,
        cancelled: Boolean,
    ): Boolean {
        if (cancelled) return false
        if (shouldDiscard(durationSeconds)) return false
        if (transcript.isNullOrBlank()) return false
        return true
    }

    fun canSpeak(message: ChatMessage): Boolean =
        message.role == ChatRole.SPIRIT &&
            message.status == ChatMessageStatus.GENERATED &&
            message.content.isNotBlank()

    fun spokenText(message: ChatMessage): String? =
        if (canSpeak(message)) message.content else null

    fun isTtsQuotaExhausted(quotas: List<QuotaUsage>?): Boolean {
        val tts = quotas?.firstOrNull { it.capability == "tts" } ?: return false
        return tts.limit > 0 && tts.used >= tts.limit
    }
}

object SpeechSettlementBan {
    fun callBailian(): Nothing =
        error("client must not call Bailian; ASR/TTS stay on the server adapter")

    fun extractLocally(windowId: String): Nothing =
        error("client must not run extract locally (window=$windowId)")

    fun inventSpiritBubble(content: String): Nothing =
        error("model failure must not insert a local spirit bubble (content=$content)")

    fun enqueueDiscardedVoice(): Nothing =
        error("cancelled, short, or empty ASR must not enter the send queue")
}
