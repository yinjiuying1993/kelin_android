package com.kelin.app.domain.rules

import com.kelin.app.domain.model.SpiritStatus

/**
 * A3-T03: lost is display + recall entry only.
 * No local 72h timer, death countdown, punishment, or paid revive copy.
 */
object LostPresentationRules {
    const val guideTitle: String = "叫它回来"
    const val guideMessage: String = "可以叫它回来。"
    const val foodButton: String = "叫它回来"

    /** Phrases that must never appear in lost UI copy. */
    val forbiddenCopyFragments: Set<String> = setOf(
        "死亡",
        "死了",
        "倒计时",
        "血条",
        "付费",
        "复活",
        "惩罚",
        "记忆就没了",
        "再不回来",
    )

    fun isLost(status: SpiritStatus): Boolean = status == SpiritStatus.LOST

    fun opensRecallGuide(status: SpiritStatus): Boolean = status == SpiritStatus.LOST

    fun allowsNormalChatComposer(status: SpiritStatus): Boolean =
        ChatPresenceRules.allowsNormalChat(status)

    fun allowsKnowledgeOrEmotionFeed(status: SpiritStatus): Boolean =
        status == SpiritStatus.HOME

    fun allowsPromiseCreate(status: SpiritStatus): Boolean =
        status == SpiritStatus.HOME

    fun allowsFoodRecallEntry(status: SpiritStatus): Boolean =
        status == SpiritStatus.LOST

    /** Server letter keys that mark lost for recall UI (wire status may still be home|away). */
    val lostLetterKeys: Set<String> = setOf(
        "lost_recall",
        "room.letter.lost",
        "lost",
    )

    fun isLostLetter(letterKey: String?): Boolean =
        letterKey != null && letterKey in lostLetterKeys

    /**
     * Display lost when rules status is LOST, or when room letter marks lost.
     * Does not invent lost from elapsed time.
     */
    fun displayStatus(
        presence: SpiritStatus?,
        letterKey: String?,
    ): SpiritStatus? {
        if (isLostLetter(letterKey)) return SpiritStatus.LOST
        return presence
    }

    fun guideCopyContainsForbidden(text: String): Boolean {
        return forbiddenCopyFragments.any { fragment -> text.contains(fragment) }
    }

    fun assertGuideCopySafe() {
        listOf(guideTitle, guideMessage, foodButton).forEach { line ->
            require(!guideCopyContainsForbidden(line)) {
                "lost guide copy must not include punishment/death language: $line"
            }
        }
    }
}
