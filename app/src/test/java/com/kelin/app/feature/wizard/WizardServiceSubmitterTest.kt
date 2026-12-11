package com.kelin.app.feature.wizard

import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.dto.WizardCalendarDto
import com.kelin.app.data.network.dto.WizardGenderDto
import com.kelin.app.data.network.dto.WizardPeachDto
import com.kelin.app.data.network.dto.WizardPillarsDto
import com.kelin.app.data.network.dto.WizardTarotCardDto
import com.kelin.app.data.network.dto.WizardTarotDto
import com.kelin.app.data.network.dto.WizardTarotPositionDto
import com.kelin.app.data.wizard.FakeWizardService
import com.kelin.app.data.wizard.WizardPaths
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.model.WizardPhase
import com.kelin.app.domain.rules.WizardCalendar
import com.kelin.app.domain.rules.WizardGender
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class WizardServiceSubmitterTest {
    @Test
    fun anUnreadyFormDoesNotCallTheService() = runTest {
        val service = FakeWizardService()
        val form = WizardBirthForm()
        val model = model(service, form)
        model.submitDraft(form.draftKey())
        assertEquals(WizardPhase.FORM, model.phase)
        assertTrue(service.paths.isEmpty())
    }

    @Test
    fun aCastFailureRetriesTheSameBirthRequest() = runTest {
        val service = FakeWizardService()
        service.failNext = AppError.CastFailed
        service.nextPeach = peachDto()
        val form = readyBirth()
        val model = model(service, form)
        model.submitDraft(form.draftKey())
        assertEquals(WizardPhase.FAILED, model.phase)
        assertTrue(model.showsRetry)
        val kept = model.clientId
        model.retry()
        assertEquals(WizardPhase.RESULT, model.phase)
        assertEquals(UUID.fromString("00000000-0000-4000-8000-0000000000d1"), model.readingId)
        assertNull(model.clientId)
        assertEquals(listOf(WizardPaths.PEACH), service.paths)
        assertEquals(listOf(kept.toString(), kept.toString()), service.birthClientIds)
        assertEquals(listOf(false, false), service.birthLeapMonths)
    }

    @Test
    fun tarotSendsTheTrimmedQuestionAndNoCards() = runTest {
        val service = FakeWizardService()
        service.nextTarot = WizardTarotDto(
            id = "00000000-0000-4000-8000-0000000000d4",
            question = "问一下",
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
        val model = WizardSubmitModel(
            WizardKind.TAROT,
            WizardServiceSubmitter(service, { WizardBirthForm() }, { WizardDivinationForm() }, { tarot }),
        )
        model.submitDraft(tarot.draftKey())
        assertEquals(WizardPhase.RESULT, model.phase)
        assertEquals(listOf(WizardPaths.TAROT), service.paths)
        assertEquals(listOf("问一下"), service.tarotQuestions)
    }

    private fun model(service: FakeWizardService, form: WizardBirthForm) = WizardSubmitModel(
        WizardKind.PEACH,
        WizardServiceSubmitter(service, { form }, { WizardDivinationForm() }, { WizardTarotForm() }),
    )

    private fun readyBirth() = WizardBirthForm().apply {
        calendar = WizardCalendar.SOLAR
        gender = WizardGender.FEMALE
        hour = 12
        yearText = "1998"
        monthText = "3"
        dayText = "21"
        leapRequested = true
    }

    private fun peachDto() = WizardPeachDto(
        id = "00000000-0000-4000-8000-0000000000d1",
        pillars = WizardPillarsDto("甲子", "乙丑", "丙寅", "丁卯"),
        gender = WizardGenderDto.FEMALE,
        calendar = WizardCalendarDto.SOLAR,
        leapMonth = false,
        pattern = "",
        dayMaster = "",
        marriage = "",
        wealth = "",
        career = "",
    )
}
