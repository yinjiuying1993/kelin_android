package com.kelin.app.data.social

import com.kelin.app.domain.model.VisitCardBox
import com.kelin.app.domain.model.VisitCardDetail
import com.kelin.app.domain.model.VisitCardError
import com.kelin.app.domain.model.VisitCardPage
import com.kelin.app.domain.model.VisitCardReply
import com.kelin.app.domain.model.VisitCardReplyDraft
import com.kelin.app.domain.model.VisitCardWrite
import java.util.UUID

interface VisitCardService {
    suspend fun list(
        box: VisitCardBox,
        cursor: String? = null,
        limit: Int = 20,
    ): VisitCardPage

    suspend fun detail(cardId: UUID): VisitCardDetail

    suspend fun markRead(cardId: UUID): UUID

    suspend fun reply(
        cardId: UUID,
        draft: VisitCardReplyDraft,
        clientId: UUID,
    ): VisitCardReply

    suspend fun replyWithMedia(
        cardId: UUID,
        write: VisitCardWrite,
        clientId: UUID,
    ): VisitCardReply = reply(
        cardId = cardId,
        draft = VisitCardReplyDraft(
            body = write.body.orEmpty(),
            replyTitle = write.replyTitle,
        ),
        clientId = clientId,
    )
}

class FakeVisitCardService(
    private val listFactory: (VisitCardBox) -> VisitCardPage,
    private val detailFactory: (UUID) -> VisitCardDetail,
    private val replyFactory: (UUID, VisitCardReplyDraft, UUID) -> VisitCardReply,
) : VisitCardService {
    private val seenReply = mutableMapOf<UUID, Pair<String, VisitCardReply>>()

    var lastPath: String? = null
        private set

    var lastBox: VisitCardBox? = null
        private set

    var callCount: Int = 0
        private set

    var failWith: VisitCardError? = null

    override suspend fun list(
        box: VisitCardBox,
        cursor: String?,
        limit: Int,
    ): VisitCardPage {
        callCount += 1
        lastPath = VisitCardPaths.listPath(box, limit, cursor)
        lastBox = box
        failWith?.let { throw it }
        return listFactory(box)
    }

    override suspend fun detail(cardId: UUID): VisitCardDetail {
        callCount += 1
        lastPath = VisitCardPaths.detailPath(cardId)
        failWith?.let { throw it }
        return detailFactory(cardId)
    }

    override suspend fun markRead(cardId: UUID): UUID {
        callCount += 1
        lastPath = VisitCardPaths.readPath(cardId)
        failWith?.let { throw it }
        return cardId
    }

    override suspend fun reply(
        cardId: UUID,
        draft: VisitCardReplyDraft,
        clientId: UUID,
    ): VisitCardReply {
        callCount += 1
        lastPath = VisitCardPaths.replyPath(cardId)
        val body = VisitCardPaths.replyBody(clientId, draft)
        require(body.body == draft.body)
        val existing = seenReply[clientId]
        if (existing != null) {
            require(existing.first == draft.body) { "client_id reused with a different reply" }
            return existing.second
        }
        failWith?.let { throw it }
        val reply = replyFactory(cardId, draft, clientId)
        seenReply[clientId] = draft.body to reply
        return reply
    }
}
