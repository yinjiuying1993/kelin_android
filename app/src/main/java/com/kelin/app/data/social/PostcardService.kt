package com.kelin.app.data.social

import com.kelin.app.domain.model.PostcardError
import com.kelin.app.domain.model.PostcardPage
import com.kelin.app.domain.model.PostcardReadResult
import com.kelin.app.domain.model.SessionPatch
import java.util.UUID

interface PostcardService {
    suspend fun listPostcards(
        unreadOnly: Boolean = true,
        cursor: String? = null,
        limit: Int = 30,
    ): PostcardPage

    suspend fun markRead(
        postcardId: UUID,
        clientId: UUID,
    ): PostcardReadResult
}

class FakePostcardService(
    private val listFactory: (Boolean, String?, Int) -> PostcardPage = { _, _, _ ->
        PostcardPage(
            items = emptyList(),
            nextCursor = null,
            hasMore = false,
            snapshotAt = "2026-09-10T08:00:00Z",
        )
    },
    private val readFactory: (UUID, UUID) -> PostcardReadResult = { postcardId, _ ->
        PostcardReadResult(
            postcardId = postcardId,
            readAt = "2026-09-10T08:05:00Z",
            patch = SessionPatch(snapshotVersion = 2),
        )
    },
) : PostcardService {
    var lastPath: String? = null
        private set

    var lastReadClientId: UUID? = null
        private set

    var callCount: Int = 0
        private set

    var failWith: PostcardError? = null

    override suspend fun listPostcards(
        unreadOnly: Boolean,
        cursor: String?,
        limit: Int,
    ): PostcardPage {
        callCount += 1
        lastPath = PostcardPaths.listPath(unreadOnly = unreadOnly, cursor = cursor, limit = limit)
        failWith?.let { throw it }
        return listFactory(unreadOnly, cursor, limit)
    }

    override suspend fun markRead(
        postcardId: UUID,
        clientId: UUID,
    ): PostcardReadResult {
        callCount += 1
        lastPath = PostcardPaths.readPath(postcardId)
        lastReadClientId = clientId
        failWith?.let { throw it }
        return readFactory(postcardId, clientId)
    }
}
