package com.kelin.app.feature.wizard

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.rules.WizardCalendar
import com.kelin.app.domain.rules.WizardFormRules
import com.kelin.app.domain.rules.WizardGender

/**
 * Local start gates (A5X-T13).
 * Calendar, gender, and hour begin unset. An in-flight reading keeps the button closed.
 */
class WizardBirthForm {
    var calendar by mutableStateOf<WizardCalendar?>(null)
    var gender by mutableStateOf<WizardGender?>(null)
    var hour by mutableStateOf<Int?>(null)
    var yearText by mutableStateOf("")
    var monthText by mutableStateOf("")
    var dayText by mutableStateOf("")
    var leapRequested by mutableStateOf(false)

    fun draftKey(): String? {
        val calendar = calendar ?: return null
        val year = WizardFormRules.parsedYear(yearText) ?: return null
        val month = WizardFormRules.parsedMonth(monthText) ?: return null
        val day = WizardFormRules.parsedDay(dayText) ?: return null
        val hour = hour ?: return null
        val leap = WizardFormRules.settledLeapMonth(calendar, year, month, leapRequested)
        return WizardFormRules.birthDraftKey(calendar, year, month, day, hour, leap, gender)
    }

    fun canStart(inFlight: Boolean): Boolean = draftKey() != null && !inFlight
}

class WizardDivinationForm {
    var firstText by mutableStateOf("")
        private set
    var secondText by mutableStateOf("")
        private set
    var question by mutableStateOf("")

    fun setFirst(raw: String) {
        firstText = clampNumber(raw)
    }

    fun setSecond(raw: String) {
        secondText = clampNumber(raw)
    }

    fun draftKey(): String? = WizardFormRules.divinationDraftKey(firstText, secondText, question)

    fun canStart(inFlight: Boolean): Boolean = draftKey() != null && !inFlight
}

class WizardTarotForm {
    var question by mutableStateOf("")

    fun draftKey(): String? = WizardFormRules.tarotDraftKey(question)

    fun canStart(inFlight: Boolean): Boolean = draftKey() != null && !inFlight
}

internal class WizardDrafts {
    private val births = WizardKind.entries.associateWith { WizardBirthForm() }
    val divination = WizardDivinationForm()
    val tarot = WizardTarotForm()

    fun birth(kind: WizardKind): WizardBirthForm = births.getValue(kind)
}

private fun clampNumber(raw: String): String {
    val digits = raw.filter { it.isDigit() }
    if (digits.isEmpty()) return ""
    val value = digits.toLongOrNull() ?: return ""
    if (value > 999) return "999"
    return value.toString()
}
