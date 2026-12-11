package com.kelin.app.data.chat

import com.kelin.app.domain.model.ChatContext
import com.kelin.app.domain.model.ChatMessage
import com.kelin.app.domain.model.ChatMessageStatus
import com.kelin.app.domain.model.ChatMutationError
import com.kelin.app.domain.model.ChatRole
import com.kelin.app.domain.model.ChatSessionOverlay
import com.kelin.app.domain.model.ChatSource
import com.kelin.app.domain.model.ChatTurnResource
import com.kelin.app.domain.model.ChatTurnResult
import com.kelin.app.domain.model.ChatUsage
import com.kelin.app.domain.model.MessagesPage
import com.kelin.app.domain.model.SessionPatch
import com.kelin.app.domain.rules.ChatOutboundRules
import java.util.UUID

interface ChatService {
    suspend fun sendMessage(
        clientMessageId: UUID,
        content: String,
        context: ChatContext,
        source: ChatSource,
        overlay: ChatSessionOverlay,
    ): ChatTurnResult
}

interface MessagesService {
    suspend fun fetchMessages(
        cursor: String? = null,
        limit: Int = 30,
    ): MessagesPage
}

/**
 * In-memory gateway for JVM tests.
 * Overlay is accepted but never placed on the wire body (parity with iOS `_ = overlay`).
 */
class FakeChatService(
    private val resultFactory: (UUID, String) -> ChatTurnResult = Companion::defaultTurn,
) : ChatService {
    private val seen = mutableMapOf<UUID, Pair<String, ChatTurnResult>>()

    var lastPath: String? = null
        private set

    var lastClientMessageId: UUID? = null
        private set

    var lastContent: String? = null
        private set

    var lastSource: ChatSource? = null
        private set

    var lastOverlay: ChatSessionOverlay? = null
        private set

    /** Always false: request body builders never include overlay fields. */
    var lastRequestHadOverlayField: Boolean = false
        private set

    var callCount: Int = 0
        private set

    var nextSnapshotVersion: Int = 2

    var failWith: ChatMutationError? = null

    override suspend fun sendMessage(
        clientMessageId: UUID,
        content: String,
        context: ChatContext,
        source: ChatSource,
        overlay: ChatSessionOverlay,
    ): ChatTurnResult {
        callCount += 1
        lastPath = ChatPaths.CREATE_PATH
        lastClientMessageId = clientMessageId
        lastContent = content
        lastSource = source
        lastOverlay = overlay
        lastRequestHadOverlayField = false
        val trimmed = try {
            ChatOutboundRules.validateContent(content)
        } catch (_: IllegalArgumentException) {
            throw ChatMutationError.InvalidInput
        }
        // Touch path body builder so tests can assert overlay is absent from wire.
        ChatPaths.createBody(
            clientMessageId = clientMessageId,
            content = trimmed,
            context = context,
            source = source,
        )
        val existing = seen[clientMessageId]
        if (existing != null) {
            require(existing.first == trimmed) { "client_message_id reused with different content" }
            return existing.second
        }
        failWith?.let { throw it }
        val result = resultFactory(clientMessageId, trimmed).let { turn ->
            turn.copy(patch = turn.patch.copy(snapshotVersion = nextSnapshotVersion))
        }
        seen[clientMessageId] = trimmed to result
        return result
    }

    companion object {
        fun defaultTurn(
            clientMessageId: UUID,
            content: String,
        ): ChatTurnResult {
            val spiritId = UUID.fromString("10000000-0000-4000-8000-000000000002")
            val userId = UUID.fromString("10000000-0000-4000-8000-000000000001")
            val windowId = UUID.fromString("40000000-0000-4000-8000-000000000001")
            val createdAt = "2026-09-10T08:00:02Z"
            return ChatTurnResult(
                resource = ChatTurnResource(
                    userMessage = ChatMessage(
                        id = userId,
                        clientId = clientMessageId,
                        role = ChatRole.USER,
                        content = content,
                        source = ChatSource.TEXT,
                        status = ChatMessageStatus.ACCEPTED,
                        createdAt = createdAt,
                    ),
                    spiritMessage = ChatMessage(
                        id = spiritId,
                        clientId = spiritId,
                        role = ChatRole.SPIRIT,
                        content = "雨下得大的时候，屋檐下会很安静。",
                        source = ChatSource.TEXT,
                        status = ChatMessageStatus.GENERATED,
                        createdAt = createdAt,
                    ),
                    conversationWindowId = windowId,
                    shouldExtract = false,
                    usage = ChatUsage(inputUnits = 12, outputUnits = 8),
                    generationSource = "stub",
                ),
                patch = SessionPatch(snapshotVersion = 2),
            )
        }
    }
}

class FakeMessagesService(
    private val pages: MutableList<MessagesPage> = mutableListOf(),
) : MessagesService {
    var lastPath: String? = null
        private set

    var callCount: Int = 0
        private set

    var failWith: ChatMutationError? = null

    fun enqueue(page: MessagesPage) {
        pages += page
    }

    override suspend fun fetchMessages(
        cursor: String?,
        limit: Int,
    ): MessagesPage {
        callCount += 1
        lastPath = ChatPaths.messagesPath(limit = limit, cursor = cursor)
        failWith?.let { throw it }
        if (pages.isEmpty()) {
            return MessagesPage(
                items = emptyList(),
                nextCursor = null,
                hasMore = false,
                snapshotAt = null,
            )
        }
        return pages.removeAt(0)
    }
}
