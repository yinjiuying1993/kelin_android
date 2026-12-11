package com.kelin.app.feature.craft

import com.kelin.app.core.error.AppError
import com.kelin.app.domain.model.CraftSkillSummary
import com.kelin.app.domain.model.CraftTreasury
import com.kelin.app.domain.rules.V3GatedListState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class CraftHomePresentationTest {
    @Test
    fun treasuryProgressClampsAndUsesServerTotal() {
        assertEquals(0f, CraftHomePresentation.treasuryProgress(CraftTreasury(0, 1000, 1000)))
        assertEquals(0.5f, CraftHomePresentation.treasuryProgress(CraftTreasury(500, 1000, 500)), 0.0001f)
        assertEquals(1f, CraftHomePresentation.treasuryProgress(CraftTreasury(1000, 1000, 0)))
        assertEquals(1f, CraftHomePresentation.treasuryProgress(CraftTreasury(1500, 1000, 0)))
    }

    @Test
    fun emptyAndListFlagsMatchHostRules() {
        assertTrue(
            CraftHomePresentation.showEmptyTeach(V3GatedListState.EMPTY, isLoading = false, loadError = null),
        )
        assertFalse(
            CraftHomePresentation.showEmptyTeach(V3GatedListState.EMPTY, isLoading = true, loadError = null),
        )
        assertFalse(
            CraftHomePresentation.showEmptyTeach(
                V3GatedListState.EMPTY,
                isLoading = false,
                loadError = AppError.NetworkUnavailable,
            ),
        )
        assertTrue(CraftHomePresentation.showSkillList(V3GatedListState.CONTENT, skillCount = 2))
        assertFalse(CraftHomePresentation.showSkillList(V3GatedListState.CONTENT, skillCount = 0))
        assertTrue(CraftHomePresentation.showLoadingOverlay(isLoading = true, skillCount = 0))
        assertFalse(CraftHomePresentation.showLoadingOverlay(isLoading = true, skillCount = 1))
    }

    @Test
    fun skillCopyKeepsServerFieldsAndDoesNotInventNextGap() {
        val skill = CraftSkillSummary(
            id = UUID(0, 1),
            title = "泡茶",
            isPublic = false,
            points = 100,
            rankName = "门边学徒",
            pointsToNext = 50,
            atMaxRank = false,
            updatedAt = "昨天",
        )
        assertEquals("未公开", CraftHomePresentation.visibilityLabel(false))
        assertEquals("已公开", CraftHomePresentation.visibilityLabel(true))
        assertEquals("距下一级还差 50 分", CraftHomePresentation.nextRankGapLine(50))
        assertNull(CraftHomePresentation.nextRankGapLine(null))
        assertTrue(CraftHomePresentation.skillAccessibility(skill).contains("泡茶"))
        assertTrue(CraftHomePresentation.skillAccessibility(skill).contains("门边学徒"))
        assertEquals(220, CraftHomePresentation.treasury(780).redeemGap)
    }
}
