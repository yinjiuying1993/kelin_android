package com.kelin.app.feature.spiritchat

import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asReader
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.data.spiritchat.SpiritChatClearQueue
import com.kelin.app.data.spiritchat.SpiritChatReadGate
import com.kelin.app.data.spiritchat.SpiritChatSendQueue
import com.kelin.app.data.spiritchat.SpiritChatService
import com.kelin.app.data.spiritchat.SpiritChatSocket
import com.kelin.app.data.spiritchat.SpiritChatSocketListener
import com.kelin.app.domain.model.BootstrapSnapshot
import com.kelin.app.domain.model.SpiritChatMessage
import com.kelin.app.domain.model.SpiritChatMessagePage
import com.kelin.app.domain.model.SpiritChatOpenResult
import com.kelin.app.domain.model.SpiritChatSocketEvent
import com.kelin.app.domain.model.SpiritChatThreadPage
import com.kelin.app.domain.model.SpiritChatThreadSummary
import com.kelin.app.domain.rules.SpiritChatClearRules
import com.kelin.app.domain.rules.SpiritChatTimeRules
import com.kelin.app.domain.rules.SpiritChatTranscriptItem
import com.kelin.app.domain.rules.SpiritChatTranscriptRules
import com.kelin.app.domain.rules.SpiritChatUnreadRules
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

class SpiritChatPresentationRulesTest {
    private val shanghai = ZoneId.of("Asia/Shanghai")
    // 2026-12-14 18:30:00 +08:00
    private val now = Instant.parse("2026-12-14T10:30:00Z")

    private val peerSpiritId = UUID.fromString("20000000-0000-4000-8000-0000000000a1")
    private val threadId1 = UUID.fromString("30000000-0000-4000-8000-0000000000b1")
    private val threadId2 = UUID.fromString("30000000-0000-4000-8000-0000000000b2")
    private val clientId = UUID.fromString("40000000-0000-4000-8000-0000000000c1")

    @Test
    fun timeRulesFormatSameDayYesterdaySameYearAndCrossYear() {
        // Same day: 2026-12-14 09:05 +08:00
        val sameDay = "2026-12-14T01:05:12.456Z"
        assertEquals("09:05", SpiritChatTimeRules.listTimeLabel(sameDay, now = now, zoneId = shanghai))
        assertEquals("今天", SpiritChatTimeRules.dayLabel(Instant.parse(sameDay), now = now, zoneId = shanghai))

        // Yesterday: 2026-12-13 23:40 +08:00
        val yesterday = "2026-12-13T15:40:00Z"
        assertEquals("昨天", SpiritChatTimeRules.listTimeLabel(yesterday, now = now, zoneId = shanghai))
        assertEquals("昨天", SpiritChatTimeRules.dayLabel(Instant.parse(yesterday), now = now, zoneId = shanghai))

        // Earlier same year: 2026-08-03 12:00 +08:00
        val sameYear = "2026-08-03T12:00:00+08:00"
        assertEquals("8月3日", SpiritChatTimeRules.listTimeLabel(sameYear, now = now, zoneId = shanghai))
        assertEquals("8月3日", SpiritChatTimeRules.dayLabel(SpiritChatTimeRules.parseInstant(sameYear)!!, now = now, zoneId = shanghai))

        // Previous year: 2025-12-31 20:00 +08:00
        val prevYear = "2025-12-31T12:00:00Z"
        assertEquals("2025年12月31日", SpiritChatTimeRules.listTimeLabel(prevYear, now = now, zoneId = shanghai))
        assertEquals("2025年12月31日", SpiritChatTimeRules.dayLabel(Instant.parse(prevYear), now = now, zoneId = shanghai))

        // Invalid / blank returns empty
        assertEquals("", SpiritChatTimeRules.listTimeLabel("", now = now, zoneId = shanghai))
        assertEquals("", SpiritChatTimeRules.listTimeLabel("not-a-timestamp", now = now, zoneId = shanghai))
    }

    @Test
    fun transcriptGroupsByDayAndMinuteAndOrdersConfirmedBeforePending() {
        val id1 = UUID.fromString("50000000-0000-4000-8000-000000000001")
        val id2 = UUID.fromString("50000000-0000-4000-8000-000000000002")
        val id3 = UUID.fromString("50000000-0000-4000-8000-000000000003")
        val id4 = UUID.fromString("50000000-0000-4000-8000-000000000004")
        val pendingId = UUID.fromString("60000000-0000-4000-8000-000000000001")

        // Intentionally shuffled input order
        val messages = listOf(
            SpiritChatMessage(id = null, seq = null, mine = true, text = "待发", createdAt = null, pendingClientId = pendingId),
            SpiritChatMessage(id = id4, seq = 4, mine = true, text = "今天第二分钟", createdAt = "2026-12-14T10:12:05Z"),
            SpiritChatMessage(id = id2, seq = 2, mine = false, text = "今天第一分钟-1", createdAt = "2026-12-14T10:10:05Z"),
            SpiritChatMessage(id = id3, seq = 3, mine = true, text = "今天第一分钟-2", createdAt = "2026-12-14T10:10:55Z"),
            SpiritChatMessage(id = id1, seq = 1, mine = false, text = "昨天的消息", createdAt = "2026-12-13T10:10:00Z"),
        )

        val items = SpiritChatTranscriptRules.items(messages, now = now, zoneId = shanghai)

        assertEquals(
            listOf(
                "day:昨天",
                "time:昨天",
                "msg:昨天的消息",
                "day:今天",
                "time:18:10",
                "msg:今天第一分钟-1",
                "msg:今天第一分钟-2",
                "time:18:12",
                "msg:今天第二分钟",
                "msg:待发",
            ),
            items.map { item ->
                when (item) {
                    is SpiritChatTranscriptItem.Day -> "day:${item.label}"
                    is SpiritChatTranscriptItem.Time -> "time:${item.label}"
                    is SpiritChatTranscriptItem.Message -> "msg:${item.message.text}"
                }
            },
        )
    }

    @Test
    fun transcriptHandlesPendingOnlyMessagesWithoutTimeRow() {
        val pendingId = UUID.fromString("60000000-0000-4000-8000-000000000002")
        val items = SpiritChatTranscriptRules.items(
            messages = listOf(
                SpiritChatMessage(id = null, seq = null, mine = true, text = "第一句", createdAt = null, pendingClientId = pendingId),
            ),
            now = now,
            zoneId = shanghai,
        )
        assertEquals(2, items.size)
        assertEquals(SpiritChatTranscriptItem.Day("今天"), items[0])
        assertTrue(items[1] is SpiritChatTranscriptItem.Message)
    }

    @Test
    fun unreadRulesCapBadgeAt99PlusAndRecomputeTotals() {
        assertFalse(SpiritChatUnreadRules.hasUnread(0))
        assertFalse(SpiritChatUnreadRules.hasUnread(-3))
        assertTrue(SpiritChatUnreadRules.hasUnread(1))

        assertNull(SpiritChatUnreadRules.badgeText(0))
        assertNull(SpiritChatUnreadRules.badgeText(-1))
        assertEquals("1", SpiritChatUnreadRules.badgeText(1))
        assertEquals("99", SpiritChatUnreadRules.badgeText(99))
        assertEquals("99+", SpiritChatUnreadRules.badgeText(100))
        assertEquals("99+", SpiritChatUnreadRules.badgeText(320))

        val total = SpiritChatUnreadRules.totalUnread(
            listOf(
                summary(threadId1, "雾生", unread = 4),
                summary(threadId2, "素纸", unread = -2),
            ),
        )
        assertEquals(4, total)
    }

    @Test
    fun clearRulesRequireConfirmationAndUpdateUnreadOnHideAndReveal() = runTest {
        assertFalse(SpiritChatClearRules.canClear(threadId1, confirmed = false))
        assertFalse(SpiritChatClearRules.canClear(null, confirmed = true))
        assertTrue(SpiritChatClearRules.canClear(threadId1, confirmed = true))

        val service = FakeService(
            SpiritChatThreadPage(
                items = listOf(
                    summary(threadId1, "雾生", unread = 3),
                    summary(threadId2, "素纸", unread = 2),
                ),
                unreadTotal = 5,
                hasMore = false,
                nextCursor = null,
            ),
        )
        val socket = FakeSocket()
        val model = SpiritChatListModel(
            session = sessionWithSpirit(),
            service = service,
            socket = socket,
            idGenerator = { clientId },
        )
        model.load()
        assertEquals(5, model.unreadTotal)

        // Unconfirmed delete does nothing
        assertNull(model.clearThread(threadId1, confirmed = false))
        assertTrue(socket.sentClears.isEmpty())
        assertFalse(socket.clearQueue.contains(threadId1))

        // Confirmed delete sends thread.clear and stays idempotent
        val sentClientId = model.clearThread(threadId1, confirmed = true)
        assertEquals(clientId, sentClientId)
        assertTrue(socket.clearQueue.contains(threadId1))
        assertEquals(1, socket.sentClears.size)

        // Server acknowledges hidden -> removes thread and subtracts its unread count
        model.handleEvent(
            SpiritChatSocketEvent.ThreadUpdated(
                threadId = threadId1,
                hidden = true,
                unread = 0,
                peerSpiritId = null,
                displayName = null,
                avatarUrl = null,
                ownAvatarUrl = null,
                available = null,
                text = null,
                createdAt = null,
            ),
        )
        assertEquals(listOf(threadId2), model.items.map { it.threadId })
        assertEquals(2, model.unreadTotal)
        assertFalse(socket.clearQueue.contains(threadId1))

        // Reading thread2 sets unread to 0 and recomputes unreadTotal
        model.handleEvent(
            SpiritChatSocketEvent.ThreadUpdated(
                threadId = threadId2,
                hidden = false,
                unread = 0,
                peerSpiritId = null,
                displayName = null,
                avatarUrl = null,
                ownAvatarUrl = null,
                available = null,
                text = null,
                createdAt = null,
            ),
        )
        assertEquals(0, model.items.first().unread)
        assertEquals(0, model.unreadTotal)

        // Incoming peer message bumps unread by 1; own message keeps unread unchanged
        model.handleEvent(
            SpiritChatSocketEvent.MessageCreated(
                threadId = threadId2,
                messageId = UUID.randomUUID(),
                seq = 10,
                text = "对方新消息",
                mine = false,
                createdAt = "2026-12-14T10:20:00Z",
            ),
        )
        assertEquals(1, model.items.first().unread)
        assertEquals(1, model.unreadTotal)

        model.handleEvent(
            SpiritChatSocketEvent.MessageCreated(
                threadId = threadId2,
                messageId = UUID.randomUUID(),
                seq = 11,
                text = "我方回复",
                mine = true,
                createdAt = "2026-12-14T10:21:00Z",
            ),
        )
        assertEquals(1, model.items.first().unread)
        assertEquals(1, model.unreadTotal)

        // Revealed previously hidden thread reappears at top with its unread count
        model.handleEvent(
            SpiritChatSocketEvent.ThreadUpdated(
                threadId = threadId1,
                hidden = false,
                unread = 2,
                peerSpiritId = peerSpiritId,
                displayName = "雾生",
                avatarUrl = null,
                ownAvatarUrl = null,
                available = true,
                text = "又来找你了",
                createdAt = "2026-12-14T10:25:00Z",
            ),
        )
        assertEquals(listOf(threadId1, threadId2), model.items.map { it.threadId })
        assertEquals(3, model.unreadTotal)
    }

    private fun summary(id: UUID, name: String, unread: Int) = SpiritChatThreadSummary(
        threadId = id,
        spiritId = peerSpiritId,
        displayName = name,
        avatarUrl = null,
        peerAvailable = true,
        text = "最新消息",
        createdAt = "2026-12-14T10:00:00Z",
        unread = unread,
    )

    private fun sessionWithSpirit() = SessionStore().also {
        val envelope = ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream("fixtures/bootstrap/just_created.json"))
        val snapshot: BootstrapSnapshot = BootstrapMapper.toDomain(
            KelinJson.api.decodeFromString(envelope, stream.bufferedReader().use { r -> r.readText() }),
        )
        it.replace(snapshot)
    }.asReader()

    private class FakeService(private val page: SpiritChatThreadPage) : SpiritChatService {
        override suspend fun listThreads(cursor: String?): SpiritChatThreadPage = page
        override suspend fun openBySpirit(spiritId: UUID): SpiritChatOpenResult = error("unused")
        override suspend fun listMessages(threadId: UUID, cursor: String?): SpiritChatMessagePage = error("unused")
    }

    private class FakeSocket : SpiritChatSocket {
        override var isConnected: Boolean = true
        override var isSuspended: Boolean = false
        override val sendQueue: SpiritChatSendQueue = SpiritChatSendQueue()
        override val clearQueue: SpiritChatClearQueue = SpiritChatClearQueue()
        override val readGate: SpiritChatReadGate = SpiritChatReadGate()
        val sentClears = mutableListOf<Pair<UUID, UUID>>()

        override fun connect() = Unit
        override fun disconnect() = Unit
        override fun sendMessage(clientId: UUID, peerSpiritId: UUID, text: String): Boolean = true
        override fun sendRead(threadId: UUID): Boolean = true
        override fun sendClear(clientId: UUID, threadId: UUID): Boolean {
            sentClears += clientId to threadId
            return true
        }
        override fun flushPendingSends() = Unit
        override fun flushPendingClears() = Unit
        override fun addListener(listener: SpiritChatSocketListener) = Unit
        override fun removeListener(listener: SpiritChatSocketListener) = Unit
    }
}
