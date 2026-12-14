package com.kelin.app.feature.chat

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.core.error.QuotaKind
import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asPatchApplier
import com.kelin.app.core.session.asReader
import com.kelin.app.data.audio.AudioSessionCoordinator
import com.kelin.app.data.audio.TtsAudioPlayer
import com.kelin.app.data.audio.VoiceRecorderEngine
import com.kelin.app.data.chat.FakeChatService
import com.kelin.app.data.chat.SpeechService
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.domain.model.AudioOccupant
import com.kelin.app.domain.model.ChatComposerMode
import com.kelin.app.domain.model.ChatInlineSpeechAudio
import com.kelin.app.domain.model.ChatRole
import com.kelin.app.domain.model.ChatSource
import com.kelin.app.domain.model.SessionPatch
import com.kelin.app.domain.model.SpeechAudioResult
import com.kelin.app.domain.model.TranscriptResult
import com.kelin.app.domain.model.VoiceClip
import com.kelin.app.domain.model.VoiceComposerPhase
import com.kelin.app.domain.rules.VoiceComposerPresentation
import com.kelin.app.domain.rules.VoiceRules
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URI
import java.time.Instant
import java.util.UUID

class ChatVoiceStateMachineTest {
    private val json = KelinJson.api
    private val bootstrapSerializer = ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())

    @Test
    fun holdTranscribeAndEnqueueAttachesInlineSpeechBar() = runTest {
        val store = loadedStore()
        val recorder = FakeVoiceRecorder()
        val player = FakeTtsAudioPlayer()
        val speech = FakeSpeechService(transcriptText = "今天下雨了")
        val inlineAudio = ChatInlineSpeechAudio(
            audioUrl = URI("https://kelin.invalid/object/kelin-tts/inline.m4a"),
            playbackUrl = URI("http://127.0.0.1:8000/object/kelin-tts/inline.m4a"),
            mime = "audio/mp4",
            durationMs = 2400,
            expiresAt = Instant.parse("2026-09-12T03:00:00Z"),
            cacheHit = false,
        )
        val chatService = FakeChatService { clientId, content ->
            val turn = FakeChatService.defaultTurn(clientId, content)
            turn.copy(
                resource = turn.resource.copy(
                    spiritMessage = turn.resource.spiritMessage.withSpeechDurationMs(inlineAudio.durationMs),
                    speechAudio = inlineAudio,
                ),
            )
        }
        val model = ChatFeatureModel(
            session = store.asReader(),
            patchApplier = store.asPatchApplier(),
            chatService = chatService,
            speechService = speech,
            recorder = recorder,
            ttsPlayer = player,
            now = { "2026-09-12T02:00:00Z" },
        )

        model.beginVoiceHold()
        assertEquals(ChatComposerMode.VOICE, model.composerMode)
        assertTrue(model.voicePhase.isRecording)
        assertTrue(model.blocksChatChrome)
        assertEquals(1, recorder.startCount)

        model.updateVoiceHold(durationSeconds = 1.6, verticalTranslationDp = -20f)
        assertFalse(model.voicePhase.willCancel)

        model.finishVoiceHoldAndTranscribe(cancelled = false, durationSeconds = 1.6)
        assertTrue(model.voicePhase is VoiceComposerPhase.Idle)
        assertEquals(1, speech.transcribeCount)
        assertEquals(ChatSource.VOICE, chatService.lastSource)
        assertEquals("今天下雨了", chatService.lastContent)

        val spiritReply = model.messages.first { it.role == ChatRole.SPIRIT }
        assertTrue(model.showsSpeechBar(spiritReply))
        assertEquals(2400, spiritReply.speechDurationMs)

        // Tap speech bar plays cached inline audio without calling synthesize
        model.toggleSpeechBar(spiritReply.id)
        assertEquals(0, speech.synthesizeCount)
        assertTrue(model.isPlayingSpeech(spiritReply.id))
        assertEquals(inlineAudio.playbackUrl, player.lastPlayedUrl)

        // Second tap stops playback
        model.toggleSpeechBar(spiritReply.id)
        assertFalse(model.isTtsPlaying)
        assertNull(model.playingSpeechMessageId)
    }

    @Test
    fun shortHoldSlideCancelAndTapDoNotCallTranscribe() = runTest {
        val store = loadedStore()
        val recorder = FakeVoiceRecorder()
        val speech = FakeSpeechService()
        val model = ChatFeatureModel(
            session = store.asReader(),
            patchApplier = store.asPatchApplier(),
            chatService = FakeChatService(),
            speechService = speech,
            recorder = recorder,
        )

        model.beginVoiceHold()
        model.finishVoiceHoldAndTranscribe(cancelled = false, durationSeconds = 0.4)
        assertEquals(ErrorCopy.RECORDING_TOO_SHORT, model.voiceStatusMessage)
        assertEquals(0, speech.transcribeCount)

        model.beginVoiceHold()
        model.updateVoiceHold(durationSeconds = 1.5, verticalTranslationDp = -90f)
        assertTrue(model.voicePhase.willCancel)
        model.finishVoiceHoldAndTranscribe(cancelled = true, durationSeconds = 1.5)
        assertNull(model.voiceStatusMessage)
        assertEquals(0, speech.transcribeCount)

        model.handleVoiceTap()
        assertEquals(VoiceComposerPresentation.TAP_HINT, model.voiceStatusMessage)
    }

    @Test
    fun asrEmptyAndAsrQuotaExceededFollowIosOutcomes() = runTest {
        val store = loadedStore()
        val recorder = FakeVoiceRecorder()
        val speech = FakeSpeechService(transcribeError = AppError.AsrEmptyResult)
        val model = ChatFeatureModel(
            session = store.asReader(),
            patchApplier = store.asPatchApplier(),
            chatService = FakeChatService(),
            speechService = speech,
            recorder = recorder,
        )

        model.beginVoiceHold()
        model.finishVoiceHoldAndTranscribe(cancelled = false, durationSeconds = 1.5)
        assertEquals(ErrorCopy.ASR_EMPTY_RESULT, model.voiceStatusMessage)
        assertEquals(ChatComposerMode.VOICE, model.composerMode)
        assertTrue(model.messages.isEmpty())

        speech.transcribeError = AppError.QuotaExceeded(QuotaKind.ASR, null)
        model.beginVoiceHold()
        model.finishVoiceHoldAndTranscribe(cancelled = false, durationSeconds = 1.5)
        assertTrue(model.isVoiceQuotaBlocked)
        assertEquals(ChatComposerMode.TEXT, model.composerMode)
        assertEquals(ErrorCopy.TTS_QUOTA_EXCEEDED, model.voiceStatusMessage)
    }

    @Test
    fun headerTtsSynthesizesRetriesOnFailureAndStopsOnBackground() = runTest {
        val store = loadedStore()
        val audio = AudioSessionCoordinator()
        val recorder = FakeVoiceRecorder()
        val player = FakeTtsAudioPlayer(failFirstPlay = true)
        val speech = FakeSpeechService()
        val model = ChatFeatureModel(
            session = store.asReader(),
            patchApplier = store.asPatchApplier(),
            chatService = FakeChatService(),
            audio = audio,
            speechService = speech,
            recorder = recorder,
            ttsPlayer = player,
            now = { "2026-09-12T02:00:00Z" },
        )

        model.submit("你好")
        val spiritId = model.messages.first { it.role == ChatRole.SPIRIT }.id

        model.toggleHeaderTts()
        // First play failed -> retried synthesize once -> succeeded on second play
        assertEquals(2, speech.synthesizeCount)
        assertTrue(model.isPlayingSpeech(spiritId))
        assertEquals(AudioOccupant.PLAYBACK, audio.occupant)
        assertEquals(2400, model.messages.first { it.id == spiritId }.speechDurationMs)

        // Background cancels playback and purges orphans
        model.handleSceneBackground()
        assertFalse(model.isTtsPlaying)
        assertEquals(AudioOccupant.NONE, audio.occupant)
        assertTrue(recorder.purgeCount >= 1)
    }

    @Test
    fun voiceRulesFormattingAndPresentationMatchIos() {
        assertEquals("0:00", VoiceRules.formattedHoldDuration(0.2))
        assertEquals("0:09", VoiceRules.formattedHoldDuration(9.4))
        assertEquals("0:30", VoiceRules.formattedHoldDuration(45.0))
        assertEquals("0:02", VoiceRules.formattedPlaybackDuration(2400))
        assertEquals("按住说话", VoiceComposerPresentation.holdLabel(isRecording = false, willCancel = false))
        assertEquals("松开 发送", VoiceComposerPresentation.holdLabel(isRecording = true, willCancel = false))
        assertEquals("松开 取消", VoiceComposerPresentation.holdLabel(isRecording = true, willCancel = true))
        assertEquals("上滑取消录音", VoiceComposerPresentation.hintLabel(willCancel = false))
        assertEquals("松开取消", VoiceComposerPresentation.hintLabel(willCancel = true))
        assertEquals("它在听", VoiceComposerPresentation.processingLabel(VoiceComposerPhase.Uploading))
        assertEquals("它在辨认你说的话", VoiceComposerPresentation.processingLabel(VoiceComposerPhase.Transcribing))
        assertTrue(
            VoiceRules.isPlaybackExpired(
                expiresAt = Instant.parse("2026-09-12T02:00:00Z"),
                now = Instant.parse("2026-09-12T02:00:00Z"),
            ),
        )
    }

    private fun loadedStore(): SessionStore {
        val store = SessionStore()
        val loader = requireNotNull(javaClass.classLoader)
        val raw = requireNotNull(loader.getResourceAsStream("fixtures/bootstrap/just_created.json"))
            .bufferedReader()
            .use { it.readText() }
        store.replace(BootstrapMapper.toDomain(json.decodeFromString(bootstrapSerializer, raw)))
        return store
    }

    private class FakeVoiceRecorder : VoiceRecorderEngine {
        var startCount = 0
        var cancelCount = 0
        var purgeCount = 0

        override fun start() {
            startCount += 1
        }

        override fun stop(): VoiceClip = VoiceClip(
            data = byteArrayOf(1, 2, 3, 4),
            mimeType = "audio/mp4",
            durationSeconds = 1.6,
        )

        override fun cancel() {
            cancelCount += 1
        }

        override fun purgeOrphans() {
            purgeCount += 1
        }
    }

    private class FakeTtsAudioPlayer(
        private var failFirstPlay: Boolean = false,
    ) : TtsAudioPlayer {
        override var isPlaying: Boolean = false
        var lastPlayedUrl: URI? = null

        override suspend fun play(url: URI, onFailed: () -> Unit, onFinished: () -> Unit) {
            lastPlayedUrl = url
            if (failFirstPlay) {
                failFirstPlay = false
                isPlaying = false
                onFailed()
                return
            }
            isPlaying = true
        }

        override fun stop() {
            isPlaying = false
        }
    }

    private class FakeSpeechService(
        var transcriptText: String = "亮着。今天还下雨了。",
        var transcribeError: AppError? = null,
    ) : SpeechService {
        var transcribeCount = 0
        var synthesizeCount = 0

        override suspend fun transcribe(clientId: UUID, clip: VoiceClip): TranscriptResult {
            transcribeCount += 1
            transcribeError?.let { throw ApiRequestException(it) }
            return TranscriptResult(
                text = transcriptText,
                durationMs = 1800,
                language = "zh",
                providerRequestId = null,
                patch = SessionPatch(snapshotVersion = 2),
            )
        }

        override suspend fun synthesize(clientId: UUID, messageId: UUID): SpeechAudioResult {
            synthesizeCount += 1
            val url = URI("http://127.0.0.1:8000/object/kelin-tts/tts/$messageId.m4a")
            return SpeechAudioResult(
                audioUrl = url,
                playbackUrl = url,
                mime = "audio/mp4",
                durationMs = 2400,
                expiresAt = Instant.parse("2026-09-12T03:00:00Z"),
                cacheHit = synthesizeCount > 1,
                patch = SessionPatch(snapshotVersion = 3),
            )
        }
    }
}
