package com.kelin.app.feature.growth

import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asReader
import com.kelin.app.domain.model.CognitionTier
import com.kelin.app.domain.model.GrowthTraitsFacts
import com.kelin.app.domain.model.TraitBand
import com.kelin.app.domain.model.TraitDimension
import com.kelin.app.domain.rules.GrowthTraitsPresentationRules
import com.kelin.app.domain.rules.GrowthTraitsSettlementBan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GrowthTraitsDisplayTest {
    @Test
    fun bandThresholdsMatchGrowthRules() {
        assertEquals(TraitBand.LOW, GrowthTraitsPresentationRules.bandFor(0))
        assertEquals(TraitBand.LOW, GrowthTraitsPresentationRules.bandFor(39))
        assertEquals(TraitBand.MID, GrowthTraitsPresentationRules.bandFor(40))
        assertEquals(TraitBand.MID, GrowthTraitsPresentationRules.bandFor(69))
        assertEquals(TraitBand.HIGH, GrowthTraitsPresentationRules.bandFor(70))
        assertEquals(TraitBand.HIGH, GrowthTraitsPresentationRules.bandFor(100))
        assertTrue(runCatching { GrowthTraitsPresentationRules.bandFor(-1) }.isFailure)
        assertTrue(runCatching { GrowthTraitsPresentationRules.bandFor(101) }.isFailure)
    }

    @Test
    fun dimensionAndCognitionTitlesAreLocked() {
        assertEquals("亲近", GrowthTraitsPresentationRules.dimensionTitle(TraitDimension.CLOSENESS))
        assertEquals("好奇", GrowthTraitsPresentationRules.dimensionTitle(TraitDimension.CURIOSITY))
        assertEquals("锋利", GrowthTraitsPresentationRules.dimensionTitle(TraitDimension.SHARPNESS))
        assertEquals("夜行", GrowthTraitsPresentationRules.dimensionTitle(TraitDimension.NOCTURNAL))
        assertEquals("固执", GrowthTraitsPresentationRules.dimensionTitle(TraitDimension.STUBBORN))
        assertEquals(
            listOf("closeness", "curiosity", "sharpness", "nocturnal", "stubborn"),
            GrowthTraitsPresentationRules.displayOrder.map(GrowthTraitsPresentationRules::wireKey),
        )
        assertEquals("刚接触", GrowthTraitsPresentationRules.cognitionTitle(CognitionTier.INTRO))
        assertEquals("熟悉", GrowthTraitsPresentationRules.cognitionTitle(CognitionTier.FAMILIAR))
        assertEquals("掌握", GrowthTraitsPresentationRules.cognitionTitle(CognitionTier.MASTERED))
        assertEquals("低", GrowthTraitsPresentationRules.bandTitle(TraitBand.LOW))
        assertEquals("中", GrowthTraitsPresentationRules.bandTitle(TraitBand.MID))
        assertEquals("高", GrowthTraitsPresentationRules.bandTitle(TraitBand.HIGH))
    }

    @Test
    fun makeProducesReadOnlyRowsInDisplayOrder() {
        val model = GrowthTraitsPresentationRules.make(
            GrowthTraitsFacts(
                closeness = 78,
                curiosity = 40,
                sharpness = 20,
                nocturnal = 66,
                stubborn = 100,
                cognition = CognitionTier.FAMILIAR,
            ),
        )
        assertEquals(5, model.rows.size)
        assertEquals(
            listOf("亲近", "好奇", "锋利", "夜行", "固执"),
            model.rows.map { it.title },
        )
        assertEquals(TraitBand.HIGH, model.rows[0].band)
        assertEquals("高 · 78", "${model.rows[0].bandTitle} · ${model.rows[0].score}")
        assertEquals(TraitBand.MID, model.rows[1].band)
        assertEquals(TraitBand.LOW, model.rows[2].band)
        assertEquals(TraitBand.MID, model.rows[3].band)
        assertEquals(TraitBand.HIGH, model.rows[4].band)
        assertEquals("熟悉", model.cognitionTitle)
    }

    @Test
    fun featureOnlyAcceptsFullServerTraitsReplace() {
        val growth = GrowthFeatureModel(SessionStore().asReader())
        assertNull(growth.traitsModel)

        growth.applyServerTraits(
            GrowthTraitsFacts(
                closeness = 50,
                curiosity = 50,
                sharpness = 50,
                nocturnal = 50,
                stubborn = 50,
                cognition = CognitionTier.INTRO,
            ),
        )
        assertEquals("刚接触", growth.traitsModel!!.cognitionTitle)
        assertEquals(50, growth.traitsFacts!!.closeness)

        // Full replace — not a local +1 merge.
        growth.applyServerTraits(
            GrowthTraitsFacts(
                closeness = 52,
                curiosity = 50,
                sharpness = 50,
                nocturnal = 50,
                stubborn = 50,
                cognition = CognitionTier.INTRO,
            ),
        )
        assertEquals(52, growth.traitsFacts!!.closeness)

        growth.clearTraits()
        assertNull(growth.traitsFacts)
    }

    @Test
    fun localTraitSettlementIsBanned() {
        try {
            GrowthTraitsSettlementBan.adjustTrait(TraitDimension.CLOSENESS, 50, 1)
            throw AssertionError("expected ban")
        } catch (error: IllegalStateException) {
            assertTrue(error.message!!.contains("closeness"))
        }
        try {
            GrowthTraitsSettlementBan.setTraitLocally(TraitDimension.SHARPNESS, 90)
            throw AssertionError("expected ban")
        } catch (error: IllegalStateException) {
            assertTrue(error.message!!.contains("sharpness"))
        }
        try {
            GrowthTraitsSettlementBan.setCognitionLocally(CognitionTier.MASTERED)
            throw AssertionError("expected ban")
        } catch (error: IllegalStateException) {
            assertTrue(error.message!!.contains("cognition"))
        }

        val methods = GrowthFeatureModel::class.java.methods.map { it.name }.toSet()
        assertFalse("increaseBond" in methods)
        assertFalse("adjustTrait" in methods)
        assertFalse("setCloseness" in methods)
        assertTrue(methods.any { it == "applyServerTraits" })
    }
}
