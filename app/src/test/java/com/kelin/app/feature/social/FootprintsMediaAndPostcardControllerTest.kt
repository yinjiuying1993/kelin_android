package com.kelin.app.feature.social

import com.kelin.app.core.session.SessionPatchApplier
import com.kelin.app.core.session.SessionSnapshotReader
import com.kelin.app.data.social.FakeFriendService
import com.kelin.app.data.social.FakePostcardService
import com.kelin.app.data.social.FriendDeleteService
import com.kelin.app.data.social.OutgoingVisitCardService
import com.kelin.app.data.social.VisitCardDraftDto
import com.kelin.app.data.social.VisitCardMediaUploadService
import com.kelin.app.data.social.VisitCardService
import com.kelin.app.domain.model.BootstrapSnapshot
import com.kelin.app.domain.model.Postcard
import com.kelin.app.domain.model.PostcardError
import com.kelin.app.domain.model.PostcardPage
import com.kelin.app.domain.model.PostcardReadResult
import com.kelin.app.domain.model.PresenceStatus
import com.kelin.app.domain.model.PublicSpiritProfile
import com.kelin.app.domain.model.SessionPatch
import com.kelin.app.domain.model.SpiritStage
import com.kelin.app.domain.model.VisitCardBox
import com.kelin.app.domain.model.VisitCardDetail
import com.kelin.app.domain.model.VisitCardKind
import com.kelin.app.domain.model.VisitCardMediaKind
import com.kelin.app.domain.model.VisitCardPage
import com.kelin.app.domain.model.VisitCardPeer
import com.kelin.app.domain.model.VisitCardReply
import com.kelin.app.domain.model.VisitCardReplyDraft
import com.kelin.app.domain.model.VisitCardReplyStatus
import com.kelin.app.domain.model.VisitCardRow
import com.kelin.app.domain.model.VisitCardUploadTicket
import com.kelin.app.domain.model.VisitCardWrite
import com.kelin.app.domain.model.VisitContext
import com.kelin.app.domain.model.VisitPublic
import com.kelin.app.domain.rules.VisitCardRules
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class FootprintsMediaAndPostcardControllerTest {
    private val accountId = UUID.fromString("10000000-0000-4000-8000-000000000001")
    private val postcardId = UUID.fromString("50000000-0000-4000-8000-000000000001")
    private val cardId = UUID.fromString("40000000-0000-4000-8000-000000000001")

    @Test
    fun refreshAllLoadsPostcardsAndOpenPostcardMarksRead() = runBlocking {
        val appliedPatches = mutableListOf<SessionPatch>()
        val postcard = samplePostcard(readAt = null)
        val postcardService = FakePostcardService(
            listFactory = { _, _, _ ->
                PostcardPage(
                    items = listOf(postcard),
                    nextCursor = null,
                    hasMore = false,
                    snapshotAt = "2026-09-12T02:00:00Z",
                )
            },
            readFactory = { id, _ ->
                PostcardReadResult(
                    postcardId = id,
                    readAt = "2026-09-12T02:05:00Z",
                    patch = SessionPatch(snapshotVersion = 4),
                    upsertedPostcards = listOf(postcard.copy(readAt = "2026-09-12T02:05:00Z")),
                )
            },
        )
        val controller = makeController(
            postcardService = postcardService,
            onPatch = { appliedPatches += it },
        )

        controller.refreshAll(isOffline = false)
        assertEquals(1, controller.state.value.postcards.size)
        assertTrue(controller.state.value.hasUnreadPostcards)
        assertTrue(controller.state.value.hasUnreadInbox)

        controller.openPostcard(postcardId, isOffline = false)
        assertFalse(controller.state.value.hasUnreadPostcards)
        assertEquals("2026-09-12T02:05:00Z", controller.state.value.postcards.single().readAt)
        assertEquals(1, appliedPatches.size)
        assertEquals(4, appliedPatches.single().snapshotVersion)
    }

    @Test
    fun markPostcardReadRollsBackOnFailureAndShowsBanner() = runBlocking {
        val postcard = samplePostcard(readAt = null)
        val postcardService = FakePostcardService(
            listFactory = { _, _, _ ->
                PostcardPage(listOf(postcard), null, false, "2026-09-12T02:00:00Z")
            },
        )
        val controller = makeController(postcardService = postcardService)

        controller.refreshAll(isOffline = false)
        assertTrue(controller.state.value.postcards.single().isUnread)

        postcardService.failWith = PostcardError.OfflineBlocked
        val ok = controller.markPostcardRead(postcardId, isOffline = false)
        assertFalse(ok)
        assertTrue(controller.state.value.postcards.single().isUnread)
        assertEquals("连不上，房间还在", controller.state.value.bannerMessage)
    }

    @Test
    fun saveOutgoingDraftUploadsVoiceAndImageBeforePutDraft() = runBlocking {
        val uploader = RecordingUploadService()
        val outgoing = RecordingOutgoingService()
        val controller = makeController(
            outgoingCardService = outgoing,
            mediaUploadService = uploader,
        )

        val saved = controller.saveOutgoingDraft(
            submission = LetterDraftSubmission(
                body = "带去一片晚风",
                voiceData = byteArrayOf(1, 2, 3, 4),
                voiceDurationSeconds = 14.6,
                voiceTitle = "私语",
                imageJpeg = byteArrayOf(9, 8, 7, 6),
                imageTitle = "窗影",
                imageCaption = "傍晚",
            ),
            isOffline = false,
        )

        assertTrue(saved)
        assertEquals(listOf(VisitCardMediaKind.VOICE, VisitCardMediaKind.IMAGE), uploader.issuedKinds)
        assertEquals(2, uploader.putCount)
        val write = checkNotNull(outgoing.lastWrite)
        assertEquals("带去一片晚风", write.body)
        assertEquals("uploaded/voice", write.voiceKey)
        assertEquals(15, write.voiceSeconds)
        assertEquals("私语", write.voiceTitle)
        assertEquals("uploaded/image", write.imageKey)
        assertEquals("窗影", write.imageTitle)
        assertEquals("傍晚", write.imageCaption)
        assertTrue(controller.state.value.outgoingDraftReady)
    }

    @Test
    fun saveOutgoingDraftRejectsOversizedMediaWithIosCopy() = runBlocking {
        val uploader = RecordingUploadService()
        val outgoing = RecordingOutgoingService()
        val controller = makeController(
            outgoingCardService = outgoing,
            mediaUploadService = uploader,
        )

        val saved = controller.saveOutgoingDraft(
            submission = LetterDraftSubmission(
                body = "",
                voiceData = ByteArray(VisitCardRules.MAX_MEDIA_BYTES + 1),
                voiceDurationSeconds = 10.0,
            ),
            isOffline = false,
        )

        assertFalse(saved)
        assertEquals(0, uploader.putCount)
        assertEquals(null, outgoing.lastWrite)
        assertEquals("这段语音不能带去", controller.state.value.bannerMessage)
    }

    @Test
    fun submitReplySupportsVoiceAndImageWithoutText() = runBlocking {
        val uploader = RecordingUploadService()
        val visitCardService = RecordingVisitCardService(cardId)
        val controller = makeController(
            visitCardService = visitCardService,
            mediaUploadService = uploader,
        )

        controller.openCard(cardId, isOffline = false)
        val ok = controller.submitReply(
            cardId = cardId,
            submission = ReplyCardSubmission(
                body = "",
                replyTitle = "微声",
                voiceData = byteArrayOf(1, 2, 3),
                voiceDurationSeconds = 5.2,
                imageJpeg = byteArrayOf(4, 5, 6),
            ),
            isOffline = false,
        )

        assertTrue(ok)
        assertEquals(listOf(VisitCardMediaKind.VOICE, VisitCardMediaKind.IMAGE), uploader.issuedKinds)
        val replyWrite = checkNotNull(visitCardService.lastReplyWrite)
        assertEquals(null, replyWrite.body)
        assertEquals("uploaded/voice", replyWrite.voiceKey)
        assertEquals(5, replyWrite.voiceSeconds)
        assertEquals("uploaded/image", replyWrite.imageKey)
        assertEquals("微声", replyWrite.replyTitle)
    }

    private fun makeController(
        visitCardService: VisitCardService = RecordingVisitCardService(cardId),
        outgoingCardService: OutgoingVisitCardService = RecordingOutgoingService(),
        mediaUploadService: VisitCardMediaUploadService = RecordingUploadService(),
        postcardService: FakePostcardService = FakePostcardService(),
        onPatch: (SessionPatch) -> Unit = {},
    ): FootprintsController {
        val session = object : SessionSnapshotReader {
            override val snapshot: BootstrapSnapshot? = null
        }
        val applier = object : SessionPatchApplier {
            override fun applyAuthoritativePatch(patch: SessionPatch) {
                onPatch(patch)
            }
        }
        return FootprintsController(
            session = session,
            patchApplier = applier,
            visitCardService = visitCardService,
            outgoingCardService = outgoingCardService,
            mediaUploadService = mediaUploadService,
            postcardService = postcardService,
            friendService = FakeFriendService(),
            friendDeleteService = object : FriendDeleteService {
                override suspend fun deleteFriend(friendId: UUID, clientId: UUID) = Unit
            },
            accountUserId = accountId,
        )
    }

    private fun samplePostcard(readAt: String?): Postcard {
        val sender = PublicSpiritProfile(
            id = UUID.fromString("50000000-0000-4000-8000-000000000021"),
            title = "阿年",
            stage = SpiritStage.FORMED,
            publicMarks = listOf("quiet"),
            status = PresenceStatus.HOME,
        )
        return Postcard(
            id = postcardId,
            visitId = UUID.fromString("50000000-0000-4000-8000-000000000011"),
            sender = sender,
            npc = null,
            text = "路过你家窗台，留了一束微光。",
            readAt = readAt,
            createdAt = "2026-09-12T01:00:00Z",
            visit = VisitPublic(
                id = UUID.fromString("50000000-0000-4000-8000-000000000011"),
                planId = UUID.fromString("50000000-0000-4000-8000-000000000031"),
                destinationIndex = 0,
                status = "completed",
                host = sender,
                npc = null,
                publicContext = VisitContext(
                    title = "阿年",
                    stage = SpiritStage.FORMED,
                    weather = "rain",
                ),
            ),
        )
    }

    private class RecordingUploadService : VisitCardMediaUploadService {
        val issuedKinds = mutableListOf<VisitCardMediaKind>()
        var putCount: Int = 0

        override suspend fun issueUpload(
            kind: VisitCardMediaKind,
            mime: String,
            sizeBytes: Int,
            clientId: UUID,
        ): VisitCardUploadTicket {
            issuedKinds += kind
            return VisitCardUploadTicket(
                objectKey = "uploaded/${kind.wireValue}",
                putUrl = "https://example.com/upload/${kind.wireValue}",
                expiresAt = "2026-09-12T02:15:00Z",
            )
        }

        override suspend fun putUpload(ticket: VisitCardUploadTicket, data: ByteArray, mime: String) {
            putCount += 1
        }
    }

    private class RecordingOutgoingService : OutgoingVisitCardService {
        var lastWrite: VisitCardWrite? = null

        override suspend fun fetchDraft(): VisitCardDraftDto = VisitCardDraftDto(status = "empty")

        override suspend fun saveDraft(clientId: UUID, body: String?): VisitCardDraftDto =
            saveDraftWrite(clientId, VisitCardWrite(body = body))

        override suspend fun saveDraftWrite(clientId: UUID, write: VisitCardWrite): VisitCardDraftDto {
            lastWrite = write
            return VisitCardDraftDto(
                status = if (write.isEmpty) "empty" else "ready",
                body = write.body,
                voiceKey = write.voiceKey,
                voiceSeconds = write.voiceSeconds,
                voiceTitle = write.voiceTitle,
                imageKey = write.imageKey,
                imageTitle = write.imageTitle,
                imageCaption = write.imageCaption,
            )
        }
    }

    private class RecordingVisitCardService(
        private val sampleCardId: UUID,
    ) : VisitCardService {
        var lastReplyWrite: VisitCardWrite? = null

        private val row = VisitCardRow(
            id = sampleCardId,
            kind = VisitCardKind.VISIT,
            official = false,
            unread = true,
            occurredAt = "2026-09-12T01:00:00Z",
            peer = VisitCardPeer("阿年", SpiritStage.FORMED),
            isDefault = false,
            body = "来看看你。",
            replyStatus = null,
        )

        override suspend fun list(box: VisitCardBox, cursor: String?, limit: Int): VisitCardPage =
            VisitCardPage(items = if (box == VisitCardBox.INBOX) listOf(row) else emptyList(), nextCursor = null, hasMore = false)

        override suspend fun detail(cardId: UUID): VisitCardDetail =
            VisitCardDetail(row = row, reply = null)

        override suspend fun markRead(cardId: UUID): UUID = cardId

        override suspend fun reply(cardId: UUID, draft: VisitCardReplyDraft, clientId: UUID): VisitCardReply =
            replyWithMedia(cardId, VisitCardWrite(body = draft.body, replyTitle = draft.replyTitle), clientId)

        override suspend fun replyWithMedia(cardId: UUID, write: VisitCardWrite, clientId: UUID): VisitCardReply {
            lastReplyWrite = write
            return VisitCardReply(
                id = UUID.randomUUID(),
                status = VisitCardReplyStatus.OPEN,
                body = write.body,
                replyTitle = write.replyTitle,
                clientId = clientId,
                voiceKey = write.voiceKey,
                voiceSeconds = write.voiceSeconds,
                imageKey = write.imageKey,
            )
        }
    }
}
