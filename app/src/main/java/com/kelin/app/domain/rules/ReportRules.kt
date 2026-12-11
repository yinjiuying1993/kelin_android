package com.kelin.app.domain.rules

import com.kelin.app.domain.model.ReportCard
import com.kelin.app.domain.model.ReportEligibility
import com.kelin.app.domain.model.ReportMemory
import com.kelin.app.domain.model.ReportSnapshot
import com.kelin.app.domain.model.ReportStatus

/**
 * A8-T03. Eligibility and the frozen card come from the server.
 * The client does not count days, rounds, or Top memories itself.
 */
object ReportRules {
    const val UNAVAILABLE_MEMORY: String = "这条记忆不在了。"

    fun showsCard(snapshot: ReportSnapshot): Boolean =
        snapshot.eligibility.isEligible &&
            snapshot.status != ReportStatus.LOCKED &&
            snapshot.card != null

    fun canRequestLine(snapshot: ReportSnapshot): Boolean {
        val card = snapshot.card ?: return false
        return snapshot.eligibility.isEligible &&
            snapshot.status == ReportStatus.PARTIAL &&
            card.line == null
    }

    fun emptyCopy(snapshot: ReportSnapshot): String? {
        if (!showsCard(snapshot)) {
            if (!snapshot.eligibility.isEligible || snapshot.status == ReportStatus.LOCKED) {
                return waitingCopy(snapshot.eligibility)
            }
            if (snapshot.status == ReportStatus.GENERATING) return "正在写这张鉴定。"
            if (snapshot.status == ReportStatus.FAILED) return "这张鉴定没写成。"
        }
        return null
    }

    fun memoryLine(memory: ReportMemory): String {
        if (memory.unavailable) {
            require(memory.summary == null && memory.type == null) {
                "unavailable report memory must not echo a snapshot body"
            }
            return UNAVAILABLE_MEMORY
        }
        return memory.summary.orEmpty()
    }

    fun sameFrozenFace(
        before: ReportCard,
        after: ReportCard,
    ): Boolean =
        before.title == after.title &&
            before.topTraits == after.topTraits &&
            before.topMemories == after.topMemories &&
            before.marks == after.marks &&
            before.spirit == after.spirit &&
            before.weather == after.weather

    private fun waitingCopy(eligibility: ReportEligibility): String {
        val days = eligibility.daysRemaining
        val rounds = eligibility.dialogueRoundsRemaining
        return when {
            days > 0 && rounds > 0 -> "还要等 $days 天，再聊 $rounds 轮。"
            days > 0 -> "还要等 $days 天。"
            rounds > 0 -> "还要再聊 $rounds 轮。"
            else -> "还没到鉴定的时候。"
        }
    }
}

object ReportSettlementBan {
    fun computeEligibilityLocally(): Nothing =
        error("client must not decide report eligibility from hatch time or rounds")

    fun recomputeTopMemories(): Nothing =
        error("client must not rebuild report Top memories from the current memory list")

    fun rewriteTraits(): Nothing =
        error("client must not rewrite report traits or stage")
}
