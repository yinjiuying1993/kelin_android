package com.kelin.app.feature.social

import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asReader
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.dto.VisitCardReplyResultDto
import com.kelin.app.data.network.dto.VisitCardSealedDto
import com.kelin.app.data.network.dto.VisitFootprintPageDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.data.social.VisitCardClientIdStore
import com.kelin.app.data.social.VisitCardMapper
import com.kelin.app.data.social.FakeVisitCardService
import com.kelin.app.domain.model.VisitCardBox
import com.kelin.app.domain.model.VisitCardError
import com.kelin.app.domain.model.VisitCardReplyStatus
import com.kelin.app.domain.rules.VisitCardSettlementBan
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class VisitCardReadReplyTest {
    private val json = KelinJson.api
    private val bootstrapSerializer = ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())
    private val pageSerializer = ApiEnvelopeDto.serializer(VisitFootprintPageDto.serializer())
    private val detailSerializer = ApiEnvelopeDto.serializer(VisitCardSealedDto.serializer())
    private val replySerializer = ApiEnvelopeDto.serializer(VisitCardReplyResultDto.serializer())
    private val account = UUID.fromString("10000000-0000-4000-8000-000000000001")
    private val cardId = UUID.fromString("40000000-0000-4000-8000-000000000001")

    @Test
    fun inboxOpensReadOnlyLetterAndReplyDoesNotTouchMemory() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val page = loadPage()
        val detail = loadDetail()
        val service = FakeVisitCardService(
            listFactory = { page },
            detailFactory = { detail },
            replyFactory = { _, _, clientId ->
                loadReply().copy(clientId = clientId)
            },
        )
        val ids = VisitCardClientIdStore()
        val feature = VisitCardFeatureModel(
            session = store.asReader(),
            visitCards = service,
            clientIds = ids,
            accountUserId = account,
        )
        feature.refresh(VisitCardBox.INBOX)
        assertEquals("/visit-cards?box=inbox&limit=20", service.lastPath)
        feature.open(cardId)
        assertEquals("路过你家，灯还亮着。", feature.letterText)
        assertFalse(feature.cards.single().unread)
        assertTrue(feature.canReply)
        assertEquals("/visit-cards/$cardId/read", service.lastPath)

        feature.replyDraft = "灯给你留着。"
        feature.submitReply()
        assertNull(feature.mutationError)
        assertEquals(VisitCardReplyStatus.RETURNED, feature.detail?.row?.replyStatus)
        assertEquals("灯给你留着。", feature.lastReply?.body)
        assertEquals("/visit-cards/$cardId/reply", service.lastPath)
        assertNull(ids.peek(cardId, account))
        assertEquals(1, store.snapshotVersion)
        assertTrue(store.snapshot?.latestMemories.orEmpty().isEmpty())
        assertFalse(feature.canReply)

        val methods = VisitCardFeatureModel::class.java.methods.map { it.name }
        for (banned in listOf("editSealed", "writeMemory", "inventReply")) {
            assertTrue(methods.none { it.contains(banned, ignoreCase = true) })
        }
        assertTrue(runCatching { VisitCardSettlementBan.writeLetterIntoMemory() }.isFailure)
    }

    @Test
    fun outboxAndEmptyReplyStayClosed() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val page = loadPage()
        val detail = loadDetail()
        val service = FakeVisitCardService(
            listFactory = { page },
            detailFactory = { detail },
            replyFactory = { _, _, clientId -> loadReply().copy(clientId = clientId) },
        )
        val feature = VisitCardFeatureModel(
            session = store.asReader(),
            visitCards = service,
        )
        feature.refresh(VisitCardBox.OUTBOX)
        feature.open(cardId)
        assertNull(feature.emptyCopy)
        assertFalse(feature.canReply)
        feature.replyDraft = "不该发出去"
        feature.submitReply()
        assertEquals(VisitCardError.NotAllowed, feature.mutationError)
        assertNull(feature.lastReply)
        assertEquals(1, store.snapshotVersion)

        feature.refresh(VisitCardBox.INBOX)
        feature.open(cardId)
        feature.replyDraft = "   "
        feature.submitReply()
        assertEquals(VisitCardError.InvalidInput, feature.mutationError)
        assertNull(feature.lastReply)
    }

    private fun loadPage() = VisitCardMapper.toDomain(
        requireNotNull(json.decodeFromString(pageSerializer, read("fixtures/visit_cards/inbox.json")).data),
    )

    private fun loadDetail() = VisitCardMapper.toDomain(
        requireNotNull(json.decodeFromString(detailSerializer, read("fixtures/visit_cards/detail.json")).data),
    )

    private fun loadReply() = VisitCardMapper.toDomain(
        requireNotNull(json.decodeFromString(replySerializer, read("fixtures/visit_cards/reply.json")).data),
    )

    private fun loadBootstrap(path: String) =
        BootstrapMapper.toDomain(json.decodeFromString(bootstrapSerializer, read(path)))

    private fun read(path: String): String {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return stream.bufferedReader().use { it.readText() }
    }
}
