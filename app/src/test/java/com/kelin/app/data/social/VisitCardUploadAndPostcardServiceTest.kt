package com.kelin.app.data.social

import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.AccessTokenProvider
import com.kelin.app.data.network.KelinApiClient
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.domain.model.PostcardError
import com.kelin.app.domain.model.VisitCardError
import com.kelin.app.domain.model.VisitCardMediaKind
import com.kelin.app.domain.model.VisitCardUploadTicket
import com.kelin.app.domain.model.VisitCardWrite
import com.kelin.app.domain.rules.VisitCardRules
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.UUID
import java.util.concurrent.TimeUnit

class VisitCardUploadAndPostcardServiceTest {
    private lateinit var server: MockWebServer
    private lateinit var visitCardService: HttpVisitCardService
    private lateinit var postcardService: HttpPostcardService

    @Before
    fun setup() {
        server = MockWebServer().apply { start() }
        val api = KelinApiClient(server.url("/").toUri(), AccessTokenProvider { "social-test-token" })
        visitCardService = HttpVisitCardService(api)
        postcardService = HttpPostcardService(api)
    }

    @After
    fun teardown() {
        server.shutdown()
    }

    @Test
    fun issueUploadSendsStrictJsonContractAndMapsTicket() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody(UPLOAD_TICKET_ENVELOPE))
        val clientId = UUID.fromString("10000000-0000-4000-8000-0000000000a1")

        val ticket = visitCardService.issueUpload(
            kind = VisitCardMediaKind.VOICE,
            mime = VisitCardRules.VOICE_MIME_TYPE,
            sizeBytes = 4096,
            clientId = clientId,
        )

        val request = checkNotNull(server.takeRequest(2, TimeUnit.SECONDS))
        assertEquals("POST", request.method)
        assertEquals("/api/v1/visit-card/uploads", request.path)
        assertEquals("Bearer social-test-token", request.getHeader("Authorization"))

        val payload = KelinJson.api.parseToJsonElement(request.body.readUtf8()).jsonObject
        assertEquals(setOf("client_id", "kind", "mime", "size_bytes"), payload.keys)
        assertEquals(clientId.toString().lowercase(), payload.getValue("client_id").jsonPrimitive.content)
        assertEquals("voice", payload.getValue("kind").jsonPrimitive.content)
        assertEquals("audio/mp4", payload.getValue("mime").jsonPrimitive.content)
        assertEquals(4096, payload.getValue("size_bytes").jsonPrimitive.int)

        assertEquals("visit-cards/u1/voice-1.m4a", ticket.objectKey)
        assertEquals("https://kelin.invalid/object/visit-cards/u1/voice-1.m4a?sig=1", ticket.putUrl)
        assertEquals("2026-09-12T02:15:00Z", ticket.expiresAt)
    }

    @Test
    fun issueUploadRejectsZeroAndOversizedMediaWithoutNetwork() = runBlocking {
        val clientId = UUID.randomUUID()

        val emptyVoice = runCatching {
            visitCardService.issueUpload(VisitCardMediaKind.VOICE, "audio/mp4", 0, clientId)
        }.exceptionOrNull() as? VisitCardError.Service
        assertEquals(AppError.CardVoiceRejected, emptyVoice?.error)

        val oversizedImage = runCatching {
            visitCardService.issueUpload(
                VisitCardMediaKind.IMAGE,
                "image/jpeg",
                VisitCardRules.MAX_MEDIA_BYTES + 1,
                clientId,
            )
        }.exceptionOrNull() as? VisitCardError.Service
        assertEquals(AppError.CardImageRejected, oversizedImage?.error)

        assertEquals(0, server.requestCount)
    }

    @Test
    fun putUploadRewritesKelinInvalidHostAndSendsRawBinaryWithContentType() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200))
        val rawJpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0x01, 0x02, 0xFF.toByte(), 0xD9.toByte())
        val ticket = VisitCardUploadTicket(
            objectKey = "visit-cards/u1/photo.jpg",
            putUrl = "https://kelin.invalid/object/visit-cards/u1/photo.jpg?sig=abc",
            expiresAt = "2026-09-12T02:15:00Z",
        )

        visitCardService.putUpload(ticket, rawJpeg, VisitCardRules.IMAGE_MIME_TYPE)

        val request = checkNotNull(server.takeRequest(2, TimeUnit.SECONDS))
        assertEquals("PUT", request.method)
        assertEquals("/object/visit-cards/u1/photo.jpg?sig=abc", request.path)
        assertNull(request.getHeader("Authorization"))
        assertTrue(request.getHeader("Content-Type").orEmpty().startsWith("image/jpeg"))
        assertArrayEquals(rawJpeg, request.body.readByteArray())
    }

    @Test
    fun saveDraftWriteOmitsNullFieldsAndEncodesMediaKeys() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody(DRAFT_READY_ENVELOPE))
        val clientId = UUID.fromString("20000000-0000-4000-8000-0000000000b2")

        val draft = visitCardService.saveDraftWrite(
            clientId = clientId,
            write = VisitCardWrite(
                body = "窗外起风了。",
                voiceKey = "visit-cards/u1/voice-1.m4a",
                voiceSeconds = 12,
                voiceTitle = "晚风",
                imageKey = "visit-cards/u1/photo.jpg",
                imageTitle = "窗边",
                imageCaption = "刚拍的云",
            ),
        )

        val request = checkNotNull(server.takeRequest(2, TimeUnit.SECONDS))
        assertEquals("PUT", request.method)
        assertEquals("/api/v1/visit-card", request.path)
        val payload = KelinJson.api.parseToJsonElement(request.body.readUtf8()).jsonObject
        assertEquals(clientId.toString().lowercase(), payload.getValue("client_id").jsonPrimitive.content)
        assertEquals("窗外起风了。", payload.getValue("body").jsonPrimitive.content)
        assertEquals("visit-cards/u1/voice-1.m4a", payload.getValue("voice_key").jsonPrimitive.content)
        assertEquals(12, payload.getValue("voice_seconds").jsonPrimitive.int)
        assertEquals("晚风", payload.getValue("voice_title").jsonPrimitive.content)
        assertEquals("visit-cards/u1/photo.jpg", payload.getValue("image_key").jsonPrimitive.content)
        assertEquals("窗边", payload.getValue("image_title").jsonPrimitive.content)
        assertEquals("刚拍的云", payload.getValue("image_caption").jsonPrimitive.content)
        assertFalse(payload.containsKey("reply_title"))

        assertEquals("ready", draft.status)
        assertEquals("visit-cards/u1/voice-1.m4a", draft.voiceKey)
        assertEquals("visit-cards/u1/photo.jpg", draft.imageKey)
    }

    @Test
    fun listPostcardsSendsQueryParamsAndMapsSenderAndNpcCards() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody(POSTCARD_PAGE_ENVELOPE))

        val page = postcardService.listPostcards(unreadOnly = true, cursor = "cur_1", limit = 30)

        val request = checkNotNull(server.takeRequest(2, TimeUnit.SECONDS))
        assertEquals("GET", request.method)
        assertEquals("/api/v1/postcards?unread_only=true&limit=30&cursor=cur_1", request.path)
        assertEquals("Bearer social-test-token", request.getHeader("Authorization"))

        assertEquals(2, page.items.size)
        assertFalse(page.hasMore)
        assertNull(page.nextCursor)

        val first = page.items[0]
        assertTrue(first.isUnread)
        assertEquals("阿年", first.senderTitle)
        assertNotNull(first.sender)
        assertNull(first.npc)
        assertEquals("路过你家窗台，留了一束微光。", first.text)

        val second = page.items[1]
        assertFalse(second.isUnread)
        assertEquals("雾里的灵", second.senderTitle)
        assertNull(second.sender)
        assertNotNull(second.npc)
    }

    @Test
    fun listPostcardsOmitsUnreadOnlyWhenFalseAndRejectsInvalidSenderNpcCombination() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody(POSTCARD_INVALID_BOTH_ENVELOPE))

        val error = runCatching {
            postcardService.listPostcards(unreadOnly = false, cursor = null, limit = 30)
        }.exceptionOrNull() as? PostcardError.Service

        val request = checkNotNull(server.takeRequest(2, TimeUnit.SECONDS))
        assertEquals("/api/v1/postcards?limit=30", request.path)
        assertEquals(AppError.Decoding, error?.error)
    }

    @Test
    fun markPostcardReadSendsPatchContractAndMapsReadAtAndPatch() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody(POSTCARD_READ_ENVELOPE))
        val postcardId = UUID.fromString("50000000-0000-4000-8000-000000000001")
        val clientId = UUID.fromString("60000000-0000-4000-8000-000000000002")

        val result = postcardService.markRead(postcardId = postcardId, clientId = clientId)

        val request = checkNotNull(server.takeRequest(2, TimeUnit.SECONDS))
        assertEquals("PATCH", request.method)
        assertEquals("/api/v1/postcards/50000000-0000-4000-8000-000000000001/read", request.path)
        val payload = KelinJson.api.parseToJsonElement(request.body.readUtf8()).jsonObject
        assertEquals(setOf("client_id"), payload.keys)
        assertEquals(clientId.toString().lowercase(), payload.getValue("client_id").jsonPrimitive.content)

        assertEquals(postcardId, result.postcardId)
        assertEquals("2026-09-12T02:05:00Z", result.readAt)
        assertEquals(7, result.patch.snapshotVersion)
        assertEquals(1, result.upsertedPostcards.size)
        assertFalse(result.upsertedPostcards.single().isUnread)
    }

    private companion object {
        val UPLOAD_TICKET_ENVELOPE = """
            {
              "ok": true,
              "data": {
                "object_key": "visit-cards/u1/voice-1.m4a",
                "put_url": "https://kelin.invalid/object/visit-cards/u1/voice-1.m4a?sig=1",
                "expires_at": "2026-09-12T02:15:00Z"
              },
              "error": null,
              "request_id": "req-upload-1",
              "server_time": "2026-09-12T02:00:00Z"
            }
        """.trimIndent()

        val DRAFT_READY_ENVELOPE = """
            {
              "ok": true,
              "data": {
                "status": "ready",
                "body": "窗外起风了。",
                "voice_key": "visit-cards/u1/voice-1.m4a",
                "voice_seconds": 12,
                "voice_title": "晚风",
                "voice_url": "https://kelin.invalid/object/visit-cards/u1/voice-1.m4a?sig=2",
                "image_key": "visit-cards/u1/photo.jpg",
                "image_title": "窗边",
                "image_caption": "刚拍的云",
                "image_url": "https://kelin.invalid/object/visit-cards/u1/photo.jpg?sig=3"
              },
              "error": null,
              "request_id": "req-draft-1",
              "server_time": "2026-09-12T02:01:00Z"
            }
        """.trimIndent()

        val POSTCARD_PAGE_ENVELOPE = """
            {
              "ok": true,
              "data": {
                "items": [
                  {
                    "id": "50000000-0000-4000-8000-000000000001",
                    "visit_id": "50000000-0000-4000-8000-000000000011",
                    "sender": {
                      "id": "50000000-0000-4000-8000-000000000021",
                      "title": "阿年",
                      "stage": "formed",
                      "public_marks": ["quiet"],
                      "status": "home"
                    },
                    "npc": null,
                    "text": "路过你家窗台，留了一束微光。",
                    "read_at": null,
                    "created_at": "2026-09-12T01:00:00Z",
                    "visit": {
                      "id": "50000000-0000-4000-8000-000000000011",
                      "plan_id": "50000000-0000-4000-8000-000000000031",
                      "destination_index": 0,
                      "status": "completed",
                      "host": {
                        "id": "50000000-0000-4000-8000-000000000021",
                        "title": "阿年",
                        "stage": "formed",
                        "public_marks": [],
                        "status": "home"
                      },
                      "npc": null,
                      "public_context": {
                        "title": "阿年",
                        "stage": "formed",
                        "weather": "rain",
                        "public_marks": []
                      }
                    }
                  },
                  {
                    "id": "50000000-0000-4000-8000-000000000002",
                    "visit_id": "50000000-0000-4000-8000-000000000012",
                    "sender": null,
                    "npc": {
                      "npc_id": "npc_mist",
                      "title": "雾里的灵",
                      "public_marks": []
                    },
                    "text": "雾散前路过了一次。",
                    "read_at": "2026-09-12T01:30:00Z",
                    "created_at": "2026-09-12T01:10:00Z",
                    "visit": {
                      "id": "50000000-0000-4000-8000-000000000012",
                      "plan_id": "50000000-0000-4000-8000-000000000032",
                      "destination_index": 1,
                      "status": "completed",
                      "host": null,
                      "npc": {
                        "npc_id": "npc_mist",
                        "title": "雾里的灵",
                        "public_marks": []
                      },
                      "public_context": {
                        "title": "雾里的灵",
                        "stage": "whelp",
                        "weather": "mist",
                        "public_marks": []
                      }
                    }
                  }
                ],
                "next_cursor": null,
                "has_more": false,
                "snapshot_at": "2026-09-12T02:00:00Z"
              },
              "error": null,
              "request_id": "req-postcards-1",
              "server_time": "2026-09-12T02:00:00Z"
            }
        """.trimIndent()

        val POSTCARD_INVALID_BOTH_ENVELOPE = """
            {
              "ok": true,
              "data": {
                "items": [
                  {
                    "id": "50000000-0000-4000-8000-000000000001",
                    "visit_id": "50000000-0000-4000-8000-000000000011",
                    "sender": {
                      "id": "50000000-0000-4000-8000-000000000021",
                      "title": "阿年",
                      "stage": "formed",
                      "public_marks": [],
                      "status": "home"
                    },
                    "npc": {
                      "npc_id": "npc_mist",
                      "title": "雾里的灵",
                      "public_marks": []
                    },
                    "text": "invalid",
                    "read_at": null,
                    "created_at": "2026-09-12T01:00:00Z",
                    "visit": {
                      "id": "50000000-0000-4000-8000-000000000011",
                      "plan_id": "50000000-0000-4000-8000-000000000031",
                      "destination_index": 0,
                      "status": "completed",
                      "host": null,
                      "npc": {
                        "npc_id": "npc_mist",
                        "title": "雾里的灵",
                        "public_marks": []
                      },
                      "public_context": {
                        "title": "雾里的灵",
                        "stage": "whelp",
                        "weather": "mist",
                        "public_marks": []
                      }
                    }
                  }
                ],
                "next_cursor": null,
                "has_more": false,
                "snapshot_at": "2026-09-12T02:00:00Z"
              },
              "error": null,
              "request_id": "req-postcards-invalid",
              "server_time": "2026-09-12T02:00:00Z"
            }
        """.trimIndent()

        val POSTCARD_READ_ENVELOPE = """
            {
              "ok": true,
              "data": {
                "resource": {
                  "id": "50000000-0000-4000-8000-000000000001",
                  "read_at": "2026-09-12T02:05:00Z"
                },
                "patch": {
                  "snapshot_version": 7,
                  "postcards_upsert": [
                    {
                      "id": "50000000-0000-4000-8000-000000000001",
                      "visit_id": "50000000-0000-4000-8000-000000000011",
                      "sender": {
                        "id": "50000000-0000-4000-8000-000000000021",
                        "title": "阿年",
                        "stage": "formed",
                        "public_marks": ["quiet"],
                        "status": "home"
                      },
                      "npc": null,
                      "text": "路过你家窗台，留了一束微光。",
                      "read_at": "2026-09-12T02:05:00Z",
                      "created_at": "2026-09-12T01:00:00Z",
                      "visit": {
                        "id": "50000000-0000-4000-8000-000000000011",
                        "plan_id": "50000000-0000-4000-8000-000000000031",
                        "destination_index": 0,
                        "status": "completed",
                        "host": {
                          "id": "50000000-0000-4000-8000-000000000021",
                          "title": "阿年",
                          "stage": "formed",
                          "public_marks": [],
                          "status": "home"
                        },
                        "npc": null,
                        "public_context": {
                          "title": "阿年",
                          "stage": "formed",
                          "weather": "rain",
                          "public_marks": []
                        }
                      }
                    }
                  ]
                },
                "quotas": [],
                "events": []
              },
              "error": null,
              "request_id": "req-postcard-read-1",
              "server_time": "2026-09-12T02:05:00Z"
            }
        """.trimIndent()
    }
}
