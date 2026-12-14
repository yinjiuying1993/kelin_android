package com.kelin.app.feature.chat

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.core.error.QuotaKind
import com.kelin.app.core.session.SessionPatchApplier
import com.kelin.app.core.session.SessionSnapshotReader
import com.kelin.app.data.audio.AudioSessionCoordinator
import com.kelin.app.data.audio.TtsAudioPlayer
import com.kelin.app.data.audio.VoiceRecorderEngine
import com.kelin.app.data.chat.ChatHistoryCache
import com.kelin.app.data.chat.ChatService
import com.kelin.app.data.chat.MessagesService
import com.kelin.app.data.chat.SpeechService
import com.kelin.app.domain.model.ChatComposerMode
import com.kelin.app.domain.model.ChatContext
import com.kelin.app.domain.model.ChatGenerationState
import com.kelin.app.domain.model.ChatInlineSpeechAudio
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
import com.kelin.app.domain.model.VoiceClip
import com.kelin.app.domain.model.VoiceComposerPhase
import com.kelin.app.domain.model.toSpiritStatus
import com.kelin.app.domain.rules.ChatHistoryRules
import com.kelin.app.domain.rules.ChatOverlayRules
import com.kelin.app.domain.rules.ChatOutboundRules
import com.kelin.app.domain.rules.ChatPresenceRules
import com.kelin.app.domain.rules.LostPresentationRules
import com.kelin.app.domain.rules.QuotaPresentationRules
import com.kelin.app.domain.rules.RoomPresenceRules
import com.kelin.app.domain.rules.VoiceComposerPresentation
import com.kelin.app.domain.rules.VoiceFailureOutcome
import com.kelin.app.domain.rules.VoiceRules
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.time.Instant
import java.util.UUID

/**
 * Text + voice chat + message cache + Session Overlay + generate queue (A7-T05 / A7-T06 / P14).
 * Lost blocks normal and voice chat; ASR joins the same queue;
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
    private val speechService: SpeechService? = null,
    private val recorder: VoiceRecorderEngine? = null,
    private val ttsPlayer: TtsAudioPlayer? = null,
    private val nowInstant: () -> Instant = {
        runCatching { Instant.parse(now()) }.getOrElse { Instant.now() }
    },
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
        private set(value) { field = value; changed() }

    var voicePhase: VoiceComposerPhase = VoiceComposerPhase.Idle
        private set(value) { field = value; changed() }

    var voiceStatusMessage: String? = null
        private set(value) { field = value; changed() }

    var showsMicrophonePermissionPrompt: Boolean = false
        private set(value) { field = value; changed() }

    var isVoiceQuotaBlocked: Boolean = false
        private set(value) { field = value; changed() }

    var isTtsPlaying: Boolean = false
        private set(value) { field = value; changed() }

    var playingSpeechMessageId: UUID? = null
        private set(value) { field = value; changed() }

    var isTtsQuotaBlocked: Boolean = false
        private set(value) { field = value; changed() }

    var mutationError: ChatMutationError? = null
        private set(value) { field = value; changed() }

    var sendFailureMessage: String? = null
        private set(value) { field = value; changed() }

    var usesStubProvider: Boolean = false
        private set(value) { field = value; changed() }

    var nextCursor: String? = null
        private set(value) { field = value; changed() }

    var loadingHistory = false
        private set(value) { field = value; changed() }

    var historyError: ChatMutationError? = null
        private set(value) { field = value; changed() }

    private var overlayForClientId: MutableMap<UUID, ChatSessionOverlay> = mutableMapOf()
    private val speechAudioByMessageId: MutableMap<UUID, ChatInlineSpeechAudio> = mutableMapOf()
    private val synthesizeClientIds: MutableMap<UUID, UUID> = mutableMapOf()
    private var currentTranscribeClientId: UUID? = null
    private var ttsPlaybackRetryUsed: Boolean = false
    private var pumping: Boolean = false
    private var cacheRestored = false
    private val cacheWrites = Mutex()
    private val cacheRestore = Mutex()
    val localReady: Boolean get() = cacheRestored

    init {
        audio.onInterrupt = {
            handleAudioInterruptionInternal(fromCoordinator = true)
        }
    }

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

    val blocksChatChrome: Boolean
        get() = VoiceComposerPresentation.blocksChrome(voicePhase)

    val hasVoiceCapability: Boolean
        get() = speechService != null

    val ttsQuotaText: String?
        get() = session.snapshot?.quotas?.let { QuotaPresentationRules.chip("tts", it)?.text }

    val effectiveTtsQuotaBlocked: Boolean
        get() = isTtsQuotaBlocked || VoiceRules.isTtsQuotaExhausted(session.snapshot?.quotas)

    fun onServerChatSuccess(patch: SessionPatch) {
        patchApplier.applyAuthoritativePatch(patch)
        syncQuotaFlags(patch.quotas)
    }

    fun setComposerMode(mode: ChatComposerMode) {
        if (voicePhase.isRecording) return
        if (mode == ChatComposerMode.VOICE && isVoiceQuotaBlocked) {
            voiceStatusMessage = ErrorCopy.TTS_QUOTA_EXCEEDED
            return
        }
        composerMode = mode
        showsMicrophonePermissionPrompt = false
        if (voicePhase.isProcessing) return
        if (voiceStatusMessage == VoiceComposerPresentation.TAP_HINT) {
            voiceStatusMessage = null
        }
    }

    fun onMicrophonePermissionRequesting() {
        if (voicePhase.isRecording || voicePhase.isProcessing) return
        voicePhase = VoiceComposerPhase.RequestingPermission
        voiceStatusMessage = null
        showsMicrophonePermissionPrompt = false
    }

    fun onMicrophonePermissionDenied() {
        voicePhase = VoiceComposerPhase.Idle
        showsMicrophonePermissionPrompt = true
    }

    fun dismissMicrophonePermissionPrompt() {
        showsMicrophonePermissionPrompt = false
    }

    fun handleVoiceTap() {
        recorder?.cancel()
        audio.endRecording()
        currentTranscribeClientId = null
        voicePhase = VoiceComposerPhase.Idle
        voiceStatusMessage = VoiceComposerPresentation.TAP_HINT
    }

    fun beginVoiceHold() {
        if (!allowsNormalChat || isOffline) {
            mutationError = ChatMutationError.NotAllowed
            return
        }
        if (voicePhase.isRecording || voicePhase.isProcessing) return
        if (isVoiceQuotaBlocked) {
            composerMode = ChatComposerMode.TEXT
            voiceStatusMessage = ErrorCopy.TTS_QUOTA_EXCEEDED
            return
        }
        stopPlayback()
        if (!audio.beginRecording()) {
            mutationError = ChatMutationError.NotAllowed
            return
        }
        voiceStatusMessage = null
        showsMicrophonePermissionPrompt = false
        try {
            recorder?.start()
        } catch (_: Exception) {
            recorder?.cancel()
            audio.endRecording()
            voicePhase = VoiceComposerPhase.Idle
            voiceStatusMessage = ErrorCopy.app(AppError.InvalidInput(null)).message
            return
        }
        currentTranscribeClientId = UUID.randomUUID()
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
        recorder?.cancel()
        audio.endRecording()
        currentTranscribeClientId = null
        voicePhase = VoiceComposerPhase.Idle
    }

    fun cancelVoiceProcessing() {
        recorder?.cancel()
        audio.endRecording()
        currentTranscribeClientId = null
        voicePhase = VoiceComposerPhase.Idle
        voiceStatusMessage = null
    }

    /**
     * Full voice release flow matching iOS `ChatViewModel.finishVoiceHold`:
     * stops recorder, calls `POST /api/v1/transcribe`, applies returned patch,
     * and enqueues the recognized transcript into the standard chat outbound queue.
     */
    suspend fun finishVoiceHoldAndTranscribe(
        cancelled: Boolean,
        durationSeconds: Double,
    ) {
        if (voicePhase !is VoiceComposerPhase.Recording) return
        audio.endRecording()

        if (cancelled || VoiceRules.shouldDiscard(durationSeconds)) {
            recorder?.cancel()
            currentTranscribeClientId = null
            voicePhase = VoiceComposerPhase.Idle
            voiceStatusMessage = if (cancelled) null else ErrorCopy.RECORDING_TOO_SHORT
            return
        }

        val service = speechService
        val engine = recorder
        if (service == null || engine == null) {
            engine?.cancel()
            currentTranscribeClientId = null
            voicePhase = VoiceComposerPhase.Idle
            return
        }

        val clientId = currentTranscribeClientId ?: UUID.randomUUID()
        currentTranscribeClientId = clientId
        voicePhase = VoiceComposerPhase.Uploading
        voiceStatusMessage = null

        val clip: VoiceClip = try {
            engine.stop()
        } catch (_: Exception) {
            engine.cancel()
            currentTranscribeClientId = null
            voicePhase = VoiceComposerPhase.Idle
            voiceStatusMessage = ErrorCopy.app(AppError.InvalidInput(null)).message
            return
        }

        if (clip.data.isEmpty() || clip.data.size > VoiceRules.MAX_AUDIO_BYTES) {
            currentTranscribeClientId = null
            voicePhase = VoiceComposerPhase.Idle
            voiceStatusMessage = ErrorCopy.app(AppError.InvalidInput(null)).message
            return
        }

        if (currentTranscribeClientId != clientId) return
        voicePhase = VoiceComposerPhase.Transcribing

        try {
            val result = service.transcribe(clientId = clientId, clip = clip)
            currentCoroutineContext().ensureActive()
            if (currentTranscribeClientId != clientId) return
            applyOptionalPatch(result.patch)
            currentTranscribeClientId = null
            voicePhase = VoiceComposerPhase.Idle
            voiceStatusMessage = null

            val text = result.text.trim()
            if (text.isEmpty()) {
                applyVoiceFailure(AppError.AsrEmptyResult)
                return
            }
            if (!allowsNormalChat) return
            submit(text = text, source = ChatSource.VOICE)
        } catch (cancel: CancellationException) {
            if (currentTranscribeClientId == clientId) {
                applyVoiceFailure(AppError.Cancelled)
            }
            throw cancel
        } catch (failure: ApiRequestException) {
            if (currentTranscribeClientId == clientId) {
                applyVoiceFailure(failure.error)
            }
        } catch (_: Exception) {
            if (currentTranscribeClientId == clientId) {
                applyVoiceFailure(AppError.Unknown(""))
            }
        }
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
        currentTranscribeClientId = null
        voicePhase = VoiceComposerPhase.Idle
        if (!VoiceRules.shouldEnqueue(durationSeconds, transcript, cancelled)) {
            return
        }
        submit(text = transcript!!.trim(), source = ChatSource.VOICE)
    }

    fun showsSpeechBar(message: ChatMessage): Boolean =
        message.role == ChatRole.SPIRIT &&
            message.status == ChatMessageStatus.GENERATED &&
            message.speechDurationMs != null

    fun isPlayingSpeech(messageId: UUID): Boolean =
        isTtsPlaying && playingSpeechMessageId == messageId

    suspend fun toggleHeaderTts() {
        if (isTtsPlaying) {
            stopPlayback()
            return
        }
        if (effectiveTtsQuotaBlocked) {
            isTtsQuotaBlocked = true
            voiceStatusMessage = ErrorCopy.TTS_QUOTA_EXCEEDED
            return
        }
        if (speechService == null) return
        val latest = messages.lastOrNull {
            it.role == ChatRole.SPIRIT && it.status == ChatMessageStatus.GENERATED
        }
        if (latest == null) {
            voiceStatusMessage = ErrorCopy.app(AppError.NotFound).message
            return
        }
        if (voicePhase.isRecording) {
            cancelVoiceHold()
        }
        playSpeech(latest.id)
    }

    suspend fun toggleSpeechBar(messageId: UUID) {
        if (isPlayingSpeech(messageId)) {
            stopPlayback()
            return
        }
        playSpeech(messageId)
    }

    suspend fun playSpeech(messageId: UUID) {
        val message = messages.firstOrNull { it.id == messageId } ?: return
        if (VoiceRules.spokenText(message) == null) return
        val cached = speechAudioByMessageId[messageId]
        if (cached != null && !VoiceRules.isPlaybackExpired(cached.expiresAt, nowInstant())) {
            playInlineSpeech(cached, spiritMessageId = messageId)
            return
        }
        playSynthesizedForSpiritMessage(messageId)
    }

    private suspend fun playInlineSpeech(
        audioItem: ChatInlineSpeechAudio,
        spiritMessageId: UUID,
    ) {
        if (voicePhase.isRecording) {
            cancelVoiceHold()
        }
        if (VoiceRules.isPlaybackExpired(audioItem.expiresAt, nowInstant())) {
            playSynthesizedForSpiritMessage(spiritMessageId)
            return
        }
        val player = ttsPlayer
        if (!audio.beginPlayback()) return
        ttsPlaybackRetryUsed = false
        playingSpeechMessageId = spiritMessageId
        isTtsPlaying = true
        voiceStatusMessage = null

        if (player == null) return
        var failedDuringStart = false
        var playReturned = false
        player.play(
            url = audioItem.playbackUrl,
            onFailed = {
                if (!playReturned) {
                    failedDuringStart = true
                } else {
                    stopPlayback()
                    voiceStatusMessage = ErrorCopy.app(AppError.NotFound).message
                }
            },
            onFinished = { stopPlayback() },
        )
        playReturned = true
        if (failedDuringStart) {
            retryTtsPlayback(messageId = spiritMessageId)
        }
    }

    private suspend fun playSynthesizedForSpiritMessage(messageId: UUID) {
        if (effectiveTtsQuotaBlocked) {
            isTtsQuotaBlocked = true
            voiceStatusMessage = ErrorCopy.TTS_QUOTA_EXCEEDED
            return
        }
        val clientId = synthesizeClientIds.getOrPut(messageId) { UUID.randomUUID() }
        ttsPlaybackRetryUsed = false
        playSynthesized(clientId = clientId, messageId = messageId)
    }

    private suspend fun playSynthesized(
        clientId: UUID,
        messageId: UUID,
    ) {
        val service = speechService ?: return
        if (voicePhase.isRecording) {
            cancelVoiceHold()
        }
        try {
            val result = service.synthesize(clientId = clientId, messageId = messageId)
            currentCoroutineContext().ensureActive()
            applyOptionalPatch(result.patch)
            if (VoiceRules.isPlaybackExpired(result.expiresAt, nowInstant())) {
                retryTtsPlayback(clientId = clientId, messageId = messageId)
                return
            }
            speechAudioByMessageId[messageId] = ChatInlineSpeechAudio(
                audioUrl = result.audioUrl,
                playbackUrl = result.playbackUrl,
                mime = result.mime,
                durationMs = result.durationMs,
                expiresAt = result.expiresAt,
                cacheHit = result.cacheHit,
            )
            persistSpeechDurationIfNeeded(messageId = messageId, durationMs = result.durationMs)
            if (!audio.beginPlayback()) return
            playingSpeechMessageId = messageId
            isTtsPlaying = true
            voiceStatusMessage = null

            val player = ttsPlayer ?: return
            var failedDuringStart = false
            var playReturned = false
            player.play(
                url = result.playbackUrl,
                onFailed = {
                    if (!playReturned) {
                        failedDuringStart = true
                    } else {
                        stopPlayback()
                        voiceStatusMessage = ErrorCopy.app(AppError.NotFound).message
                    }
                },
                onFinished = { stopPlayback() },
            )
            playReturned = true
            if (failedDuringStart) {
                retryTtsPlayback(clientId = clientId, messageId = messageId)
            }
        } catch (cancel: CancellationException) {
            stopPlayback()
            throw cancel
        } catch (failure: ApiRequestException) {
            stopPlayback()
            if (failure.error is AppError.QuotaExceeded && failure.error.kind == QuotaKind.TTS) {
                isTtsQuotaBlocked = true
            }
            voiceStatusMessage = ErrorCopy.app(failure.error).message
        } catch (_: Exception) {
            stopPlayback()
            voiceStatusMessage = ErrorCopy.app(AppError.Unknown("")).message
        }
    }

    private suspend fun retryTtsPlayback(messageId: UUID) {
        val clientId = synthesizeClientIds.getOrPut(messageId) { UUID.randomUUID() }
        retryTtsPlayback(clientId = clientId, messageId = messageId)
    }

    private suspend fun retryTtsPlayback(
        clientId: UUID,
        messageId: UUID,
    ) {
        if (ttsPlaybackRetryUsed) {
            stopPlayback()
            voiceStatusMessage = ErrorCopy.app(AppError.NotFound).message
            return
        }
        ttsPlaybackRetryUsed = true
        playSynthesized(clientId = clientId, messageId = messageId)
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
        ttsPlayer?.stop()
        audio.endPlayback()
        isTtsPlaying = false
        playingSpeechMessageId = null
    }

    fun onAudioInterrupt() {
        handleAudioInterruptionInternal(fromCoordinator = false)
    }

    fun handleSceneBackground() {
        handleAudioInterruptionInternal(fromCoordinator = false)
    }

    private fun handleAudioInterruptionInternal(fromCoordinator: Boolean) {
        val shouldClearStatus = voicePhase.isRecording || voicePhase.isProcessing
        currentTranscribeClientId = null
        recorder?.cancel()
        ttsPlayer?.stop()
        recorder?.purgeOrphans()
        if (!fromCoordinator) {
            audio.endRecording()
            audio.endPlayback()
        }
        voicePhase = VoiceComposerPhase.Idle
        isTtsPlaying = false
        playingSpeechMessageId = null
        if (shouldClearStatus) {
            voiceStatusMessage = null
        }
    }

    private fun applyVoiceFailure(error: AppError) {
        voicePhase = VoiceComposerPhase.Idle
        currentTranscribeClientId = null
        when (val outcome = VoiceComposerPresentation.outcome(error)) {
            VoiceFailureOutcome.Silent -> voiceStatusMessage = null
            is VoiceFailureOutcome.Status -> voiceStatusMessage = outcome.message
            is VoiceFailureOutcome.SwitchToText -> {
                isVoiceQuotaBlocked = true
                composerMode = ChatComposerMode.TEXT
                voiceStatusMessage = outcome.message
            }
        }
    }

    private fun applyOptionalPatch(patch: SessionPatch) {
        runCatching { patchApplier.applyAuthoritativePatch(patch) }
        syncQuotaFlags(patch.quotas)
    }

    private fun syncQuotaFlags(quotas: List<com.kelin.app.domain.model.QuotaUsage>?) {
        val effective = quotas ?: session.snapshot?.quotas
        if (VoiceRules.isTtsQuotaExhausted(effective)) {
            isTtsQuotaBlocked = true
        }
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
                    mergeTurnResult(result, next.clientId, next.source)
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
        source: ChatSource,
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
        val inlineAudio = result.resource.speechAudio
        val reply = if (inlineAudio != null && result.resource.spiritMessage.speechDurationMs == null) {
            result.resource.spiritMessage.withSpeechDurationMs(inlineAudio.durationMs)
        } else {
            result.resource.spiritMessage
        }
        messages = ChatHistoryRules.presentableMessages(mutable + reply)
        generationState = ChatGenerationState.Idle
        if (inlineAudio != null) {
            speechAudioByMessageId[reply.id] = inlineAudio
        } else if (source == ChatSource.VOICE && VoiceRules.isTtsQuotaExhausted(result.patch.quotas)) {
            voiceStatusMessage = ErrorCopy.TTS_QUOTA_EXCEEDED
        }
        persist()
    }

    private suspend fun persistSpeechDurationIfNeeded(
        messageId: UUID,
        durationMs: Int,
    ) {
        val index = messages.indexOfFirst { it.id == messageId }
        if (index < 0) return
        if (messages[index].speechDurationMs == durationMs) return
        messages = messages.toMutableList().also {
            it[index] = it[index].withSpeechDurationMs(durationMs)
        }
        runCatching { persist() }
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
