package com.kelin.app.feature.social

import com.kelin.app.core.error.AppError
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.core.session.SessionPatchApplier
import com.kelin.app.core.session.SessionSnapshotReader
import com.kelin.app.data.social.FakePostcardService
import com.kelin.app.data.social.FriendClientIdStore
import com.kelin.app.data.social.FriendDeleteService
import com.kelin.app.data.social.FriendService
import com.kelin.app.data.social.OutgoingVisitCardService
import com.kelin.app.data.social.PostcardService
import com.kelin.app.data.social.VisitCardClientIdStore
import com.kelin.app.data.social.VisitCardMediaUploadService
import com.kelin.app.data.social.VisitCardService
import com.kelin.app.domain.model.Friend
import com.kelin.app.domain.model.FriendMutationError
import com.kelin.app.domain.model.Postcard
import com.kelin.app.domain.model.PostcardError
import com.kelin.app.domain.model.SpiritStage
import com.kelin.app.domain.model.VisitCardBox
import com.kelin.app.domain.model.VisitCardDetail
import com.kelin.app.domain.model.VisitCardError
import com.kelin.app.domain.model.VisitCardMediaKind
import com.kelin.app.domain.model.VisitCardRow
import com.kelin.app.domain.model.VisitCardWrite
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
    const val POSTCARDS_SECTION_TITLE = "收到的明信片"
    const val NOTE_LIMIT = 200

    fun stageBadge(stage: SpiritStage): String = when (stage) {
        SpiritStage.WHELP -> "幼灵"
        SpiritStage.FORMED -> "成形"
        SpiritStage.AWAKE -> "醒觉"
    }

    fun visitCardErrorCopy(error: VisitCardError): String = when (error) {
        VisitCardError.OfflineBlocked, VisitCardError.NetworkUnavailable -> "还没带上，再试一次"
        VisitCardError.InvalidInput -> "留言内容需要 1 到 200 字，或附带一段语音 / 一张图片。"
        VisitCardError.NotAllowed, VisitCardError.Closed -> "官方来访不能回，已经回家的行程也不要改。"
        VisitCardError.Conflict -> "卡片状态已更新，请重试。"
        VisitCardError.Unknown -> "暂时打不开这张卡片。"
        is VisitCardError.Service -> if (error.error == AppError.NetworkUnavailable) {
            "还没带上，再试一次"
        } else {
            ErrorCopy.app(error.error).message
        }
    }

    fun friendErrorCopy(error: FriendMutationError): String = when (error) {
        FriendMutationError.SelfNotAllowed, FriendMutationError.InvalidInput -> INVALID_INVITE_COPY
        FriendMutationError.OfflineBlocked, FriendMutationError.NetworkUnavailable -> "连不上，房间还在"
        FriendMutationError.Conflict -> "房间状态已更新，请重试。"
        FriendMutationError.Unknown -> "暂时无法完成好友操作。"
        is FriendMutationError.Service -> ErrorCopy.app(error.error).message
    }

    fun postcardErrorCopy(error: PostcardError): String = when (error) {
        PostcardError.OfflineBlocked -> "连不上，房间还在"
        PostcardError.InvalidCursor -> "列表已更新，请重新刷新。"
        PostcardError.NotAllowed -> "当前会话已失效，请重新进入。"
        PostcardError.Unknown -> "暂时打不开这张明信片。"
        is PostcardError.Service -> ErrorCopy.app(error.error).message
    }
}

internal data class OutgoingDraftMediaState(
    val voiceKey: String? = null,
    val voiceSeconds: Int = 0,
    val voiceTitle: String = "",
    val voiceUrl: String? = null,
    val imageKey: String? = null,
    val imageTitle: String = "",
    val imageCaption: String = "",
    val imageUrl: String? = null,
)

internal data class FootprintsUiState(
    val selectedBox: VisitCardBox = VisitCardBox.INBOX,
    val inboxCards: List<VisitCardRow> = emptyList(),
    val outboxCards: List<VisitCardRow> = emptyList(),
    val postcards: List<Postcard> = emptyList(),
    val selectedPostcardId: UUID? = null,
    val friends: List<Friend> = emptyList(),
    val outgoingDraftText: String = "",
    val outgoingDraftMedia: OutgoingDraftMediaState = OutgoingDraftMediaState(),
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

    val selectedPostcard: Postcard?
        get() = selectedPostcardId?.let { id -> postcards.firstOrNull { it.id == id } }

    val hasUnreadPostcards: Boolean
        get() = postcards.any { it.isUnread }

    val hasUnreadInbox: Boolean
        get() = inboxCards.any { it.unread } || hasUnreadPostcards
}

internal data class LetterDraftSubmission(
    val body: String,
    val voiceData: ByteArray? = null,
    val voiceDurationSeconds: Double = 0.0,
    val voiceTitle: String = "",
    val existingVoiceKey: String? = null,
    val imageJpeg: ByteArray? = null,
    val imageTitle: String = "",
    val imageCaption: String = "",
    val existingImageKey: String? = null,
)

internal data class ReplyCardSubmission(
    val body: String,
    val replyTitle: String = "",
    val voiceData: ByteArray? = null,
    val voiceDurationSeconds: Double = 0.0,
    val existingVoiceKey: String? = null,
    val imageJpeg: ByteArray? = null,
    val existingImageKey: String? = null,
)

internal class FootprintsController(
    private val session: SessionSnapshotReader,
    private val patchApplier: SessionPatchApplier,
    private val visitCardService: VisitCardService,
    private val outgoingCardService: OutgoingVisitCardService,
    private val friendService: FriendService,
    private val friendDeleteService: FriendDeleteService,
    private val mediaUploadService: VisitCardMediaUploadService? = null,
    private val postcardService: PostcardService = FakePostcardService(),
    private val visitCardClientIds: VisitCardClientIdStore = VisitCardClientIdStore(),
    private val friendClientIds: FriendClientIdStore = FriendClientIdStore(),
    private val accountUserId: UUID,
) {
    private val _state = MutableStateFlow(FootprintsUiState())
    val state: StateFlow<FootprintsUiState> = _state.asStateFlow()

    val ownInviteCode: String
        get() = session.snapshot?.spirit?.inviteCode.orEmpty()

    fun rewriteMediaUrl(rawUrl: String?): String? =
        mediaUploadService?.rewriteMediaUrl(rawUrl) ?: rawUrl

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
            val postcards = fetchPostcardsWithCursorRecovery(unreadOnly = false)
            val draft = runCatching { outgoingCardService.fetchDraft() }.getOrNull()
            val draftMedia = OutgoingDraftMediaState(
                voiceKey = draft?.voiceKey,
                voiceSeconds = draft?.voiceSeconds ?: 0,
                voiceTitle = draft?.voiceTitle.orEmpty(),
                voiceUrl = draft?.voiceUrl,
                imageKey = draft?.imageKey,
                imageTitle = draft?.imageTitle.orEmpty(),
                imageCaption = draft?.imageCaption.orEmpty(),
                imageUrl = draft?.imageUrl,
            )
            val hasDraftContent = !draft?.body.isNullOrBlank() ||
                !draft?.voiceKey.isNullOrBlank() ||
                !draft?.imageKey.isNullOrBlank()
            _state.update { current ->
                val keptPostcardId = current.selectedPostcardId?.takeIf { id -> postcards.any { it.id == id } }
                current.copy(
                    inboxCards = inbox.items,
                    outboxCards = outbox.items,
                    postcards = postcards,
                    selectedPostcardId = keptPostcardId,
                    friends = friends.items,
                    outgoingDraftText = draft?.body.orEmpty(),
                    outgoingDraftMedia = draftMedia,
                    outgoingDraftReady = draft?.status == "ready" && hasDraftContent,
                    isLoading = false,
                )
            }
        } catch (error: VisitCardError) {
            _state.update { it.copy(isLoading = false, bannerMessage = FootprintsPresentationRules.visitCardErrorCopy(error)) }
        } catch (error: FriendMutationError) {
            _state.update { it.copy(isLoading = false, bannerMessage = FootprintsPresentationRules.friendErrorCopy(error)) }
        } catch (error: PostcardError) {
            _state.update { it.copy(isLoading = false, bannerMessage = FootprintsPresentationRules.postcardErrorCopy(error)) }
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

    suspend fun openPostcard(postcardId: UUID, isOffline: Boolean) {
        _state.update { it.copy(selectedPostcardId = postcardId, bannerMessage = null) }
        markPostcardRead(postcardId, isOffline = isOffline)
    }

    fun closePostcard() {
        _state.update { it.copy(selectedPostcardId = null) }
    }

    suspend fun markPostcardRead(postcardId: UUID, isOffline: Boolean): Boolean {
        val currentList = _state.value.postcards
        val index = currentList.indexOfFirst { it.id == postcardId }
        if (index < 0) return false
        val previous = currentList[index]
        if (!previous.isUnread) return true
        if (isOffline) {
            _state.update { it.copy(bannerMessage = "连不上，房间还在") }
            return false
        }
        val optimistic = previous.copy(readAt = "pending")
        _state.update { current ->
            current.copy(
                postcards = current.postcards.map { if (it.id == postcardId) optimistic else it },
                bannerMessage = null,
            )
        }
        val key = VisitCardClientIdStore.postcardReadKey(postcardId)
        val clientId = visitCardClientIds.clientIdForKey(key, accountUserId)
        return try {
            val result = postcardService.markRead(postcardId = postcardId, clientId = clientId)
            runCatching { patchApplier.applyAuthoritativePatch(result.patch) }
            visitCardClientIds.forgetKey(key, accountUserId)
            _state.update { current ->
                current.copy(
                    postcards = current.postcards.map { item ->
                        val upserted = result.upsertedPostcards.firstOrNull { it.id == item.id }
                        when {
                            upserted != null -> upserted
                            item.id == postcardId -> item.copy(readAt = result.readAt)
                            else -> item
                        }
                    },
                )
            }
            true
        } catch (error: PostcardError) {
            if (error is PostcardError.Service && error.error == AppError.IdempotencyConflict) {
                visitCardClientIds.forgetKey(key, accountUserId)
            }
            _state.update { current ->
                current.copy(
                    postcards = current.postcards.map { if (it.id == postcardId) previous else it },
                    bannerMessage = FootprintsPresentationRules.postcardErrorCopy(error),
                )
            }
            false
        }
    }

    suspend fun saveOutgoingDraft(text: String, isOffline: Boolean): Boolean =
        saveOutgoingDraft(LetterDraftSubmission(body = text), isOffline = isOffline)

    suspend fun saveOutgoingDraft(submission: LetterDraftSubmission, isOffline: Boolean): Boolean {
        val trimmedBody = submission.body.trim()
        if (trimmedBody.length > FootprintsPresentationRules.NOTE_LIMIT) {
            _state.update { it.copy(bannerMessage = "留言内容最多 200 字。") }
            return false
        }
        val hasAny = trimmedBody.isNotEmpty() ||
            submission.voiceData != null ||
            !submission.existingVoiceKey.isNullOrBlank() ||
            submission.imageJpeg != null ||
            !submission.existingImageKey.isNullOrBlank()
        if (!hasAny) {
            _state.update { it.copy(bannerMessage = FootprintsPresentationRules.visitCardErrorCopy(VisitCardError.InvalidInput)) }
            return false
        }
        if (isOffline) {
            _state.update { it.copy(bannerMessage = "还没带上，再试一次") }
            return false
        }
        _state.update { it.copy(isSavingDraft = true, bannerMessage = null) }
        return try {
            var voiceKey = submission.existingVoiceKey?.takeIf { it.isNotBlank() }
            var imageKey = submission.existingImageKey?.takeIf { it.isNotBlank() }
            if (submission.voiceData != null) {
                voiceKey = uploadMedia(
                    data = submission.voiceData,
                    kind = VisitCardMediaKind.VOICE,
                    mime = VisitCardRules.VOICE_MIME_TYPE,
                )
            }
            if (submission.imageJpeg != null) {
                imageKey = uploadMedia(
                    data = submission.imageJpeg,
                    kind = VisitCardMediaKind.IMAGE,
                    mime = VisitCardRules.IMAGE_MIME_TYPE,
                )
            }
            val write = VisitCardWrite(
                body = trimmedBody.takeIf { it.isNotEmpty() },
                voiceKey = voiceKey,
                voiceSeconds = VisitCardRules.clampVoiceSeconds(
                    durationSeconds = submission.voiceDurationSeconds,
                    hasMedia = voiceKey != null,
                ),
                voiceTitle = submission.voiceTitle.trim().take(VisitCardRules.TITLE_MAX).takeIf { it.isNotEmpty() },
                imageKey = imageKey,
                imageTitle = submission.imageTitle.trim().take(VisitCardRules.TITLE_MAX).takeIf { it.isNotEmpty() },
                imageCaption = submission.imageCaption.trim().take(VisitCardRules.IMAGE_CAPTION_MAX).takeIf { it.isNotEmpty() },
            )
            val clientId = visitCardClientIds.clientIdForKey(VisitCardClientIdStore.KEY_SAVE, accountUserId)
            val saved = outgoingCardService.saveDraftWrite(clientId = clientId, write = write)
            visitCardClientIds.forgetKey(VisitCardClientIdStore.KEY_SAVE, accountUserId)
            val savedMedia = OutgoingDraftMediaState(
                voiceKey = saved.voiceKey,
                voiceSeconds = saved.voiceSeconds ?: 0,
                voiceTitle = saved.voiceTitle.orEmpty(),
                voiceUrl = saved.voiceUrl,
                imageKey = saved.imageKey,
                imageTitle = saved.imageTitle.orEmpty(),
                imageCaption = saved.imageCaption.orEmpty(),
                imageUrl = saved.imageUrl,
            )
            val savedHasContent = !saved.body.isNullOrBlank() ||
                !saved.voiceKey.isNullOrBlank() ||
                !saved.imageKey.isNullOrBlank()
            _state.update {
                it.copy(
                    isSavingDraft = false,
                    outgoingDraftText = saved.body.orEmpty(),
                    outgoingDraftMedia = savedMedia,
                    outgoingDraftReady = saved.status == "ready" && savedHasContent,
                    bannerMessage = "已装好，静候它出发",
                )
            }
            true
        } catch (error: VisitCardError) {
            if (error is VisitCardError.Service && error.error == AppError.IdempotencyConflict) {
                visitCardClientIds.forgetKey(VisitCardClientIdStore.KEY_SAVE, accountUserId)
            }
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
            visitCardClientIds.forgetKey(VisitCardClientIdStore.KEY_SAVE, accountUserId)
            val clientId = visitCardClientIds.clientIdForKey(VisitCardClientIdStore.KEY_CLEAR, accountUserId)
            outgoingCardService.saveDraftWrite(clientId = clientId, write = VisitCardWrite())
            visitCardClientIds.forgetKey(VisitCardClientIdStore.KEY_CLEAR, accountUserId)
            _state.update {
                it.copy(
                    isSavingDraft = false,
                    outgoingDraftText = "",
                    outgoingDraftMedia = OutgoingDraftMediaState(),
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

    suspend fun submitReply(cardId: UUID, body: String, isOffline: Boolean): Boolean =
        submitReply(cardId = cardId, submission = ReplyCardSubmission(body = body), isOffline = isOffline)

    suspend fun submitReply(
        cardId: UUID,
        submission: ReplyCardSubmission,
        isOffline: Boolean,
    ): Boolean {
        val currentDetail = _state.value.selectedDetail
        if (currentDetail == null ||
            currentDetail.row.official ||
            !VisitCardRules.allowsReply(VisitCardBox.INBOX, currentDetail.row.replyStatus)
        ) {
            _state.update { it.copy(bannerMessage = FootprintsPresentationRules.visitCardErrorCopy(VisitCardError.NotAllowed)) }
            return false
        }
        val trimmedBody = submission.body.trim()
        if (trimmedBody.length > FootprintsPresentationRules.NOTE_LIMIT) {
            _state.update { it.copy(bannerMessage = FootprintsPresentationRules.visitCardErrorCopy(VisitCardError.InvalidInput)) }
            return false
        }
        val hasAny = trimmedBody.isNotEmpty() ||
            submission.voiceData != null ||
            !submission.existingVoiceKey.isNullOrBlank() ||
            submission.imageJpeg != null ||
            !submission.existingImageKey.isNullOrBlank()
        if (!hasAny) {
            _state.update { it.copy(bannerMessage = FootprintsPresentationRules.visitCardErrorCopy(VisitCardError.InvalidInput)) }
            return false
        }
        if (isOffline) {
            _state.update { it.copy(bannerMessage = FootprintsPresentationRules.visitCardErrorCopy(VisitCardError.OfflineBlocked)) }
            return false
        }
        _state.update { it.copy(isReplying = true, bannerMessage = null) }
        val replyKey = VisitCardClientIdStore.replyKey(cardId)
        return try {
            var voiceKey = submission.existingVoiceKey?.takeIf { it.isNotBlank() }
            var imageKey = submission.existingImageKey?.takeIf { it.isNotBlank() }
            if (submission.voiceData != null) {
                voiceKey = uploadMedia(
                    data = submission.voiceData,
                    kind = VisitCardMediaKind.VOICE,
                    mime = VisitCardRules.VOICE_MIME_TYPE,
                )
            }
            if (submission.imageJpeg != null) {
                imageKey = uploadMedia(
                    data = submission.imageJpeg,
                    kind = VisitCardMediaKind.IMAGE,
                    mime = VisitCardRules.IMAGE_MIME_TYPE,
                )
            }
            val write = VisitCardWrite(
                body = trimmedBody.takeIf { it.isNotEmpty() },
                voiceKey = voiceKey,
                voiceSeconds = VisitCardRules.clampVoiceSeconds(
                    durationSeconds = submission.voiceDurationSeconds,
                    hasMedia = voiceKey != null,
                ),
                imageKey = imageKey,
                replyTitle = submission.replyTitle.trim().take(VisitCardRules.TITLE_MAX).takeIf { it.isNotEmpty() },
            )
            val clientId = visitCardClientIds.clientIdForKey(replyKey, accountUserId)
            val reply = visitCardService.replyWithMedia(cardId = cardId, write = write, clientId = clientId)
            visitCardClientIds.forgetKey(replyKey, accountUserId)
            _state.update { current ->
                current.copy(
                    isReplying = false,
                    selectedDetail = current.selectedDetail?.copy(reply = reply),
                    bannerMessage = "已交付游弋精灵",
                )
            }
            refreshAll(isOffline = false)
            true
        } catch (error: VisitCardError) {
            if (error is VisitCardError.Service && error.error == AppError.IdempotencyConflict) {
                visitCardClientIds.forgetKey(replyKey, accountUserId)
            }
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
            val clientId = friendClientIds.clientId(code, accountUserId)
            val result = friendService.add(inviteCode = code, clientId = clientId)
            runCatching { patchApplier.applyAuthoritativePatch(result.patch) }
            friendClientIds.forget(code, accountUserId)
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

    private suspend fun uploadMedia(
        data: ByteArray,
        kind: VisitCardMediaKind,
        mime: String,
    ): String {
        if (!VisitCardRules.isValidMediaSize(data.size)) {
            throw when (kind) {
                VisitCardMediaKind.VOICE -> VisitCardError.Service(AppError.CardVoiceRejected)
                VisitCardMediaKind.IMAGE -> VisitCardError.Service(AppError.CardImageRejected)
            }
        }
        val uploader = mediaUploadService ?: throw VisitCardError.OfflineBlocked
        val key = VisitCardClientIdStore.uploadKey(kind.wireValue)
        val clientId = visitCardClientIds.clientIdForKey(key, accountUserId)
        val ticket = uploader.issueUpload(
            kind = kind,
            mime = mime,
            sizeBytes = data.size,
            clientId = clientId,
        )
        uploader.putUpload(ticket = ticket, data = data, mime = mime)
        visitCardClientIds.forgetKey(key, accountUserId)
        return ticket.objectKey
    }

    private suspend fun fetchPostcardsWithCursorRecovery(unreadOnly: Boolean): List<Postcard> {
        var cursor: String? = null
        val collected = mutableListOf<Postcard>()
        var retriedCursor = false
        while (collected.size < 500) {
            try {
                val page = postcardService.listPostcards(unreadOnly = unreadOnly, cursor = cursor, limit = 30)
                collected += page.items
                val next = page.nextCursor
                if (page.hasMore && !next.isNullOrEmpty()) {
                    cursor = next
                } else {
                    break
                }
            } catch (error: PostcardError.InvalidCursor) {
                if (retriedCursor) throw error
                retriedCursor = true
                cursor = null
                collected.clear()
            }
        }
        return collected
    }
}
