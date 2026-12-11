package com.kelin.app.domain.rules

import com.kelin.app.domain.model.ChatMessage
import com.kelin.app.domain.model.ChatMessageStatus
import com.kelin.app.domain.model.ChatRole
import com.kelin.app.domain.model.ChatSessionOverlay
import com.kelin.app.domain.model.ChatSource
import com.kelin.app.domain.model.SpiritStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class ChatRulesTest {
    @Test
    fun overlayDerivesAddressAndNeverBecomesMemoryRows() {
        val named = ChatOverlayRules.applying("以后叫我阿年", ChatSessionOverlay.EMPTY)
        assertEquals("阿年", named.address)
        assertEquals(emptyList<String>(), ChatOverlayRules.memoryRows(named))

        val next = ChatOverlayRules.applying("今天好累", named)
        assertEquals("阿年", next.address)

        val banned = ChatOverlayRules.applying("别叫我宝宝", next)
        assertEquals("宝宝", banned.forbiddenAddress)
        assertEquals("阿年", banned.address)
        assertEquals(emptyList<String>(), ChatOverlayRules.memoryRows(banned))

        val forgotten = ChatOverlayRules.applying("香菜别记", banned)
        assertEquals("香菜", forgotten.doNotRemember)

        val corrected = ChatOverlayRules.applying("你记错了，我不吃香菜", forgotten)
        assertTrue(corrected.correction!!.contains("你记错了"))
        assertEquals(emptyList<String>(), ChatOverlayRules.memoryRows(corrected))
        assertTrue(runCatching { ChatSettlementBan.writeOverlayToMemoryList(corrected) }.isFailure)
    }

    @Test
    fun outboundQueueCapsAtThreeAndNormalizesInterrupted() {
        val base = (1..3).map { queued("q$it", it) }
        assertFalse(ChatOutboundRules.canAcceptSubmission(base))
        assertEquals(3, ChatOutboundRules.queuedUserMessageCount(base))
        assertTrue(ChatOutboundRules.canAcceptSubmission(base.dropLast(1)))

        val interrupted = listOf(sending("s1"), queued("q2", 2))
        assertTrue(ChatOutboundRules.hasInFlight(interrupted))
        val normalized = ChatOutboundRules.normalizeInterruptedOutbound(interrupted)
        assertFalse(ChatOutboundRules.hasInFlight(normalized))
        assertEquals(ChatMessageStatus.QUEUED, normalized[0].status)
        assertEquals(
            UUID.fromString("00000000-0000-4000-8000-000000000001"),
            ChatOutboundRules.nextSendableMessage(normalized)?.clientId,
        )
        assertTrue(runCatching { ChatSettlementBan.inventSpiritReply("本地编的") }.isFailure)
        assertTrue(runCatching { ChatSettlementBan.bumpChatQuotaLocally() }.isFailure)
    }

    @Test
    fun presenceGatesComposer() {
        assertTrue(ChatPresenceRules.allowsNormalChat(SpiritStatus.HOME))
        assertFalse(ChatPresenceRules.allowsNormalChat(SpiritStatus.STUDY))
        assertFalse(ChatPresenceRules.allowsNormalChat(SpiritStatus.AWAY))
        assertFalse(ChatPresenceRules.allowsNormalChat(SpiritStatus.LOST))
        assertEquals("它在学。", ChatPresenceRules.line(SpiritStatus.STUDY))
        assertEquals("它去了朋友家。", ChatPresenceRules.line(SpiritStatus.AWAY))
        assertTrue(ChatPresenceRules.showsPresenceOnlyComposer(SpiritStatus.STUDY))
    }

    @Test
    fun historyMergesByClientIdPreferringSettled() {
        val client = UUID.fromString("20000000-0000-4000-8000-000000000001")
        val local = ChatMessage(
            id = client,
            clientId = client,
            role = ChatRole.USER,
            content = "local",
            source = ChatSource.TEXT,
            status = ChatMessageStatus.QUEUED,
            createdAt = "2026-09-10T08:00:01Z",
        )
        val remote = local.copy(
            id = UUID.fromString("10000000-0000-4000-8000-000000000001"),
            content = "remote",
            status = ChatMessageStatus.ACCEPTED,
        )
        val merged = ChatHistoryRules.merge(listOf(local), listOf(remote))
        assertEquals(1, merged.size)
        assertEquals(ChatMessageStatus.ACCEPTED, merged.single().status)
        assertEquals("remote", merged.single().content)
    }

    private fun queued(
        tag: String,
        index: Int,
    ): ChatMessage {
        val id = UUID.fromString(String.format("00000000-0000-4000-8000-%012d", index))
        return ChatMessage(
            id = id,
            clientId = id,
            role = ChatRole.USER,
            content = tag,
            source = ChatSource.TEXT,
            status = ChatMessageStatus.QUEUED,
            createdAt = "2026-09-10T08:00:0${index}Z",
        )
    }

    private fun sending(tag: String): ChatMessage {
        val id = UUID.fromString("00000000-0000-4000-8000-000000000001")
        return ChatMessage(
            id = id,
            clientId = id,
            role = ChatRole.USER,
            content = tag,
            source = ChatSource.TEXT,
            status = ChatMessageStatus.SENDING,
            createdAt = "2026-09-10T08:00:00Z",
        )
    }
}
