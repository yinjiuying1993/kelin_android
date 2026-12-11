package com.kelin.app.domain.rules

import com.kelin.app.domain.model.ChatMessage
import com.kelin.app.domain.model.ChatMessageStatus
import com.kelin.app.domain.model.ChatRole
import com.kelin.app.domain.model.ChatSource
import java.util.UUID

/** A7-T05 outbound queue: max 3 pending; one in-flight at a time. */
object ChatOutboundRules {
    const val MAX_QUEUED: Int = 3
    const val MAX_CONTENT_LENGTH: Int = 4_000

    fun canAcceptSubmission(messages: List<ChatMessage>): Boolean =
        queuedUserMessageCount(messages) < MAX_QUEUED

    fun queuedUserMessageCount(messages: List<ChatMessage>): Int =
        messages.count { it.role == ChatRole.USER && it.status == ChatMessageStatus.QUEUED }

    fun hasInFlight(messages: List<ChatMessage>): Boolean =
        messages.any { it.role == ChatRole.USER && it.status == ChatMessageStatus.SENDING }

    fun normalizeInterruptedOutbound(messages: List<ChatMessage>): List<ChatMessage> =
        messages.map { message ->
            if (message.role == ChatRole.USER && message.status == ChatMessageStatus.SENDING) {
                message.withStatus(ChatMessageStatus.QUEUED)
            } else {
                message
            }
        }

    fun nextSendableMessage(messages: List<ChatMessage>): ChatMessage? =
        ChatHistoryRules.stableSort(messages).firstOrNull {
            it.role == ChatRole.USER && it.status == ChatMessageStatus.QUEUED
        }

    fun validateContent(raw: String): String {
        val trimmed = raw.trim()
        require(trimmed.isNotEmpty()) { "chat content empty" }
        require(trimmed.length <= MAX_CONTENT_LENGTH) {
            "chat content must be ≤ $MAX_CONTENT_LENGTH"
        }
        return trimmed
    }

    fun makeOutboundUserMessage(
        clientMessageId: UUID,
        content: String,
        createdAt: String,
        source: ChatSource = ChatSource.TEXT,
        status: ChatMessageStatus = ChatMessageStatus.QUEUED,
    ): ChatMessage =
        ChatMessage(
            id = clientMessageId,
            clientId = clientMessageId,
            role = ChatRole.USER,
            content = content,
            source = source,
            status = status,
            createdAt = createdAt,
        )
}
