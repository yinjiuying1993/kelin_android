package com.kelin.app.feature.chat

import com.kelin.app.core.error.AppError
import com.kelin.app.core.session.SessionPatchApplier
import com.kelin.app.core.session.SessionSnapshotReader
import com.kelin.app.data.audio.AudioSessionCoordinator
import com.kelin.app.data.chat.ChatHistoryCache
import com.kelin.app.data.chat.ChatService
import com.kelin.app.data.chat.MessagesService
import com.kelin.app.domain.model.ChatComposerMode
import com.kelin.app.domain.model.ChatContext
import com.kelin.app.domain.model.ChatGenerationState
import com.kelin.app.domain.model.ChatMessage
import com.kelin.app.domain.model.ChatMessageStatus
import com.kelin.app.domain.model.ChatMutationError
import com.kelin.app.domain.model.ChatRole
import com.kelin.app.domain.model.ChatSessionOverlay
import com.kelin.app.domain.model.ChatSource
import com.kelin.app.domain.model.ChatTurnResult
import com.kelin.app.domain.model.SessionPatch
import com.kelin.app.domain.model.SessionStoreError
import com.kelin.app.domain.model.SpiritStatus
import com.kelin.app.domain.model.VoiceComposerPhase
import com.kelin.app.domain.model.toSpiritStatus
import com.kelin.app.domain.rules.ChatHistoryRules
import com.kelin.app.domain.rules.ChatOverlayRules
import com.kelin.app.domain.rules.ChatOutboundRules
import com.kelin.app.domain.rules.ChatPresenceRules
import com.kelin.app.domain.rules.LostPresentationRules
import com.kelin.app.domain.rules.RoomPresenceRules
import com.kelin.app.domain.rules.VoiceRules
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.util.UUID

/**
 * Text chat + message cache + Session Overlay + generate queue (A7-T05).
 * A7-T06: lost blocks normal and voice chat; ASR joins the same queue;
 * TTS plays only a stored spirit reply; record and playback are exclusive.
 * Success only forwards the server [SessionPatch] via [SessionPatchApplier].
 * Overlay is local riding state and must never become a memory list row.
 */
class ChatFeatureModel(
    private val session: SessionSnapshotReader,
    private val patchApplier: SessionPatchApplier,
    private val chatService: ChatService? = null,
    private val messagesService: MessagesService? = null,
    private val historyCache: ChatHistoryCache? = null,
    private val accountUserId: UUID? = null,
    private val audio: AudioSessionCoordinator = AudioSessionCoordinator(),
    private val makeContext: () -> ChatContext = {
        ChatContext(timezone = "Asia/Shanghai", localHour = 12, weather = "unknown")
    },
    private val now: () -> String = { "2026-09-10T08:00:00Z" },
    isOffline: Boolean = false,
) {
    private val changes = MutableStateFlow(0)
    val updates = changes.asStateFlow()
    private fun changed() { changes.update { it + 1 } }

    var isOffline = isOffline
        set(value) { field = value; changed() }

    var messages: List<ChatMessage> = emptyList()
        private set(value) { field = value; changed() }

    var sessionOverlay: ChatSessionOverlay = ChatSessionOverlay.EMPTY
        private set

    var generationState: ChatGenerationState = ChatGenerationState.Idle
        private set(value) { field = value; changed() }

    var draftText: String = ""
        set(value) { field = value; changed() }

    var composerMode: ChatComposerMode = ChatComposerMode.TEXT
        private set

    var voicePhase: VoiceComposerPhase = VoiceComposerPhase.Idle
        private set

    var isTtsPlaying: Boolean = false
        private set

    var playingSpeechMessageId: UUID? = null
        private set

    var isTtsQuotaBlocked: Boolean = false
        private set

    var mutationError: ChatMutationError? = null
        private set(value) { field = value; changed() }

    var sendFailureMessage: String? = null
        private set

    var usesStubProvider: Boolean = false
        private set

    var nextCursor: String? = null
        private set(value) { field = value; changed() }

    var loadingHistory = false
        private set(value) { field = value; changed() }

    var historyError: ChatMutationError? = null
        private set(value) { field = value; changed() }

    private var overlayForClientId: MutableMap<UUID, ChatSessionOverlay> = mutableMapOf()
    private var pumping: Boolean = false
    private var cacheRestored = false
    private val cacheWrites = Mutex()
    private val cacheRestore = Mutex()
    val localReady: Boolean get() = cacheRestored

    val snapshotVersion: Int
        get() = session.snapshotVersion

    val presenceStatus: SpiritStatus?
        get() {
            val spirit = session.snapshot?.spirit?.status?.toSpiritStatus() ?: return null
            val room = session.snapshot?.room?.status?.toSpiritStatus()
            val presence = RoomPresenceRules.displayedStatus(room = room, spirit = spirit)
            return LostPresentationRules.displayStatus(
                presence = presence,
                letterKey = session.snapshot?.room?.letterKey,
            )
        }

    val allowsNormalChat: Boolean
        get() = presenceStatus?.let(ChatPresenceRules::allowsNormalChat) ?: false

    val presenceLine: String?
        get() = presenceStatus?.let(ChatPresenceRules::line)

    val shouldShowRecallGuideInsteadOfComposer: Boolean
        get() = presenceStatus?.let(LostPresentationRules::opensRecallGuide) ?: false

    val canSubmit: Boolean
        get() = ChatOutboundRules.canAcceptSubmission(messages) && allowsNormalChat && !isOffline

    val isGenerating: Boolean
        get() = generationState is ChatGenerationState.Generating

    val queueIsFull: Boolean
        get() = !ChatOutboundRules.canAcceptSubmission(messages) &&
            messages.any {
                it.role == ChatRole.USER &&
                    (it.status == ChatMessageStatus.QUEUED || it.status == ChatMessageStatus.SENDING)
            }

    fun onServerChatSuccess(patch: SessionPatch) {
        patchApplier.applyAuthoritativePatch(patch)
    }

    fun beginVoiceHold() {
        if (!allowsNormalChat || isOffline) {
            mutationError = ChatMutationError.NotAllowed
            return
        }
        stopPlayback()
        if (!audio.beginRecording()) {
            mutationError = ChatMutationError.NotAllowed
            return
        }
        composerMode = ChatComposerMode.VOICE
        voicePhase = VoiceComposerPhase.Recording(durationSeconds = 0.0, willCancel = false)
        mutationError = null
    }

    fun updateVoiceHold(
        durationSeconds: Double,
        verticalTranslationDp: Float,
    ) {
        val recording = voicePhase as? VoiceComposerPhase.Recording ?: return
        voicePhase = recording.copy(
            durationSeconds = durationSeconds,
            willCancel = VoiceRules.willCancel(verticalTranslationDp),
        )
    }

    fun cancelVoiceHold() {
        audio.endRecording()
        voicePhase = VoiceComposerPhase.Idle
    }

    /**
     * Recognized speech uses the same outbound queue as text.
     * Cancel, short hold, and blank ASR return without a message row.
     */
    suspend fun finishVoiceHold(
        durationSeconds: Double,
        transcript: String?,
        cancelled: Boolean,
    ) {
        audio.endRecording()
        voicePhase = VoiceComposerPhase.Idle
        if (!VoiceRules.shouldEnqueue(durationSeconds, transcript, cancelled)) {
            return
        }
        submit(text = transcript!!.trim(), source = ChatSource.VOICE)
    }

    /**
     * Speak a spirit reply that is already in the message cache.
     * Does not synthesize text, and refuses while recording.
     */
    fun playStoredReply(messageId: UUID): Boolean {
        val message = messages.firstOrNull { it.id == messageId } ?: return false
        val spoken = VoiceRules.spokenText(message) ?: return false
        if (spoken.isEmpty()) return false
        if (VoiceRules.isTtsQuotaExhausted(session.snapshot?.quotas)) {
            isTtsQuotaBlocked = true
            return false
        }
        if (!audio.beginPlayback()) return false
        isTtsPlaying = true
        playingSpeechMessageId = messageId
        return true
    }

    fun stopPlayback() {
        audio.endPlayback()
        isTtsPlaying = false
        playingSpeechMessageId = null
    }

    fun onAudioInterrupt() {
        audio.interrupt()
        voicePhase = VoiceComposerPhase.Idle
        isTtsPlaying = false
        playingSpeechMessageId = null
    }

    suspend fun restore(replayQueued: Boolean = true) {
        if (session.snapshot?.spirit == null) return
        val account = accountUserId
        val cache = historyCache
        try {
            cacheRestore.withLock {
                if (!cacheRestored) {
                    if (account != null && cache != null) {
                        val cached = cache.loadCachedMessages(account)
                        if (session.snapshot?.spirit == null) return
                        messages = ChatOutboundRules.normalizeInterruptedOutbound(cached)
                        if (messages != cached) persist()
                    }
                    cacheRestored = true
                    changed()
                }
            }
            refreshHistory()
            if (replayQueued) resumeQueued()
        } catch (_: IOException) {
            historyError = ChatMutationError.StorageUnavailable
            mutationError = historyError
        }
    }

    suspend fun submitDraft() {
        val text = draftText
        val previous = messages
        draftText = ""
        submit(text, source = ChatSource.TEXT)
        if (mutationError == ChatMutationError.StorageUnavailable && messages == previous && draftText.isEmpty()) {
            draftText = text
        }
    }

    suspend fun submit(
        text: String,
        source: ChatSource = ChatSource.TEXT,
    ) {
        val content = try {
            ChatOutboundRules.validateContent(text)
        } catch (_: IllegalArgumentException) {
            mutationError = ChatMutationError.InvalidInput
            return
        }
        if (isOffline) {
            mutationError = ChatMutationError.OfflineBlocked
            return
        }
        if (!allowsNormalChat || !ChatOutboundRules.canAcceptSubmission(messages)) {
            mutationError = if (!ChatOutboundRules.canAcceptSubmission(messages)) {
                ChatMutationError.QueueFull
            } else {
                ChatMutationError.NotAllowed
            }
            return
        }

        val clientMessageId = UUID.randomUUID()
        val ridingOverlay = sessionOverlay
        sessionOverlay = ChatOverlayRules.applying(content, sessionOverlay)
        overlayForClientId[clientMessageId] = ridingOverlay
        val outbound = ChatOutboundRules.makeOutboundUserMessage(
            clientMessageId = clientMessageId,
            content = content,
            createdAt = now(),
            source = source,
        ).copy(outboundContext = makeContext())
        val previous = messages
        messages = ChatHistoryRules.presentableMessages(messages + outbound)
        if (!persistBeforeSending(previous)) {
            sessionOverlay = ridingOverlay
            overlayForClientId.remove(clientMessageId)
            return
        }
        mutationError = null
        runSendPump()
    }

    suspend fun retry(clientMessageId: UUID) {
        val index = messages.indexOfFirst {
            it.clientId == clientMessageId && it.role == ChatRole.USER
        }
        if (index < 0) {
            mutationError = ChatMutationError.Unknown
            return
        }
        val current = messages[index]
        if (current.status != ChatMessageStatus.FAILED) {
            mutationError = ChatMutationError.InvalidInput
            return
        }
        val previous = messages
        messages = ChatHistoryRules.presentableMessages(
            messages.toMutableList().also {
                it[index] = current.withStatus(ChatMessageStatus.QUEUED)
            },
        )
        if (persistBeforeSending(previous)) resumeQueued()
    }

    suspend fun resumeQueued() {
        if (!pumping && allowsNormalChat && !isOffline && ChatOutboundRules.nextSendableMessage(messages) != null) {
            mutationError = null
            runSendPump()
        }
    }

    suspend fun refreshHistory() = loadHistory(cursor = null)

    suspend fun loadMoreHistory() {
        nextCursor?.let { loadHistory(it) }
    }

    suspend fun cancelQueued(clientMessageId: UUID) {
        val message = messages.firstOrNull {
            it.clientId == clientMessageId && it.role == ChatRole.USER
        }
        if (message == null) {
            mutationError = ChatMutationError.Unknown
            return
        }
        if (message.status != ChatMessageStatus.QUEUED) {
            mutationError = ChatMutationError.InvalidInput
            return
        }
        val previous = messages
        messages = ChatHistoryRules.presentableMessages(
            messages.filterNot { it.clientId == clientMessageId && it.role == ChatRole.USER },
        )
        if (persistBeforeSending(previous)) overlayForClientId.remove(clientMessageId)
    }

    private suspend fun runSendPump() {
        if (pumping) return
        pumping = true
        try {
            if (ChatOutboundRules.hasInFlight(messages)) {
                messages = ChatOutboundRules.normalizeInterruptedOutbound(messages)
                persist()
            }
            while (true) {
                if (!allowsNormalChat) {
                    generationState = ChatGenerationState.Idle
                    return
                }
                val next = ChatOutboundRules.nextSendableMessage(messages) ?: run {
                    generationState = ChatGenerationState.Idle
                    return
                }
                if (isOffline) {
                    mutationError = ChatMutationError.OfflineBlocked
                    generationState = ChatGenerationState.Idle
                    return
                }
                sendFailureMessage = null
                markMessage(next.clientId, ChatMessageStatus.SENDING)
                generationState = ChatGenerationState.Generating(next.clientId)
                val overlay = overlayForClientId[next.clientId] ?: ChatSessionOverlay.EMPTY
                try {
                    val result = requireService().sendMessage(
                        clientMessageId = next.clientId,
                        content = next.content,
                        context = next.outboundContext ?: makeContext(),
                        source = next.source,
                        overlay = overlay,
                    )
                    currentCoroutineContext().ensureActive()
                    usesStubProvider = result.resource.generationSource == "stub"
                    try {
                        onServerChatSuccess(result.patch)
                    } catch (_: SessionStoreError.StalePatch) {
                        markMessage(next.clientId, ChatMessageStatus.FAILED)
                        mutationError = ChatMutationError.Conflict
                        generationState = ChatGenerationState.Idle
                        continue
                    } catch (_: SessionStoreError.MissingSnapshot) {
                        markMessage(next.clientId, ChatMessageStatus.FAILED)
                        mutationError = ChatMutationError.Conflict
                        generationState = ChatGenerationState.Idle
                        continue
                    }
                    mergeTurnResult(result, next.clientId)
                    overlayForClientId.remove(next.clientId)
                } catch (error: ChatMutationError) {
                    if (error == ChatMutationError.NetworkUnavailable ||
                        (error is ChatMutationError.Service &&
                            error.error in setOf(AppError.ModelUnavailable, AppError.IdempotencyInProgress))
                    ) {
                        markMessage(next.clientId, ChatMessageStatus.QUEUED)
                        mutationError = error
                        generationState = ChatGenerationState.Idle
                        return
                    }
                    markMessage(next.clientId, ChatMessageStatus.FAILED)
                    mutationError = error
                    sendFailureMessage = error::class.simpleName
                    generationState = ChatGenerationState.Idle
                }
            }
        } catch (_: IOException) {
            mutationError = ChatMutationError.StorageUnavailable
            generationState = ChatGenerationState.Idle
        } finally {
            pumping = false
        }
    }

    private suspend fun mergeTurnResult(
        result: ChatTurnResult,
        clientMessageId: UUID,
    ) {
        val index = outboundIndex(clientMessageId) ?: return
        val accepted = messages[index].copy(
            id = result.resource.userMessage.id,
            status = ChatMessageStatus.ACCEPTED,
            createdAt = result.resource.userMessage.createdAt,
            outboundContext = null,
        )
        val mutable = messages.toMutableList()
        mutable[index] = accepted
        val reply = result.resource.spiritMessage
        messages = ChatHistoryRules.presentableMessages(mutable + reply)
        generationState = ChatGenerationState.Idle
        persist()
    }

    private fun outboundIndex(clientMessageId: UUID): Int? {
        val sending = messages.indexOfFirst {
            it.clientId == clientMessageId &&
                it.role == ChatRole.USER &&
                (it.status == ChatMessageStatus.SENDING || it.status == ChatMessageStatus.QUEUED)
        }
        if (sending >= 0) return sending
        return messages.indexOfFirst {
            it.clientId == clientMessageId && it.role == ChatRole.USER
        }
    }

    private suspend fun markMessage(
        clientId: UUID,
        status: ChatMessageStatus,
    ) {
        messages = ChatHistoryRules.presentableMessages(
            messages.map {
                if (it.clientId == clientId && it.role == ChatRole.USER) {
                    it.withStatus(status)
                } else {
                    it
                }
            },
        )
        persist()
    }

    private suspend fun loadHistory(cursor: String?) {
        val service = messagesService ?: return
        if (loadingHistory || isOffline || session.snapshot?.spirit == null) return
        val account = accountUserId
        val cache = historyCache
        loadingHistory = true
        historyError = null
        try {
            val page = service.fetchMessages(cursor = cursor, limit = 30)
            currentCoroutineContext().ensureActive()
            if (session.snapshot?.spirit == null) return
            messages = if (cache != null && account != null) {
                cache.mergeRemotePage(messages, page)
            } else {
                ChatHistoryRules.merge(existing = messages, remote = page.items)
            }
            persist()
            nextCursor = page.nextCursor?.takeIf { page.hasMore && it.isNotBlank() && it != cursor }
        } catch (error: ChatMutationError) {
            if (error is ChatMutationError.Service && error.error == AppError.InvalidCursor) nextCursor = null
            historyError = error
        } catch (_: IOException) {
            historyError = ChatMutationError.StorageUnavailable
        } finally {
            loadingHistory = false
        }
    }

    private suspend fun persist() {
        val account = accountUserId ?: return
        val cache = historyCache ?: return
        cacheWrites.withLock { cache.persistMessages(messages, account) }
    }

    private suspend fun persistBeforeSending(previous: List<ChatMessage>): Boolean = try {
        persist()
        true
    } catch (_: IOException) {
        messages = previous
        mutationError = ChatMutationError.StorageUnavailable
        false
    }

    private fun requireService(): ChatService =
        chatService ?: error("ChatService required for text chat")
}
