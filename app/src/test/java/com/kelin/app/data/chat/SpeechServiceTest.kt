package com.kelin.app.data.chat

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.AccessTokenProvider
import com.kelin.app.data.network.KelinApiClient
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.ChatMutationResultDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.ChatMapper
import com.kelin.app.data.network.mapper.SpeechMapper
import com.kelin.app.domain.model.VoiceClip
import com.kelin.app.domain.rules.VoiceRules
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.URI
import java.time.Instant
import java.util.UUID
import java.util.concurrent.TimeUnit

class SpeechServiceTest {
    private lateinit var server: MockWebServer
    private lateinit var service: HttpSpeechService

    @Before
    fun setup() {
        server = MockWebServer().apply { start() }
        val api = KelinApiClient(server.url("/").toUri(), AccessTokenProvider { "speech-test-token" })
        service = HttpSpeechService(api)
    }

    @After
    fun teardown() {
        server.shutdown()
    }

    @Test
    fun transcribeSendsMultipartContractAndMapsResponse() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody(TRANSCRIBE_SUCCESS_ENVELOPE))
        val clientId = UUID.fromString("00000000-0000-4000-8000-0000000000b1")
        val audioBytes = byteArrayOf(0x00, 0x01, 0x02, 0x03, 0x41, 0x42)

        val result = service.transcribe(
            clientId = clientId,
            clip = VoiceClip(data = audioBytes, mimeType = "audio/mp4; codecs=mp4a.40.2", durationSeconds = 1.8),
        )

        val request = checkNotNull(server.takeRequest(2, TimeUnit.SECONDS))
        assertEquals("POST", request.method)
        assertEquals("/api/v1/transcribe", request.path)
        assertEquals("Bearer speech-test-token", request.getHeader("Authorization"))
        val contentType = request.getHeader("Content-Type").orEmpty()
        assertTrue(contentType.startsWith("multipart/form-data; boundary=kelin-"))

        val bodyText = request.body.readUtf8()
        assertTrue(bodyText.contains("Content-Disposition: form-data; name=\"client_id\""))
        assertTrue(bodyText.contains(clientId.toString().lowercase()))
        assertTrue(bodyText.contains("Content-Disposition: form-data; name=\"audio\"; filename=\"audio.m4a\""))
        assertTrue(bodyText.contains("Content-Type: audio/mp4"))

        assertEquals("亮着。今天还下雨了。", result.text)
        assertEquals(1800, result.durationMs)
        assertEquals("zh", result.language)
        assertNull(result.providerRequestId)
        assertEquals(14, result.patch.snapshotVersion)
        assertEquals(1, result.patch.quotas!!.single { it.capability == "asr" }.used)
    }

    @Test
    fun transcribeRejectsDisallowedMimeAndOversizedAudioWithoutNetwork() = runBlocking {
        val clientId = UUID.randomUUID()

        val badMime = runCatching {
            service.transcribe(clientId, VoiceClip(byteArrayOf(1, 2, 3), "audio/wav", 1.0))
        }.exceptionOrNull() as? ApiRequestException
        assertEquals(AppError.InvalidInput(null), badMime?.error)

        val oversized = runCatching {
            service.transcribe(clientId, VoiceClip(ByteArray(VoiceRules.MAX_AUDIO_BYTES + 1), "audio/mp4", 1.0))
        }.exceptionOrNull() as? ApiRequestException
        assertEquals(AppError.InvalidInput(null), oversized?.error)

        assertEquals(0, server.requestCount)
    }

    @Test
    fun transcribeEmptyEnvelopeMapsToAsrEmptyResult() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(422).setBody(TRANSCRIBE_EMPTY_ENVELOPE))
        val failure = runCatching {
            service.transcribe(UUID.randomUUID(), VoiceClip(byteArrayOf(1, 2, 3), "audio/m4a", 1.2))
        }.exceptionOrNull() as? ApiRequestException
        assertEquals(AppError.AsrEmptyResult, failure?.error)
    }

    @Test
    fun transcribeRetriesOnceOnIdempotencyInProgress() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(409).setBody(
                """{"ok":false,"data":null,"error":{"code":"IDEMPOTENCY_IN_PROGRESS","message":"wait","details":{"retry_after_ms":10}},"request_id":"r1","server_time":"2026-09-12T02:00:00Z"}""",
            ),
        )
        server.enqueue(MockResponse().setResponseCode(200).setBody(TRANSCRIBE_SUCCESS_ENVELOPE))

        val result = service.transcribe(UUID.randomUUID(), VoiceClip(byteArrayOf(1, 2, 3), "audio/mp4", 1.5))
        assertEquals("亮着。今天还下雨了。", result.text)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun synthesizeSendsJsonContractAndRewritesPlaybackUrl() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody(SYNTHESIZE_SUCCESS_ENVELOPE))
        val clientId = UUID.fromString("00000000-0000-4000-8000-0000000000c1")
        val messageId = UUID.fromString("10000000-0000-4000-8000-000000000002")

        val result = service.synthesize(clientId = clientId, messageId = messageId)

        val request = checkNotNull(server.takeRequest(2, TimeUnit.SECONDS))
        assertEquals("POST", request.method)
        assertEquals("/api/v1/synthesize", request.path)
        val payload = KelinJson.api.parseToJsonElement(request.body.readUtf8()).jsonObject
        assertEquals(setOf("client_id", "message_id", "voice_profile"), payload.keys)
        assertEquals(clientId.toString().lowercase(), payload.getValue("client_id").jsonPrimitive.content)
        assertEquals(messageId.toString().lowercase(), payload.getValue("message_id").jsonPrimitive.content)
        assertEquals("default", payload.getValue("voice_profile").jsonPrimitive.content)

        assertEquals("audio/mp4", result.mime)
        assertEquals(2400, result.durationMs)
        assertFalse(result.cacheHit)
        assertEquals(Instant.parse("2026-09-12T02:10:00Z"), result.expiresAt)
        assertEquals(server.url("/").toUri().host, result.playbackUrl.host)
        assertEquals(server.url("/").toUri().port, result.playbackUrl.port)
        assertTrue(result.playbackUrl.rawPath.contains("/object/kelin-tts/"))
        assertEquals(15, result.patch.snapshotVersion)
        assertEquals(1, result.patch.quotas!!.single { it.capability == "tts" }.used)
    }

    @Test
    fun chatTurnInlineSpeechAudioMapsDurationAndPlaybackUrl() {
        val serializer = ApiEnvelopeDto.serializer(ChatMutationResultDto.serializer())
        val apiBase = URI("http://192.168.100.212:8000")
        val envelope = KelinJson.api.decodeFromString(serializer, CHAT_INLINE_SPEECH_ENVELOPE)

        val turn = ChatMapper.toDomain(requireNotNull(envelope.data), envelope.serverTime, apiBase)
        val inline = checkNotNull(turn.resource.speechAudio)
        assertEquals(2400, inline.durationMs)
        assertEquals(2400, turn.resource.spiritMessage.speechDurationMs)
        assertEquals("192.168.100.212", inline.playbackUrl.host)
        assertEquals(8000, inline.playbackUrl.port)
    }

    @Test
    fun speechMapperNormalizesAudioMimeAndValidatesMultipart() {
        assertEquals("audio/mp4", SpeechMapper.normalizedAudioMime(" AUDIO/MP4 ; codecs=mp4a "))
        assertTrue(SpeechMapper.isAllowedAudioMime("audio/x-m4a"))
        assertTrue(SpeechMapper.isAllowedAudioMime("audio/aac"))
        assertFalse(SpeechMapper.isAllowedAudioMime("audio/ogg"))
    }

    private companion object {
        val TRANSCRIBE_SUCCESS_ENVELOPE = """
            {
              "ok": true,
              "data": {
                "resource": {
                  "type": "transcript",
                  "text": "亮着。今天还下雨了。",
                  "duration_ms": 1800,
                  "language": "zh",
                  "provider_request_id": null
                },
                "patch": {
                  "snapshot_version": 14,
                  "spirit": null,
                  "room": null
                },
                "quotas": [
                  {
                    "capability": "asr",
                    "used": 1,
                    "limit": 60,
                    "reset_at": "2026-09-12T16:00:00Z"
                  }
                ]
              },
              "error": null,
              "request_id": "fixture-transcribe-success",
              "server_time": "2026-09-12T02:00:00Z"
            }
        """.trimIndent()

        val TRANSCRIBE_EMPTY_ENVELOPE = """
            {
              "ok": false,
              "data": null,
              "error": {
                "code": "ASR_EMPTY_RESULT",
                "message": "empty transcription",
                "retryable": false,
                "details": {"quota": "asr"}
              },
              "request_id": "fixture-transcribe-empty",
              "server_time": "2026-09-12T02:00:01Z"
            }
        """.trimIndent()

        val SYNTHESIZE_SUCCESS_ENVELOPE = """
            {
              "ok": true,
              "data": {
                "resource": {
                  "type": "speech_audio",
                  "audio_url": "https://kelin.invalid/object/kelin-tts/tts/00000000-0000-4000-8000-0000000000a1/10000000-0000-4000-8000-000000000002/default.m4a?exp=1780000000&sig=abc",
                  "mime": "audio/mp4",
                  "duration_ms": 2400,
                  "expires_at": "2026-09-12T02:10:00Z",
                  "cache_hit": false
                },
                "patch": {
                  "snapshot_version": 15,
                  "spirit": null,
                  "room": null
                },
                "quotas": [
                  {
                    "capability": "tts",
                    "used": 1,
                    "limit": 20,
                    "reset_at": "2026-09-12T16:00:00Z"
                  }
                ]
              },
              "error": null,
              "request_id": "fixture-synthesize-success",
              "server_time": "2026-09-12T02:00:02Z"
            }
        """.trimIndent()

        val CHAT_INLINE_SPEECH_ENVELOPE = """
            {
              "ok": true,
              "data": {
                "resource": {
                  "type": "chat_turn",
                  "user_message": {
                    "id": "10000000-0000-4000-8000-000000000001",
                    "content": "亮着。",
                    "client_id": "00000000-0000-4000-8000-0000000000a1",
                    "source_refs": []
                  },
                  "spirit_message": {
                    "id": "10000000-0000-4000-8000-000000000002",
                    "content": "雨下得大的时候，屋檐下会很安静。",
                    "client_id": "10000000-0000-4000-8000-000000000002",
                    "source_refs": []
                  },
                  "conversation_window_id": "40000000-0000-4000-8000-000000000001",
                  "should_extract": false,
                  "usage": { "input_units": 12, "output_units": 8 },
                  "generation_source": "stub",
                  "speech_audio": {
                    "type": "speech_audio",
                    "audio_url": "https://kelin.invalid/object/kelin-tts/tts/inline.m4a?sig=1",
                    "mime": "audio/mp4",
                    "duration_ms": 2400,
                    "expires_at": "2026-09-12T02:10:00Z",
                    "cache_hit": false
                  }
                },
                "patch": {
                  "snapshot_version": 2,
                  "spirit": null,
                  "room": null
                },
                "quotas": []
              },
              "error": null,
              "request_id": "fixture-chat-inline-speech",
              "server_time": "2026-09-12T02:00:00Z"
            }
        """.trimIndent()
    }
}
