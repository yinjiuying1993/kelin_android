package com.kelin.app.feature.social

import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.core.session.SessionPatchApplier
import com.kelin.app.core.session.SessionSnapshotReader
import com.kelin.app.data.social.FriendClientIdStore
import com.kelin.app.data.social.FriendDeleteService
import com.kelin.app.data.social.FriendService
import com.kelin.app.data.social.OutgoingVisitCardService
import com.kelin.app.data.social.VisitCardClientIdStore
import com.kelin.app.data.social.VisitCardService
import com.kelin.app.domain.model.Friend
import com.kelin.app.domain.model.FriendMutationError
import com.kelin.app.domain.model.VisitCardBox
import com.kelin.app.domain.model.VisitCardDetail
import com.kelin.app.domain.model.VisitCardError
import com.kelin.app.domain.model.VisitCardReplyDraft
import com.kelin.app.domain.model.VisitCardRow
import com.kelin.app.domain.rules.FriendRules
import com.kelin.app.domain.rules.VisitCardRules
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

internal object FootprintsPresentationRules {
    const val TITLE = "足迹"
    const val TAB_INBOX = "来访的留言"
    const val TAB_OUTBOX = "它访问过的"
    const val OUTGOING_TITLE = "待出门的留言卡"
    const val OUTGOING_SUBTITLE = "准备好心意 · 下次出门会自动捎上"
    const val EMPTY_TITLE = "门口还没有新的足迹"
    const val EMPTY_BODY = "当雾生夜行归来，或有其他灵体路过时，会在此留下微光与明信片。"
    const val FOOTER_COPY = "每次串门都是一次独立的遇见 · 静候回音"
    const val NO_FRIENDS_COPY = "它仍会遇到雾里的那只。"
    const val INVALID_INVITE_COPY = "邀请码不对，或不能填自己的"
    const val NOTE_LIMIT = 200

    fun visitCardErrorCopy(error: VisitCardError): String = when (error) {
        VisitCardError.OfflineBlocked -> "还没带上，再试一次"
        VisitCardError.InvalidInput -> "留言内容需要 1 到 200 字。"
        VisitCardError.NotAllowed -> "官方来访不能回，已经回家的行程也不要改。"
        VisitCardError.Unknown -> "暂时打不开这张卡片。"
        is VisitCardError.Service -> ErrorCopy.app(error.error).message
    }

    fun friendErrorCopy(error: FriendMutationError): String = when (error) {
        FriendMutationError.SelfNotAllowed, FriendMutationError.InvalidInput -> INVALID_INVITE_COPY
        FriendMutationError.OfflineBlocked -> "连不上，房间还在"
        FriendMutationError.Conflict -> "房间状态已更新，请重试。"
        FriendMutationError.Unknown -> "暂时无法完成好友操作。"
        is FriendMutationError.Service -> ErrorCopy.app(error.error).message
    }
}

internal data class FootprintsUiState(
    val selectedBox: VisitCardBox = VisitCardBox.INBOX,
    val inboxCards: List<VisitCardRow> = emptyList(),
    val outboxCards: List<VisitCardRow> = emptyList(),
    val friends: List<Friend> = emptyList(),
    val outgoingDraftText: String = "",
    val outgoingDraftReady: Boolean = false,
    val selectedDetail: VisitCardDetail? = null,
    val isLoading: Boolean = false,
    val isSavingDraft: Boolean = false,
    val isReplying: Boolean = false,
    val isMutatingFriend: Boolean = false,
    val bannerMessage: String? = null,
) {
    val visibleCards: List<VisitCardRow>
        get() = when (selectedBox) {
            VisitCardBox.INBOX -> inboxCards
            VisitCardBox.OUTBOX -> outboxCards
        }

    val hasUnreadInbox: Boolean
        get() = inboxCards.any { it.unread }
}

internal class FootprintsController(
    private val session: SessionSnapshotReader,
    private val patchApplier: SessionPatchApplier,
    private val visitCardService: VisitCardService,
    private val outgoingCardService: OutgoingVisitCardService,
    private val friendService: FriendService,
    private val friendDeleteService: FriendDeleteService,
    private val visitCardClientIds: VisitCardClientIdStore = VisitCardClientIdStore(),
    private val friendClientIds: FriendClientIdStore = FriendClientIdStore(),
    private val accountUserId: UUID,
) {
    private val _state = MutableStateFlow(FootprintsUiState())
    val state: StateFlow<FootprintsUiState> = _state.asStateFlow()

    val ownInviteCode: String
        get() = session.snapshot?.spirit?.inviteCode.orEmpty()

    suspend fun refreshAll(isOffline: Boolean) {
        if (isOffline) {
            _state.update { it.copy(bannerMessage = "连不上，房间还在") }
            return
        }
        _state.update { it.copy(isLoading = true, bannerMessage = null) }
        try {
            val inbox = visitCardService.list(box = VisitCardBox.INBOX, cursor = null, limit = 20)
            val outbox = visitCardService.list(box = VisitCardBox.OUTBOX, cursor = null, limit = 20)
            val friends = friendService.list(cursor = null, limit = 30)
            val draft = runCatching { outgoingCardService.fetchDraft() }.getOrNull()
            _state.update { current ->
                current.copy(
                    inboxCards = inbox.items,
                    outboxCards = outbox.items,
                    friends = friends.items,
                    outgoingDraftText = draft?.body.orEmpty(),
                    outgoingDraftReady = draft?.status == "ready" && !draft.body.isNullOrBlank(),
                    isLoading = false,
                )
            }
        } catch (error: VisitCardError) {
            _state.update { it.copy(isLoading = false, bannerMessage = FootprintsPresentationRules.visitCardErrorCopy(error)) }
        } catch (error: FriendMutationError) {
            _state.update { it.copy(isLoading = false, bannerMessage = FootprintsPresentationRules.friendErrorCopy(error)) }
        }
    }

    suspend fun selectBox(box: VisitCardBox, isOffline: Boolean) {
        _state.update { it.copy(selectedBox = box, bannerMessage = null) }
        if (isOffline) return
        try {
            val page = visitCardService.list(box = box, cursor = null, limit = 20)
            _state.update { current ->
                when (box) {
                    VisitCardBox.INBOX -> current.copy(inboxCards = page.items)
                    VisitCardBox.OUTBOX -> current.copy(outboxCards = page.items)
                }
            }
        } catch (error: VisitCardError) {
            _state.update { it.copy(bannerMessage = FootprintsPresentationRules.visitCardErrorCopy(error)) }
        }
    }

    suspend fun openCard(cardId: UUID, isOffline: Boolean) {
        if (isOffline) {
            _state.update { it.copy(bannerMessage = "连不上，房间还在") }
            return
        }
        try {
            val detail = visitCardService.detail(cardId)
            val updatedDetail = if (detail.row.unread) {
                runCatching { visitCardService.markRead(cardId) }
                detail.copy(row = detail.row.copy(unread = false))
            } else {
                detail
            }
            _state.update { current ->
                current.copy(
                    selectedDetail = updatedDetail,
                    inboxCards = current.inboxCards.map { if (it.id == cardId) it.copy(unread = false) else it },
                    outboxCards = current.outboxCards.map { if (it.id == cardId) it.copy(unread = false) else it },
                    bannerMessage = null,
                )
            }
        } catch (error: VisitCardError) {
            _state.update { it.copy(bannerMessage = FootprintsPresentationRules.visitCardErrorCopy(error)) }
        }
    }

    fun closeDetail() {
        _state.update { it.copy(selectedDetail = null) }
    }

    suspend fun saveOutgoingDraft(text: String, isOffline: Boolean): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || trimmed.length > FootprintsPresentationRules.NOTE_LIMIT) {
            _state.update { it.copy(bannerMessage = "留言内容需要 1 到 200 字。") }
            return false
        }
        if (isOffline) {
            _state.update { it.copy(bannerMessage = "还没带上，再试一次") }
            return false
        }
        _state.update { it.copy(isSavingDraft = true, bannerMessage = null) }
        return try {
            val saved = outgoingCardService.saveDraft(clientId = UUID.randomUUID(), body = trimmed)
            _state.update {
                it.copy(
                    isSavingDraft = false,
                    outgoingDraftText = saved.body.orEmpty(),
                    outgoingDraftReady = saved.status == "ready" && !saved.body.isNullOrBlank(),
                    bannerMessage = "留言卡已收好",
                )
            }
            true
        } catch (error: VisitCardError) {
            _state.update {
                it.copy(isSavingDraft = false, bannerMessage = FootprintsPresentationRules.visitCardErrorCopy(error))
            }
            false
        }
    }

    suspend fun clearOutgoingDraft(isOffline: Boolean): Boolean {
        if (isOffline) {
            _state.update { it.copy(bannerMessage = "还没带上，再试一次") }
            return false
        }
        _state.update { it.copy(isSavingDraft = true, bannerMessage = null) }
        return try {
            outgoingCardService.saveDraft(clientId = UUID.randomUUID(), body = null)
            _state.update {
                it.copy(
                    isSavingDraft = false,
                    outgoingDraftText = "",
                    outgoingDraftReady = false,
                    bannerMessage = "已清空待出门留言卡",
                )
            }
            true
        } catch (error: VisitCardError) {
            _state.update {
                it.copy(isSavingDraft = false, bannerMessage = FootprintsPresentationRules.visitCardErrorCopy(error))
            }
            false
        }
    }

    suspend fun submitReply(cardId: UUID, body: String, isOffline: Boolean): Boolean {
        val currentDetail = _state.value.selectedDetail
        if (currentDetail == null || !VisitCardRules.allowsReply(VisitCardBox.INBOX, currentDetail.row.replyStatus)) {
            _state.update { it.copy(bannerMessage = FootprintsPresentationRules.visitCardErrorCopy(VisitCardError.NotAllowed)) }
            return false
        }
        val draft: VisitCardReplyDraft = try {
            VisitCardRules.validateReply(body, null)
        } catch (_: IllegalArgumentException) {
            _state.update { it.copy(bannerMessage = FootprintsPresentationRules.visitCardErrorCopy(VisitCardError.InvalidInput)) }
            return false
        }
        if (isOffline) {
            _state.update { it.copy(bannerMessage = FootprintsPresentationRules.visitCardErrorCopy(VisitCardError.OfflineBlocked)) }
            return false
        }
        _state.update { it.copy(isReplying = true, bannerMessage = null) }
        return try {
            val clientId = visitCardClientIds.getOrCreateReply(accountUserId, cardId)
            val reply = visitCardService.reply(cardId = cardId, draft = draft, clientId = clientId)
            visitCardClientIds.clearReply(accountUserId, cardId)
            _state.update { current ->
                current.copy(
                    isReplying = false,
                    selectedDetail = current.selectedDetail?.copy(reply = reply),
                    bannerMessage = "回赠卡已寄出",
                )
            }
            refreshAll(isOffline = false)
            true
        } catch (error: VisitCardError) {
            _state.update {
                it.copy(isReplying = false, bannerMessage = FootprintsPresentationRules.visitCardErrorCopy(error))
            }
            false
        }
    }

    suspend fun addFriend(rawCode: String, isOffline: Boolean): Boolean {
        val selfCode = ownInviteCode
        if (FriendRules.isSelfCode(rawCode, selfCode)) {
            _state.update { it.copy(bannerMessage = FootprintsPresentationRules.INVALID_INVITE_COPY) }
            return false
        }
        val code = try {
            FriendRules.validateInviteCode(rawCode, selfCode)
        } catch (_: IllegalArgumentException) {
            _state.update { it.copy(bannerMessage = FootprintsPresentationRules.INVALID_INVITE_COPY) }
            return false
        }
        if (isOffline) {
            _state.update { it.copy(bannerMessage = "连不上，房间还在") }
            return false
        }
        _state.update { it.copy(isMutatingFriend = true, bannerMessage = null) }
        return try {
            val clientId = friendClientIds.getOrCreateAdd(accountUserId, code)
            val result = friendService.add(inviteCode = code, clientId = clientId)
            runCatching { patchApplier.applyAuthoritativePatch(result.patch) }
            friendClientIds.clearAdd(accountUserId, code)
            _state.update { current ->
                val merged = (listOf(result.friend) + current.friends.filterNot { it.friendId == result.friend.friendId })
                current.copy(
                    friends = merged,
                    isMutatingFriend = false,
                    bannerMessage = "已添加好友",
                )
            }
            true
        } catch (error: FriendMutationError) {
            _state.update {
                it.copy(isMutatingFriend = false, bannerMessage = FootprintsPresentationRules.friendErrorCopy(error))
            }
            false
        }
    }

    suspend fun removeFriend(friendId: UUID, isOffline: Boolean) {
        if (isOffline) {
            _state.update { it.copy(bannerMessage = "连不上，房间还在") }
            return
        }
        val previous = _state.value.friends
        _state.update { it.copy(friends = it.friends.filterNot { f -> f.friendId == friendId }, isMutatingFriend = true) }
        try {
            friendDeleteService.deleteFriend(friendId = friendId, clientId = UUID.randomUUID())
            _state.update { it.copy(isMutatingFriend = false, bannerMessage = "已解除好友关系") }
        } catch (error: FriendMutationError) {
            _state.update {
                it.copy(
                    friends = previous,
                    isMutatingFriend = false,
                    bannerMessage = FootprintsPresentationRules.friendErrorCopy(error),
                )
            }
        }
    }
}
