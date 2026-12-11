package com.kelin.app.feature.social

import com.kelin.app.core.session.SessionSnapshotReader
import com.kelin.app.data.social.VisitCardClientIdStore
import com.kelin.app.data.social.VisitCardService
import com.kelin.app.domain.model.VisitCardBox
import com.kelin.app.domain.model.VisitCardDetail
import com.kelin.app.domain.model.VisitCardError
import com.kelin.app.domain.model.VisitCardReply
import com.kelin.app.domain.model.VisitCardRow
import com.kelin.app.domain.rules.VisitCardRules
import java.util.UUID

/**
 * Visit cards and their letters are read-only (A8-T02).
 * Reply is posted only for an open inbox card. Nothing is written into memories.
 */
class VisitCardFeatureModel(
    private val session: SessionSnapshotReader,
    private val visitCards: VisitCardService? = null,
    private val clientIds: VisitCardClientIdStore? = null,
    private val accountUserId: UUID? = null,
    var isOffline: Boolean = false,
) {
    var box: VisitCardBox = VisitCardBox.INBOX
        private set

    var cards: List<VisitCardRow> = emptyList()
        private set

    var nextCursor: String? = null
        private set

    var detail: VisitCardDetail? = null
        private set

    var replyDraft: String = ""

    var replyTitleDraft: String = ""

    var mutationError: VisitCardError? = null
        private set

    var lastReply: VisitCardReply? = null
        private set

    val snapshotVersion: Int
        get() = session.snapshotVersion

    val isEmpty: Boolean
        get() = cards.isEmpty()

    val emptyCopy: String?
        get() = if (isEmpty) VisitCardRules.EMPTY_COPY else null

    val letterText: String
        get() = detail?.row?.let(VisitCardRules::letterText).orEmpty()

    val canReply: Boolean
        get() {
            val row = detail?.row ?: return false
            return VisitCardRules.allowsReply(box, row.replyStatus) && !isOffline
        }

    suspend fun refresh(box: VisitCardBox = this.box) {
        if (isOffline) {
            mutationError = VisitCardError.OfflineBlocked
            return
        }
        this.box = box
        try {
            val page = requireService().list(box = box, cursor = null, limit = 20)
            cards = page.items
            nextCursor = page.nextCursor
            if (detail != null && cards.none { it.id == detail?.row?.id }) {
                detail = null
            }
            mutationError = null
        } catch (error: VisitCardError) {
            mutationError = error
        }
    }

    suspend fun open(cardId: UUID) {
        if (isOffline) {
            mutationError = VisitCardError.OfflineBlocked
            return
        }
        try {
            val opened = requireService().detail(cardId)
            detail = opened
            if (opened.row.unread) {
                requireService().markRead(cardId)
                detail = opened.copy(row = opened.row.copy(unread = false))
                cards = cards.map { row ->
                    if (row.id == cardId) row.copy(unread = false) else row
                }
            }
            mutationError = null
        } catch (error: VisitCardError) {
            mutationError = error
        }
    }

    suspend fun submitReply() {
        val current = detail ?: run {
            mutationError = VisitCardError.NotAllowed
            return
        }
        if (!VisitCardRules.allowsReply(box, current.row.replyStatus)) {
            mutationError = VisitCardError.NotAllowed
            return
        }
        val draft = try {
            VisitCardRules.validateReply(replyDraft, replyTitleDraft)
        } catch (_: IllegalArgumentException) {
            mutationError = VisitCardError.InvalidInput
            return
        }
        if (isOffline) {
            mutationError = VisitCardError.OfflineBlocked
            return
        }
        val cardId = current.row.id
        try {
            val clientId = resolveClientId(cardId)
            val reply = requireService().reply(cardId, draft, clientId)
            lastReply = reply
            detail = current.copy(
                row = current.row.copy(
                    replyStatus = reply.status,
                    replyTitle = reply.replyTitle,
                ),
                reply = reply,
            )
            cards = cards.map { row ->
                if (row.id == cardId) {
                    row.copy(replyStatus = reply.status, replyTitle = reply.replyTitle)
                } else {
                    row
                }
            }
            replyDraft = ""
            replyTitleDraft = ""
            forgetClientId(cardId)
            mutationError = null
        } catch (error: VisitCardError) {
            mutationError = error
        }
    }

    private fun resolveClientId(cardId: UUID): UUID {
        val store = clientIds
        val account = accountUserId
        if (store != null && account != null) {
            return store.clientId(cardId, account)
        }
        return UUID.randomUUID()
    }

    private fun forgetClientId(cardId: UUID) {
        val store = clientIds ?: return
        val account = accountUserId ?: return
        store.forget(cardId, account)
    }

    private fun requireService(): VisitCardService =
        visitCards ?: error("VisitCardService required")
}
