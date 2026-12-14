package com.kelin.app.feature.wizard

import com.kelin.app.domain.model.WizardKind

data class WizardEntryCard(
    val kind: WizardKind,
    val title: String,
    val subtitle: String,
    val badge: String = "",
    val tags: List<String> = emptyList(),
    val watermark: String = "",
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
        const val PAGE_TITLE: String = "巫师"
        const val NO_SPIRIT: String = "还没有精灵"
        const val MOTTO_TITLE: String = "卦随心转 · 象自意生"
        const val MOTTO_BADGE: String = "心法要义"
        const val MOTTO_BODY: String = "凡问事者，心诚则灵；数由念起，象随理动。心有所动，方起卦意；一念不妄，万相皆明。"

        val ENTRIES: List<WizardEntryCard> = listOf(
            WizardEntryCard(
                kind = WizardKind.PEACH,
                title = "桃花",
                subtitle = "八字 · 姻缘、财运、事业",
                badge = "四柱推演",
                tags = listOf("八字纳音", "正缘合意", "流年大运"),
                watermark = "桃",
            ),
            WizardEntryCard(
                kind = WizardKind.ZIWEI,
                title = "紫微",
                subtitle = "紫微斗数 · 婚姻、事业、财运",
                badge = "斗数排盘",
                tags = listOf("命盘十二宫", "星曜吉凶", "十年大运"),
                watermark = "星",
            ),
            WizardEntryCard(
                kind = WizardKind.DIVINATION,
                title = "求签",
                subtitle = "两个数字 · 问一件事",
                badge = "周易象数",
                tags = listOf("数字起卦", "六爻灵断", "一事一问"),
                watermark = "卦",
            ),
            WizardEntryCard(
                kind = WizardKind.TAROT,
                title = "塔罗",
                subtitle = "三张牌 · 问一件事",
                badge = "时空三阵",
                tags = listOf("过去·现在·未来", "正逆解义", "牌象启示"),
                watermark = "塔",
            ),
        )
    }
}
