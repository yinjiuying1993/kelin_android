package com.kelin.app.feature.social

import com.kelin.app.domain.model.FriendMutationError
import com.kelin.app.domain.model.VisitCardBox
import com.kelin.app.domain.model.VisitCardError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class FootprintsPresentationTest {

    @Test
    fun copyConstantsMatchIosFootprintsParity() {
        assertEquals("足迹", FootprintsPresentationRules.TITLE)
        assertEquals("来访的留言", FootprintsPresentationRules.TAB_INBOX)
        assertEquals("它访问过的", FootprintsPresentationRules.TAB_OUTBOX)
        assertEquals("待出门的留言卡", FootprintsPresentationRules.OUTGOING_TITLE)
        assertEquals("门口还没有新的足迹", FootprintsPresentationRules.EMPTY_TITLE)
        assertEquals("每次串门都是一次独立的遇见 · 静候回音", FootprintsPresentationRules.FOOTER_COPY)
        assertEquals("它仍会遇到雾里的那只。", FootprintsPresentationRules.NO_FRIENDS_COPY)
        assertEquals("邀请码不对，或不能填自己的", FootprintsPresentationRules.INVALID_INVITE_COPY)
    }

    @Test
    fun errorCopyMapsVisitCardAndFriendErrors() {
        assertEquals("还没带上，再试一次", FootprintsPresentationRules.visitCardErrorCopy(VisitCardError.OfflineBlocked))
        assertEquals(
            "官方来访不能回，已经回家的行程也不要改。",
            FootprintsPresentationRules.visitCardErrorCopy(VisitCardError.NotAllowed),
        )
        assertEquals(
            "邀请码不对，或不能填自己的",
            FootprintsPresentationRules.friendErrorCopy(FriendMutationError.SelfNotAllowed),
        )
        assertEquals(
            "连不上，房间还在",
            FootprintsPresentationRules.friendErrorCopy(FriendMutationError.OfflineBlocked),
        )
    }

    @Test
    fun defaultUiStateStartsOnInboxWithNoUnread() {
        val state = FootprintsUiState()
        assertEquals(VisitCardBox.INBOX, state.selectedBox)
        assertFalse(state.hasUnreadInbox)
        assertEquals(0, state.visibleCards.size)
    }
}
