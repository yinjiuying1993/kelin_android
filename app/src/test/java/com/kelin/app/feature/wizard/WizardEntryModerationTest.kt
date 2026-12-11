package com.kelin.app.feature.wizard

import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.dto.WizardTarotCardDto
import com.kelin.app.data.network.dto.WizardTarotDto
import com.kelin.app.data.network.dto.WizardTarotPositionDto
import com.kelin.app.data.wizard.FakeWizardService
import com.kelin.app.data.wizard.WizardPaths
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.model.WizardPhase
import com.kelin.app.domain.rules.WizardSubmitRules
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WizardEntryModerationTest {
    @Test
    fun theSameTarotQuestionKeepsItsClientIdAndANewQuestionStartsAnother() = runTest {
        val service = FakeWizardService()
        service.rejectedQuestions += "问一下"
        service.nextTarot = WizardTarotDto(
            id = "00000000-0000-4000-8000-0000000000d4",
            question = "另一件",
            cards = listOf(
                WizardTarotCardDto(WizardTarotPositionDto.PAST, "甲牌", false),
                WizardTarotCardDto(WizardTarotPositionDto.PRESENT, "乙牌", true),
                WizardTarotCardDto(WizardTarotPositionDto.FUTURE, "丙牌", false),
            ),
            past = "",
            present = "",
            future = "",
        )
        val tarot = WizardTarotForm().apply { question = "  问一下  " }
        val flow = flow(service, WizardKind.TAROT, tarot = tarot)
        assertTrue(flow.open(hasSpirit = true))
        flow.send()
        assertEquals(WizardPhase.FAILED, flow.submit.phase)
        assertEquals(AppError.ModerationRejected, flow.submit.failure)
        assertFalse(flow.submit.showsRetry)
        assertEquals("这句话不能发", WizardSubmitRules.waitingLine(flow.submit.failure))
        assertTrue(flow.history.items.isEmpty())
        assertTrue(service.paths.isEmpty())
        assertTrue(flow.hub.canOpen(hasSpirit = true))
        val kept = flow.submit.clientId
        flow.retry()
        assertEquals(listOf(kept.toString()), service.tarotClientIds)
        flow.send()
        assertEquals(listOf(kept.toString(), kept.toString()), service.tarotClientIds)
        assertEquals(listOf("问一下", "问一下"), service.tarotQuestions)
        assertEquals(WizardPhase.FAILED, flow.submit.phase)
        tarot.question = "另一件"
        flow.send()
        assertEquals(WizardPhase.RESULT, flow.submit.phase)
        assertNull(flow.submit.clientId)
        assertEquals(3, service.tarotClientIds.size)
        assertEquals(kept.toString(), service.tarotClientIds[0])
        assertTrue(service.tarotClientIds[2] != kept.toString())
        assertEquals("另一件", service.tarotQuestions.last())
        assertEquals(listOf(WizardPaths.TAROT), service.paths)
    }

    @Test
    fun theSameDivinationQuestionIsRejectedAgainAndDoesNotRetry() = runTest {
        val service = FakeWizardService()
        service.rejectedQuestions += "问一下"
        val divination = WizardDivinationForm().apply {
            setFirst("8")
            setSecond("16")
            question = "问一下"
        }
        val flow = flow(service, WizardKind.DIVINATION, divination = divination)
        assertTrue(flow.open(hasSpirit = true))
        flow.send()
        flow.retry()
        flow.send()
        val kept = requireNotNull(flow.submit.clientId)
        assertEquals(listOf(kept.toString(), kept.toString()), service.divinationClientIds)
        assertEquals(WizardPhase.FAILED, flow.submit.phase)
        assertFalse(flow.submit.showsRetry)
        assertTrue(service.paths.isEmpty())
        assertTrue(flow.history.items.isEmpty())
        assertTrue(flow.hub.canOpen(hasSpirit = true))
    }

    private fun flow(
        service: FakeWizardService,
        kind: WizardKind,
        divination: WizardDivinationForm = WizardDivinationForm(),
        tarot: WizardTarotForm = WizardTarotForm(),
    ) = WizardEntryFlow(
        service = service,
        hub = WizardHub(),
        birth = WizardBirthForm(),
        divination = divination,
        tarot = tarot,
        kind = kind,
    )
}
