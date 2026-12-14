package com.kelin.app.feature.chat

import com.kelin.app.core.error.AppError
import com.kelin.app.domain.model.ChatMessageStatus
import com.kelin.app.domain.model.ChatMutationError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RoomChatPresentationTest {

    @Test
    fun screenTitleMatchesIosParity() {
        assertEquals("历史消息", RoomChatPresentationRules.screenTitle(historyOnly = true, spiritName = "雾生"))
        assertEquals("雾生", RoomChatPresentationRules.screenTitle(historyOnly = false, spiritName = "雾生"))
        assertEquals("和它说话", RoomChatPresentationRules.screenTitle(historyOnly = false, spiritName = null))
        assertEquals("和它说话", RoomChatPresentationRules.screenTitle(historyOnly = false, spiritName = "   "))
    }

    @Test
    fun statusLabelsMatchIosCopy() {
        assertEquals("待发送", RoomChatPresentationRules.statusLabel(ChatMessageStatus.QUEUED))
        assertEquals("发送中…", RoomChatPresentationRules.statusLabel(ChatMessageStatus.SENDING))
        assertEquals("发送失败，轻触重试", RoomChatPresentationRules.statusLabel(ChatMessageStatus.FAILED))
        assertNull(RoomChatPresentationRules.statusLabel(ChatMessageStatus.ACCEPTED))
    }

    @Test
    fun errorCopyMatchesIosOfflineAndQueueCopy() {
        assertEquals("连不上，消息会先留在本地", RoomChatPresentationRules.errorCopy(ChatMutationError.OfflineBlocked))
        assertEquals("连不上，消息会先留在本地", RoomChatPresentationRules.errorCopy(ChatMutationError.NetworkUnavailable))
        assertEquals("排队已满，请稍候", RoomChatPresentationRules.errorCopy(ChatMutationError.QueueFull))
        assertEquals("房间已更新，请同步后再试。", RoomChatPresentationRules.errorCopy(ChatMutationError.Conflict))
        val serviceMessage = RoomChatPresentationRules.errorCopy(ChatMutationError.Service(AppError.RateLimited))
        assert(serviceMessage.isNotBlank())
    }
}
