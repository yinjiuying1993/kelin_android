package com.kelin.app.domain.rules

import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asReader
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.domain.model.EggType
import com.kelin.app.domain.model.PresenceStatus
import com.kelin.app.domain.model.RoomSnapshot
import com.kelin.app.domain.model.Spirit
import com.kelin.app.domain.model.SpiritStage
import com.kelin.app.domain.model.StageImageKey
import com.kelin.app.domain.model.TraitDimension
import com.kelin.app.feature.growth.GrowthFeatureModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class GrowthStageDerivationBanTest {
    private val json = KelinJson.api
    private val bootstrapSerializer =
        ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())

    @Test
    fun bondAndMemoryStatsMustNotDeriveStage() {
        assertFails("bond") {
            GrowthStageDerivationBan.deriveStageFromBond(
                bond = GrowthStageDerivationBan.SERVER_FORMED_BOND_THRESHOLD,
                activeMemoryTypeCount = GrowthStageDerivationBan.SERVER_FORMED_ACTIVE_TYPE_COUNT,
            )
        }
        assertFails("bond") {
            GrowthStageDerivationBan.deriveStageFromBond(
                bond = GrowthStageDerivationBan.SERVER_AWAKE_BOND_THRESHOLD,
                activeMemoryTypeCount = 5,
            )
        }
        assertFails("evolution") {
            GrowthStageDerivationBan.evaluateEvolution(
                current = SpiritStage.FORMED,
                bond = 100,
                hasKnowledgeGrowth = true,
                hasLifeExperience = true,
            )
        }
    }

    @Test
    fun timeAndPurchaseMustNotAdvanceStage() {
        assertFails("elapsed") {
            GrowthStageDerivationBan.advanceStageByElapsed(elapsedHours = 72)
        }
        assertFails("purchase") {
            GrowthStageDerivationBan.purchaseStageUpgrade(SpiritStage.AWAKE)
        }
    }

    @Test
    fun stageImageMustNotBeMappedFromStageOrTraits() {
        assertFails("stage_image_key") {
            GrowthStageDerivationBan.deriveStageImageFromStage(SpiritStage.AWAKE)
        }
        assertFails("traits") {
            GrowthStageDerivationBan.deriveStageImageFromTraits(
                mapOf(
                    TraitDimension.CLOSENESS to 100,
                    TraitDimension.CURIOSITY to 100,
                ),
            )
        }
        assertFails("stage_image_key") {
            GrowthStageDerivationBan.setStageImageLocally(StageImageKey.AWAKE_IMAGE)
        }
    }

    @Test
    fun displayStillFollowsServerFactsWhenThresholdsWouldPass() {
        // Even with "enough" bond/types in the hypothetical, UI only shows server stage/key.
        val model = GrowthPresentationRules.make(
            spirit = sampleSpirit(SpiritStage.WHELP),
            room = sampleRoom(StageImageKey.WHELP_IMAGE),
        )
        assertEquals(SpiritStage.WHELP, model.stage)
        assertEquals("幼灵", model.stageTitle)
        assertEquals("whelp_image", model.stageImageName)
        assertEquals(
            "whelp_image",
            GrowthPresentationRules.imageFollowsKeyNotStage(
                key = StageImageKey.WHELP_IMAGE,
                stage = SpiritStage.AWAKE,
            ),
        )
    }

    @Test
    fun growthFeatureAndPresentationExposeNoDerivationApis() {
        val banned = listOf(
            "deriveStage",
            "evaluateEvolution",
            "advanceStage",
            "purchaseStage",
            "setStage",
            "setStageImage",
            "increaseBond",
        )
        for (type in listOf(
            GrowthFeatureModel::class.java,
            GrowthPresentationRules::class.java,
            GrowthStageDerivationBan::class.java,
        )) {
            val methods = type.methods.map { it.name }.toSet()
            for (name in banned) {
                if (type == GrowthStageDerivationBan::class.java) {
                    // Ban object exposes hard-fail methods; Feature/Rules must not.
                    continue
                }
                assertFalse("${type.simpleName} must not expose $name", name in methods)
            }
        }
        val banMethods = GrowthStageDerivationBan::class.java.methods.map { it.name }.toSet()
        assertTrue("deriveStageFromBond" in banMethods)
        assertTrue("evaluateEvolution" in banMethods)
        assertTrue("advanceStageByElapsed" in banMethods)
        assertTrue("purchaseStageUpgrade" in banMethods)
    }

    @Test
    fun sessionGrowthFeatureDoesNotRewriteStageFromLocalGuess() {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val growth = GrowthFeatureModel(store.asReader())
        val beforeStage = growth.stage
        val beforeImage = growth.stageImageName
        // Attempting local derivation must throw; store unchanged.
        try {
            GrowthStageDerivationBan.deriveStageFromBond(bond = 99, activeMemoryTypeCount = 4)
        } catch (_: IllegalStateException) {
            // expected
        }
        assertEquals(beforeStage, growth.stage)
        assertEquals(beforeImage, growth.stageImageName)
        assertEquals(SpiritStage.FORMED, growth.stage)
        assertEquals("formed_image", growth.stageImageName)
    }

    @Test
    fun serverThresholdConstantsAreDocumentedNotEvaluated() {
        assertEquals(20, GrowthStageDerivationBan.SERVER_FORMED_BOND_THRESHOLD)
        assertEquals(50, GrowthStageDerivationBan.SERVER_AWAKE_BOND_THRESHOLD)
        assertEquals(3, GrowthStageDerivationBan.SERVER_FORMED_ACTIVE_TYPE_COUNT)
        // ClientSettlementBan still covers direct setStageLocally.
        assertFailsWithMessage("stage") {
            ClientSettlementBan.setStageLocally("awake")
        }
    }

    private fun sampleSpirit(stage: SpiritStage): Spirit =
        Spirit(
            id = UUID.fromString("10000000-0000-4000-8000-000000000001"),
            name = "雾生",
            egg = EggType.COLD,
            inviteCode = "ABCD",
            stage = stage,
            status = PresenceStatus.HOME,
            version = 1,
            hatchedAt = "2026-09-08T00:00:00Z",
            createdAt = "2026-09-08T00:00:00Z",
        )

    private fun sampleRoom(key: StageImageKey): RoomSnapshot =
        RoomSnapshot(
            stageImageKey = key,
            letterKey = null,
            textStatus = "在家",
            status = PresenceStatus.HOME,
        )

    private fun loadBootstrap(path: String) =
        BootstrapMapper.toDomain(json.decodeFromString(bootstrapSerializer, readResource(path)))

    private fun readResource(path: String): String {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return stream.bufferedReader().use { it.readText() }
    }

    private fun assertFails(
        token: String,
        block: () -> Unit,
    ) {
        try {
            block()
            throw AssertionError("expected derivation ban containing $token")
        } catch (error: IllegalStateException) {
            assertTrue(error.message!!.contains("must not"))
            assertTrue(
                error.message!!.contains(token) ||
                    error.message!!.contains("stage") ||
                    error.message!!.contains("bond"),
            )
        }
    }

    private fun assertFailsWithMessage(
        field: String,
        block: () -> Unit,
    ) {
        try {
            block()
            throw AssertionError("expected failure for $field")
        } catch (error: IllegalStateException) {
            assertTrue(error.message!!.contains(field))
        }
    }
}
