package com.kelin.app.domain.rules

import com.kelin.app.domain.model.ChatMessage
import com.kelin.app.domain.model.ChatMessageStatus
import com.kelin.app.domain.model.ChatRole

object ChatHistoryRules {
    fun presentableMessages(messages: List<ChatMessage>): List<ChatMessage> =
        stableSort(dedupeByIdentity(messages))

    fun stableSort(messages: List<ChatMessage>): List<ChatMessage> =
        messages.sortedWith(compareBy({ it.createdAt }, { roleRank(it.role) }, { it.clientId.toString() }))

    fun dedupeByIdentity(messages: List<ChatMessage>): List<ChatMessage> {
        val deduped = mutableListOf<ChatMessage>()
        for (message in messages) {
            val index = deduped.indexOfFirst { matches(it, message) }
            if (index >= 0) {
                deduped[index] = preferredMessage(deduped[index], message)
            } else {
                deduped += message
            }
        }
        return deduped
    }

    fun merge(
        existing: List<ChatMessage>,
        remote: List<ChatMessage>,
    ): List<ChatMessage> {
        val merged = existing.toMutableList()
        for (remoteMessage in remote) {
            val index = merged.indexOfFirst { matches(it, remoteMessage) }
            if (index >= 0) {
                merged[index] = preferredMessage(merged[index], remoteMessage)
            } else {
                merged += remoteMessage
            }
        }
        return presentableMessages(merged)
    }

    fun matches(
        lhs: ChatMessage,
        rhs: ChatMessage,
    ): Boolean {
        if (lhs.id == rhs.id) return true
        return lhs.role == ChatRole.USER &&
            rhs.role == ChatRole.USER &&
            lhs.clientId == rhs.clientId
    }

    fun replyFollowing(
        reply: ChatMessage,
        sent: ChatMessage,
    ): ChatMessage {
        if (reply.createdAt > sent.createdAt) return reply
        return reply.withCreatedAt(sent.createdAt + ".001")
    }

    private fun preferredMessage(
        existing: ChatMessage,
        incoming: ChatMessage,
    ): ChatMessage {
        if (isSettled(incoming) && !isSettled(existing)) return incoming
        if (shouldPreferLocal(existing) && !isSettled(incoming)) return existing
        return incoming
    }

    private fun isSettled(message: ChatMessage): Boolean =
        message.status == ChatMessageStatus.ACCEPTED ||
            message.status == ChatMessageStatus.GENERATED

    private fun shouldPreferLocal(message: ChatMessage): Boolean =
        message.status == ChatMessageStatus.QUEUED ||
            message.status == ChatMessageStatus.SENDING ||
            message.status == ChatMessageStatus.FAILED

    private fun roleRank(role: ChatRole): Int = when (role) {
        ChatRole.USER -> 0
        ChatRole.SPIRIT -> 1
    }
}
