package com.kelin.app.domain.rules

import com.kelin.app.domain.model.ChatMessage
import com.kelin.app.domain.model.ChatMessageStatus
import com.kelin.app.domain.model.ChatRole
import com.kelin.app.domain.model.ChatSource
import com.kelin.app.domain.model.QuotaUsage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class VoiceRulesTest {
    @Test
    fun cancelShortAndEmptyStayOutOfQueue() {
        assertFalse(VoiceRules.shouldEnqueue(2.0, "你好", cancelled = true))
        assertFalse(VoiceRules.shouldEnqueue(0.2, "你好", cancelled = false))
        assertFalse(VoiceRules.shouldEnqueue(1.2, "  ", cancelled = false))
        assertFalse(VoiceRules.shouldEnqueue(1.2, null, cancelled = false))
        assertTrue(VoiceRules.shouldEnqueue(1.2, "今天还下雨了", cancelled = false))
        assertTrue(VoiceRules.willCancel(-80f))
        assertFalse(VoiceRules.willCancel(-40f))
        assertTrue(runCatching { SpeechSettlementBan.enqueueDiscardedVoice() }.isFailure)
        assertTrue(runCatching { SpeechSettlementBan.callBailian() }.isFailure)
        assertTrue(runCatching { SpeechSettlementBan.extractLocally("window") }.isFailure)
        assertTrue(runCatching { SpeechSettlementBan.inventSpiritBubble("假回复") }.isFailure)
    }

    @Test
    fun ttsReadsOnlyStoredSpiritReply() {
        val spirit = message(ChatRole.SPIRIT, ChatMessageStatus.GENERATED, "屋檐下会很安静。")
        assertEquals("屋檐下会很安静。", VoiceRules.spokenText(spirit))
        assertNull(VoiceRules.spokenText(message(ChatRole.USER, ChatMessageStatus.ACCEPTED, "你好")))
        assertNull(VoiceRules.spokenText(message(ChatRole.SPIRIT, ChatMessageStatus.QUEUED, "还没落库")))
        assertNull(VoiceRules.spokenText(message(ChatRole.SPIRIT, ChatMessageStatus.GENERATED, " ")))
        assertTrue(
            VoiceRules.isTtsQuotaExhausted(
                listOf(QuotaUsage(capability = "tts", used = 20, limit = 20, resetAt = "2026-09-12T16:00:00Z")),
            ),
        )
        assertFalse(
            VoiceRules.isTtsQuotaExhausted(
                listOf(QuotaUsage(capability = "tts", used = 1, limit = 20, resetAt = "2026-09-12T16:00:00Z")),
            ),
        )
    }

    private fun message(
        role: ChatRole,
        status: ChatMessageStatus,
        content: String,
    ): ChatMessage {
        val id = UUID.fromString("10000000-0000-4000-8000-000000000002")
        return ChatMessage(
            id = id,
            clientId = id,
            role = role,
            content = content,
            source = ChatSource.TEXT,
            status = status,
            createdAt = "2026-09-10T08:00:02Z",
        )
    }
}
