package com.kelin.app.feature.craft

import com.kelin.app.core.error.AppError
import com.kelin.app.domain.model.CraftSkillSummary
import com.kelin.app.domain.model.CraftTreasury
import com.kelin.app.domain.rules.CraftPresentationRules
import com.kelin.app.domain.rules.V3GatedListState

/**
 * Home-list copy and layout flags matching iOS `CraftView` / `CraftMapper`.
 * Points / ranks stay whatever the server last returned.
 */
object CraftHomePresentation {
    const val PAGE_TITLE: String = "传艺"
    const val TREASURY_TITLE: String = "传艺总蕴"
    const val TREASURY_ACTION: String = "积分与兑换"
    const val SKILLS_HEADER: String = "已授本事"
    const val EMPTY_BADGE: String = "未受艺"
    const val LIST_SORT_HINT: String = "按最近传艺从新到旧"
    const val EMPTY_BODY: String = "还没教过它。把你会的一件事写下来。"
    const val FOOTER_HINT: String = "心有所得，皆可交付与它相记。"
    const val TEACH_ACTION: String = "传艺"
    const val RETRY: String = "重试"
    const val SPIRIT_GATE_TITLE: String = "还传不了艺"
    const val POINTS_UNIT: String = "分"

    fun itemsLabel(count: Int): String = "${count}项"

    fun redeemGapLine(gap: Int): String = "距玩偶兑换还差 $gap $POINTS_UNIT"

    fun treasuryProgress(treasury: CraftTreasury): Float {
        val threshold = treasury.redeemThreshold.coerceAtLeast(1)
        return (treasury.points.toFloat() / threshold.toFloat()).coerceIn(0f, 1f)
    }

    fun visibilityLabel(isPublic: Boolean): String = if (isPublic) "已公开" else "未公开"

    fun rankOrFallback(rankName: String?): String = rankName?.takeIf { it.isNotBlank() } ?: "门边学徒"

    fun pointsLine(points: Int): String = "$points $POINTS_UNIT"

    fun lastTaughtLine(updatedAt: String): String =
        "最近传授 ${CraftPresentationRules.lastTaughtLabel(updatedAt)}"

    fun nextRankGapLine(pointsToNext: Int?): String? =
        pointsToNext?.let { "距下一级还差 $it $POINTS_UNIT" }

    fun skillAccessibility(skill: CraftSkillSummary): String {
        val visibility = visibilityLabel(skill.isPublic)
        val rank = rankOrFallback(skill.rankName)
        val next = nextRankGapLine(skill.pointsToNext)?.let { "，$it" }.orEmpty()
        return "${skill.title}，$visibility，$rank，${pointsLine(skill.points)}，${lastTaughtLine(skill.updatedAt)}$next"
    }

    fun treasury(totalPoints: Int): CraftTreasury = CraftPresentationRules.treasury(totalPoints)

    fun showLoadingOverlay(isLoading: Boolean, skillCount: Int): Boolean =
        isLoading && skillCount == 0

    fun showEmptyTeach(listState: V3GatedListState, isLoading: Boolean, loadError: AppError?): Boolean =
        listState == V3GatedListState.EMPTY && !isLoading && loadError == null

    fun showSkillList(listState: V3GatedListState, skillCount: Int): Boolean =
        listState == V3GatedListState.CONTENT && skillCount > 0
}
