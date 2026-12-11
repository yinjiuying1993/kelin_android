package com.kelin.app.domain.rules

import com.kelin.app.domain.model.VisitCardBox
import com.kelin.app.domain.model.VisitCardReplyStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VisitCardRulesTest {
    @Test
    fun replyEntryIsInboxAndOpenOnly() {
        assertTrue(VisitCardRules.allowsReply(VisitCardBox.INBOX, null))
        assertTrue(VisitCardRules.allowsReply(VisitCardBox.INBOX, VisitCardReplyStatus.OPEN))
        assertFalse(VisitCardRules.allowsReply(VisitCardBox.INBOX, VisitCardReplyStatus.RETURNED))
        assertFalse(VisitCardRules.allowsReply(VisitCardBox.OUTBOX, VisitCardReplyStatus.OPEN))
        val draft = VisitCardRules.validateReply("  灯给你留着。 ", null)
        assertEquals("灯给你留着。", draft.body)
        assertTrue(runCatching { VisitCardRules.validateReply("  ", null) }.isFailure)
        assertTrue(runCatching { VisitCardRules.validateReply("字".repeat(201), null) }.isFailure)
        assertTrue(runCatching { VisitCardSettlementBan.editSealedBody() }.isFailure)
        assertTrue(runCatching { VisitCardSettlementBan.writeLetterIntoMemory() }.isFailure)
        assertTrue(runCatching { VisitCardSettlementBan.inventReplyLocally() }.isFailure)
    }
}
