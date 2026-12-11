package com.kelin.app.feature.wizard

import com.kelin.app.domain.model.WizardDivinationReading
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.model.WizardPeachReading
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
    )

    internal fun ziwei(reading: WizardZiweiReading): WizardPresentedResult = sections(
        WizardKind.ZIWEI,
        listOf(reading.marriage, reading.career, reading.wealth),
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
        )
    }

    internal fun tarot(reading: WizardTarotReading): WizardPresentedResult {
        val lines = WizardResultRules.orderedCardLines(
            reading.cards.map { Triple(it.positionTitle, it.name, it.reversed) },
        )
        return sections(
            WizardKind.TAROT,
            listOf(reading.past, reading.present, reading.future),
        ).copy(cardLines = lines.map { it.first })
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
)
