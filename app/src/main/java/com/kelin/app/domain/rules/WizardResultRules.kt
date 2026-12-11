package com.kelin.app.domain.rules

import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.model.WizardPhase

data class WizardResultBlock(
    val title: String,
    val text: String,
    val placeholder: Boolean,
)

/**
 * Result-page layout (A5X-T10).
 * Each block shows only its own text. An empty block does not borrow the next one.
 */
object WizardResultRules {
    private val grades: Set<String> = setOf(
        "上上签",
        "上吉签",
        "中吉签",
        "中平签",
        "中下签",
        "下下签",
    )

    fun titles(kind: WizardKind): List<String> = when (kind) {
        WizardKind.PEACH -> listOf("格局", "日主五行纳音", "姻缘", "财运", "事业")
        WizardKind.ZIWEI -> listOf("婚姻", "事业", "财运")
        WizardKind.DIVINATION -> listOf("签语", "解签")
        WizardKind.TAROT -> listOf("过去", "现在", "未来")
    }

    fun blocks(kind: WizardKind, bodies: List<String>): List<WizardResultBlock> {
        return titles(kind).mapIndexed { index, title ->
            val raw = bodies.getOrElse(index) { "" }
            val shown = if (kind == WizardKind.DIVINATION && title == "签语") {
                WizardFormRules.verseDisplay(raw)
            } else {
                WizardFormRules.displaySectionText(raw)
            }
            WizardResultBlock(title, shown.first, shown.second)
        }
    }

    fun gradeLine(raw: String): Pair<String, Boolean> {
        if (raw in grades) return raw to false
        return WizardFormRules.displaySectionText("")
    }

    fun cardLine(positionTitle: String, name: String, reversed: Boolean): Pair<String, Boolean> {
        if (positionTitle !in titles(WizardKind.TAROT) || name.isBlank()) {
            return WizardFormRules.displaySectionText("")
        }
        val orientation = if (reversed) "逆位" else "正位"
        return "$positionTitle  $name · $orientation" to false
    }

    fun orderedCardLines(rows: List<Triple<String, String, Boolean>>): List<Pair<String, Boolean>> {
        val order = titles(WizardKind.TAROT)
        return rows.sortedBy { row ->
            val index = order.indexOf(row.first)
            if (index < 0) order.size else index
        }.map { cardLine(it.first, it.second, it.third) }
    }

    fun phaseWhenOpeningHistory(): WizardPhase = WizardPhase.RESULT

    fun resultActions(): List<String> = emptyList()
}
