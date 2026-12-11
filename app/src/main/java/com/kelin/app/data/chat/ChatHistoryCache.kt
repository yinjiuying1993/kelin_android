package com.kelin.app.data.chat

import com.kelin.app.domain.model.ChatMessage
import com.kelin.app.domain.model.MessagesPage
import com.kelin.app.domain.rules.ChatHistoryRules
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

interface ChatMessageStore {
    suspend fun read(accountId: UUID): List<ChatMessage>
    suspend fun replace(accountId: UUID, messages: List<ChatMessage>)
    suspend fun clear(accountId: UUID)
}

/** Account-scoped message cache. Preview and unit callers can still use the in-memory default. */
class ChatHistoryCache(private val store: ChatMessageStore = MemoryChatMessageStore()) {
    suspend fun loadCachedMessages(accountUserId: UUID): List<ChatMessage> =
        ChatHistoryRules.presentableMessages(store.read(accountUserId))

    suspend fun persistMessages(
        messages: List<ChatMessage>,
        accountUserId: UUID,
    ) {
        store.replace(accountUserId, ChatHistoryRules.presentableMessages(messages))
    }

    fun mergeRemotePage(
        cached: List<ChatMessage>,
        page: MessagesPage,
    ): List<ChatMessage> =
        ChatHistoryRules.merge(existing = cached, remote = page.items)

    suspend fun clear(accountUserId: UUID) = store.clear(accountUserId)
}

private class MemoryChatMessageStore : ChatMessageStore {
    private val byAccount = ConcurrentHashMap<UUID, List<ChatMessage>>()

    override suspend fun read(accountId: UUID): List<ChatMessage> = byAccount[accountId].orEmpty()
    override suspend fun replace(accountId: UUID, messages: List<ChatMessage>) {
        byAccount[accountId] = messages
    }

    override suspend fun clear(accountId: UUID) {
        byAccount.remove(accountId)
    }
}
