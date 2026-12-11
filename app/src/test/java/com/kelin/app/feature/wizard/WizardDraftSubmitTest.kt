package com.kelin.app.feature.wizard

import com.kelin.app.core.error.AppError
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.model.WizardPhase
import com.kelin.app.domain.model.WizardRequestException
import com.kelin.app.domain.model.WizardSubmitter
import com.kelin.app.domain.rules.WizardCalendar
import com.kelin.app.domain.rules.WizardFormRules
import com.kelin.app.domain.rules.WizardGender
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class WizardDraftSubmitTest {
    @Test
    fun anUnreadyDraftDoesNotSubmit() = runTest {
        val calls = mutableListOf<UUID>()
        val model = WizardSubmitModel(WizardKind.DIVINATION, recording(calls))
        assertNull(WizardFormRules.divinationDraftKey("8", "16", "问".repeat(201)))
        assertNull(WizardFormRules.divinationDraftKey("8", "0", "问一下"))
        assertNull(WizardFormRules.tarotDraftKey("   "))
        assertNull(
            WizardFormRules.birthDraftKey(
                WizardCalendar.SOLAR, 1998, 2, 30, 12, false, WizardGender.FEMALE,
            ),
        )
        model.submitDraft(null)
        assertTrue(calls.isEmpty())
        assertEquals(WizardPhase.FORM, model.phase)
        assertNull(model.clientId)
    }

    @Test
    fun moderationKeepsTheClientIdUntilTheQuestionOrNumberChanges() = runTest {
        val calls = mutableListOf<UUID>()
        val model = WizardSubmitModel(WizardKind.DIVINATION, recording(calls) { _, _ ->
            throw WizardRequestException(AppError.ModerationRejected)
        })
        val firstKey = requireNotNull(WizardFormRules.divinationDraftKey("8", "16", "  问一下  "))
        model.submitDraft(firstKey)
        val firstId = model.clientId
        assertEquals(WizardPhase.FAILED, model.phase)
        assertEquals(false, model.showsRetry)
        model.submitDraft(WizardFormRules.divinationDraftKey("8", "16", "问一下"))
        assertEquals(firstId, model.clientId)
        assertEquals(listOf(firstId, firstId), calls)

        model.submitDraft(WizardFormRules.divinationDraftKey("8", "16", "换一个问题"))
        assertNotEquals(firstId, model.clientId)
        val afterQuestion = model.clientId

        model.submitDraft(WizardFormRules.divinationDraftKey("8", "17", "换一个问题"))
        assertNotEquals(afterQuestion, model.clientId)
        assertEquals(8 to 17, WizardFormRules.parsedNumbers("8", "17"))
    }

    @Test
    fun tarotKeepsTheClientIdUntilTheQuestionChanges() = runTest {
        val calls = mutableListOf<UUID>()
        val model = WizardSubmitModel(WizardKind.TAROT, recording(calls) { _, _ ->
            throw WizardRequestException(AppError.ModerationRejected)
        })
        val key = requireNotNull(WizardFormRules.tarotDraftKey("问一下"))
        model.submitDraft(key)
        val firstId = model.clientId
        model.submitDraft(key)
        assertEquals(firstId, model.clientId)
        model.submitDraft(WizardFormRules.tarotDraftKey("另一句"))
        assertNotEquals(firstId, model.clientId)
        assertEquals(3, calls.size)
    }

    private fun recording(
        calls: MutableList<UUID>,
        body: suspend (com.kelin.app.domain.model.WizardKind, UUID) -> UUID = { _, _ ->
            UUID.randomUUID()
        },
    ): WizardSubmitter = WizardSubmitter { kind, clientId ->
        calls += clientId
        body(kind, clientId)
    }
}
