package com.kelin.app.feature.chat

import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asPatchApplier
import com.kelin.app.core.session.asReader
import com.kelin.app.data.audio.AudioSessionCoordinator
import com.kelin.app.data.chat.FakeChatService
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.domain.model.AudioOccupant
import com.kelin.app.domain.model.ChatMessageStatus
import com.kelin.app.domain.model.ChatMutationError
import com.kelin.app.domain.model.ChatRole
import com.kelin.app.domain.model.ChatSource
import com.kelin.app.domain.model.RoomSnapshot
import com.kelin.app.domain.model.SessionPatch
import com.kelin.app.domain.model.VoiceComposerPhase
import com.kelin.app.domain.rules.SpeechSettlementBan
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatVoiceLostTest {
    private val json = KelinJson.api
    private val bootstrapSerializer =
        ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())

    @Test
    fun lostBlocksTextAndVoice() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        markLostByLetter(store)
        val service = FakeChatService()
        val feature = ChatFeatureModel(
            session = store.asReader(),
            patchApplier = store.asPatchApplier(),
            chatService = service,
        )
        assertTrue(feature.shouldShowRecallGuideInsteadOfComposer)
        assertFalse(feature.allowsNormalChat)
        feature.submit("普通陪聊")
        feature.beginVoiceHold()
        feature.finishVoiceHold(durationSeconds = 1.5, transcript = "语音也别发", cancelled = false)
        assertEquals(ChatMutationError.NotAllowed, feature.mutationError)
        assertEquals(0, service.callCount)
        assertEquals(0, feature.messages.size)
        assertTrue(feature.voicePhase is VoiceComposerPhase.Idle)
        val methods = ChatFeatureModel::class.java.methods.map { it.name }
        for (banned in listOf("extract", "bailian", "inventSpirit")) {
            assertFalse(methods.any { it.contains(banned, ignoreCase = true) })
        }
        assertTrue(runCatching { SpeechSettlementBan.inventSpiritBubble("假的") }.isFailure)
    }

    @Test
    fun recognizedSpeechJoinsSameQueueAndFailureAddsNoSpiritBubble() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val service = FakeChatService()
        val feature = ChatFeatureModel(
            session = store.asReader(),
            patchApplier = store.asPatchApplier(),
            chatService = service,
        )
        feature.finishVoiceHold(0.3, "太短", cancelled = false)
        feature.finishVoiceHold(1.4, "   ", cancelled = false)
        feature.finishVoiceHold(1.4, "取消了", cancelled = true)
        assertEquals(0, service.callCount)
        assertEquals(0, feature.messages.size)

        service.failWith = ChatMutationError.Unknown
        feature.finishVoiceHold(1.4, "今天还下雨了", cancelled = false)
        assertEquals(ChatSource.VOICE, service.lastSource)
        assertEquals("/chat", service.lastPath)
        assertEquals(1, feature.messages.size)
        assertEquals(ChatRole.USER, feature.messages.single().role)
        assertEquals(ChatMessageStatus.FAILED, feature.messages.single().status)
        assertFalse(feature.messages.any { it.role == ChatRole.SPIRIT })
    }

    @Test
    fun ttsPlaysStoredReplyAndYieldsToRecording() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val audio = AudioSessionCoordinator()
        val feature = ChatFeatureModel(
            session = store.asReader(),
            patchApplier = store.asPatchApplier(),
            chatService = FakeChatService(),
            audio = audio,
        )
        feature.submit("亮着。")
        val spiritId = feature.messages.first { it.role == ChatRole.SPIRIT }.id
        assertTrue(feature.playStoredReply(spiritId))
        assertTrue(feature.isTtsPlaying)
        assertEquals(AudioOccupant.PLAYBACK, audio.occupant)
        assertFalse(feature.playStoredReply(feature.messages.first { it.role == ChatRole.USER }.id))

        feature.beginVoiceHold()
        assertTrue(feature.voicePhase is VoiceComposerPhase.Recording)
        assertEquals(AudioOccupant.RECORDING, audio.occupant)
        assertFalse(feature.isTtsPlaying)
        assertFalse(feature.playStoredReply(spiritId))
        feature.cancelVoiceHold()
        assertNull(feature.playingSpeechMessageId)
        assertEquals(AudioOccupant.NONE, audio.occupant)
    }

    private fun markLostByLetter(store: SessionStore) {
        val current = requireNotNull(store.snapshot?.room)
        store.apply(
            SessionPatch(
                snapshotVersion = store.snapshotVersion,
                room = RoomSnapshot(
                    stageImageKey = current.stageImageKey,
                    letterKey = "lost_recall",
                    textStatus = current.textStatus,
                    status = current.status,
                ),
            ),
        )
    }

    private fun loadBootstrap(path: String) =
        BootstrapMapper.toDomain(json.decodeFromString(bootstrapSerializer, readResource(path)))

    private fun readResource(path: String): String {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return stream.bufferedReader().use { it.readText() }
    }
}
