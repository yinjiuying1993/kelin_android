package com.kelin.app.feature.wizard

import com.kelin.app.domain.model.WizardBirthColumns
import com.kelin.app.domain.model.WizardDivinationReading
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.model.WizardPeachReading
import com.kelin.app.domain.model.WizardTarotCardReading
import com.kelin.app.domain.model.WizardTarotReading
import com.kelin.app.domain.model.WizardZiweiReading
import com.kelin.app.domain.rules.WizardFormRules
import com.kelin.app.domain.rules.WizardResultBlock
import com.kelin.app.domain.rules.WizardResultRules

/**
 * Result page for an opened reading (A5X-T22).
 * Section text comes from that reading. An empty section does not borrow the next one.
 */
object WizardResultPresenter {
    fun present(detail: WizardDetailModel): WizardPresentedResult {
        if (detail.loadError != null) return EMPTY
        return when (detail.kind) {
            WizardKind.PEACH -> detail.peach?.let(::peach) ?: EMPTY
            WizardKind.ZIWEI -> detail.ziwei?.let(::ziwei) ?: EMPTY
            WizardKind.DIVINATION -> detail.divination?.let(::divination) ?: EMPTY
            WizardKind.TAROT -> detail.tarot?.let(::tarot) ?: EMPTY
            null -> EMPTY
        }
    }

    internal fun peach(reading: WizardPeachReading): WizardPresentedResult = sections(
        WizardKind.PEACH,
        listOf(reading.pattern, reading.dayMaster, reading.marriage, reading.wealth, reading.career),
    ).copy(
        pillars = reading.columns,
        calendarGenderLine = WizardFormRules.calendarGenderLine(
            calendar = reading.calendar,
            leapMonth = reading.leapMonth,
            gender = reading.gender,
        ),
    )

    internal fun ziwei(reading: WizardZiweiReading): WizardPresentedResult = sections(
        WizardKind.ZIWEI,
        listOf(reading.marriage, reading.career, reading.wealth),
    ).copy(
        pillars = reading.columns,
        calendarGenderLine = WizardFormRules.calendarGenderLine(
            calendar = reading.calendar,
            leapMonth = reading.leapMonth,
            gender = reading.gender,
        ),
    )

    internal fun divination(reading: WizardDivinationReading): WizardPresentedResult {
        val grade = WizardResultRules.gradeLine(reading.grade)
        val primary = WizardFormRules.displaySectionText(reading.primaryName)
        val changed = WizardFormRules.displaySectionText(reading.changedName)
        return sections(
            WizardKind.DIVINATION,
            listOf(reading.verse, reading.answer),
        ).copy(
            gradeLine = grade.first,
            gradePlaceholder = grade.second,
            movingLineTitle = WizardFormRules.movingLineTitle(reading.movingLine),
            primaryName = primary.first,
            primaryPlaceholder = primary.second,
            changedName = changed.first,
            changedPlaceholder = changed.second,
            question = reading.question,
            upper = reading.upper,
            lower = reading.lower,
            movingLine = reading.movingLine,
        )
    }

    internal fun tarot(reading: WizardTarotReading): WizardPresentedResult {
        val order = WizardResultRules.titles(WizardKind.TAROT)
        val orderedCards = reading.cards.sortedBy { card ->
            val index = order.indexOf(card.positionTitle)
            if (index < 0) order.size else index
        }
        val lines = WizardResultRules.orderedCardLines(
            reading.cards.map { Triple(it.positionTitle, it.name, it.reversed) },
        )
        return sections(
            WizardKind.TAROT,
            listOf(reading.past, reading.present, reading.future),
        ).copy(
            cardLines = lines.map { it.first },
            question = reading.question,
            tarotCards = orderedCards,
        )
    }

    private fun sections(kind: WizardKind, bodies: List<String>): WizardPresentedResult =
        WizardPresentedResult(blocks = WizardResultRules.blocks(kind, bodies))

    private val EMPTY: WizardPresentedResult = WizardPresentedResult(emptyList())
}

data class WizardPresentedResult(
    val blocks: List<WizardResultBlock>,
    val gradeLine: String? = null,
    val gradePlaceholder: Boolean = false,
    val movingLineTitle: String? = null,
    val primaryName: String? = null,
    val primaryPlaceholder: Boolean = false,
    val changedName: String? = null,
    val changedPlaceholder: Boolean = false,
    val cardLines: List<String> = emptyList(),
    val pillars: WizardBirthColumns? = null,
    val calendarGenderLine: String? = null,
    val question: String? = null,
    val upper: Int? = null,
    val lower: Int? = null,
    val movingLine: Int? = null,
    val tarotCards: List<WizardTarotCardReading> = emptyList(),
)

data class WizardYaoLine(
    val isYang: Boolean,
    val isMoving: Boolean,
)

/**
 * Pure visual projection of server-returned trigram indices (upper, lower, movingLine)
 * into top-to-bottom 6-line hexagrams, matching iOS WizardDivinationResultView.
 */
object WizardDivinationHexagram {
    fun lines(
        upper: Int,
        lower: Int,
        movingLine: Int,
    ): Pair<List<WizardYaoLine>, List<WizardYaoLine>> {
        val bits = (trigramBits(lower) + trigramBits(upper)).let {
            if (it.size < 6) List(6) { false } else it
        }
        val movingIndex = if (movingLine in 1..6) movingLine - 1 else null
        val changedBits = bits.toMutableList()
        if (movingIndex != null) {
            changedBits[movingIndex] = !changedBits[movingIndex]
        }
        return displayLines(bits, movingIndex) to displayLines(changedBits, movingIndex)
    }

    private fun displayLines(bottomToTop: List<Boolean>, movingIndex: Int?): List<WizardYaoLine> =
        bottomToTop.reversed().mapIndexed { offset, yang ->
            val sourceIndex = bottomToTop.size - 1 - offset
            WizardYaoLine(isYang = yang, isMoving = sourceIndex == movingIndex)
        }

    private fun trigramBits(value: Int): List<Boolean> = when (value) {
        1 -> listOf(true, true, true)
        2 -> listOf(true, true, false)
        3 -> listOf(true, false, true)
        4 -> listOf(false, false, true)
        5 -> listOf(true, false, false)
        6 -> listOf(false, true, false)
        7 -> listOf(false, true, true)
        else -> listOf(false, false, false)
    }
}
