package com.kelin.app.domain.rules

import com.kelin.app.domain.model.PresenceStatus
import com.kelin.app.domain.model.PublicSpiritProfile
import com.kelin.app.domain.model.SpiritStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class FriendRulesTest {
    @Test
    fun inviteCodeDropsSpacesAndRejectsSelf() {
        assertEquals("ABCD2345", FriendRules.normalizeInviteCode(" ab cd2345 "))
        assertEquals("WXYZ6789", FriendRules.validateInviteCode("wxyz6789", "ABCD2345"))
        assertTrue(FriendRules.isSelfCode("abcd2345", "ABCD2345"))
        assertTrue(runCatching { FriendRules.validateInviteCode("ABCD2345", "ABCD2345") }.isFailure)
        assertTrue(runCatching { FriendRules.validateInviteCode("ABCD234O", "WXYZ6789") }.isFailure)
        assertTrue(runCatching { FriendRules.validateInviteCode("SHORT", "WXYZ6789") }.isFailure)
        assertTrue(runCatching { FriendSettlementBan.addSelf() }.isFailure)
    }

    @Test
    fun detailIsPublicFaceOnly() {
        val profile = PublicSpiritProfile(
            id = UUID.fromString("30000000-0000-4000-8000-000000000010"),
            title = "阿年",
            stage = SpiritStage.FORMED,
            publicMarks = listOf("quiet"),
            status = PresenceStatus.HOME,
        )
        assertEquals("成形 · 在家", FriendRules.profileLine(profile))
        assertTrue(FriendRules.detailShowsOnlyPublicFace(profile))
        assertFalse(profile.publicMarks.any { it in FriendRules.forbiddenDetailFields })
        assertEquals("它仍会遇到雾里的那只。", FriendRules.NO_FRIENDS_COPY)
        assertTrue(runCatching { FriendSettlementBan.pullPrivateMemories() }.isFailure)
        assertTrue(runCatching { FriendSettlementBan.showPreciseLocation() }.isFailure)
    }
}
