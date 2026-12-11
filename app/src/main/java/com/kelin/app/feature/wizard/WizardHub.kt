package com.kelin.app.feature.wizard

import com.kelin.app.domain.model.WizardKind

data class WizardEntryCard(
    val kind: WizardKind,
    val title: String,
    val subtitle: String,
)

/**
 * Wizard tab (A5X-T09). Four entries, and no form until a spirit is present.
 * A write that comes back missing closes the form until the spirit is seen again.
 */
class WizardHub {
    var route: WizardKind? = null
        private set

    var writeBlocked: Boolean = false
        private set

    private var sawSpiritAbsent: Boolean = false

    fun statusLine(hasSpirit: Boolean): String? = if (canOpen(hasSpirit)) null else NO_SPIRIT

    fun canOpen(hasSpirit: Boolean): Boolean = hasSpirit && !writeBlocked

    fun open(kind: WizardKind, hasSpirit: Boolean): Boolean {
        if (!canOpen(hasSpirit) || ENTRIES.none { it.kind == kind }) return false
        route = kind
        return true
    }

    fun close() {
        route = null
    }

    fun noteWriteNotFound() {
        writeBlocked = true
        route = null
    }

    fun onSpiritChanged(hasSpirit: Boolean) {
        if (!hasSpirit) {
            sawSpiritAbsent = true
            route = null
            return
        }
        if (writeBlocked && sawSpiritAbsent) {
            writeBlocked = false
            sawSpiritAbsent = false
        }
    }

    companion object {
        const val PAGE_TITLE: String = "巫师页"
        const val NO_SPIRIT: String = "还没有精灵"

        val ENTRIES: List<WizardEntryCard> = listOf(
            WizardEntryCard(WizardKind.PEACH, "桃花", "八字 · 格局、姻缘、财运、事业"),
            WizardEntryCard(WizardKind.ZIWEI, "紫微", "紫微斗数 · 婚姻、事业、财运"),
            WizardEntryCard(WizardKind.DIVINATION, "求签", "两个数字 · 签级、签语、解签"),
            WizardEntryCard(WizardKind.TAROT, "塔罗", "三张牌 · 问一件事"),
        )
    }
}
