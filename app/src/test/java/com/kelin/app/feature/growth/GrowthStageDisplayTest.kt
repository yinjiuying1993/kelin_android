package com.kelin.app.feature.growth

import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asReader
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.domain.model.PresenceStatus
import com.kelin.app.domain.model.RoomSnapshot
import com.kelin.app.domain.model.Spirit
import com.kelin.app.domain.model.SpiritStage
import com.kelin.app.domain.model.StageImageKey
import com.kelin.app.domain.model.EggType
import com.kelin.app.domain.rules.ClientSettlementBan
import com.kelin.app.domain.rules.GrowthPresentationRules
import com.kelin.app.domain.model.SessionPatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class GrowthStageDisplayTest {
    private val json = KelinJson.api
    private val bootstrapSerializer =
        ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())

    @Test
    fun stageTitlesAndImageNamesAreLocked() {
        assertEquals("幼灵", GrowthPresentationRules.stageTitle(SpiritStage.WHELP))
        assertEquals("成形期", GrowthPresentationRules.stageTitle(SpiritStage.FORMED))
        assertEquals("觉醒", GrowthPresentationRules.stageTitle(SpiritStage.AWAKE))
        assertEquals("whelp_image", GrowthPresentationRules.stageImageName(StageImageKey.WHELP_IMAGE))
        assertEquals("formed_image", GrowthPresentationRules.stageImageName(StageImageKey.FORMED_IMAGE))
        assertEquals("awake_image", GrowthPresentationRules.stageImageName(StageImageKey.AWAKE_IMAGE))
    }

    @Test
    fun stageImageFollowsServerKeyNotStageEnum() {
        assertEquals(
            "whelp_image",
            GrowthPresentationRules.imageFollowsKeyNotStage(
                key = StageImageKey.WHELP_IMAGE,
                stage = SpiritStage.AWAKE,
            ),
        )
        assertEquals(
            "formed_image",
            GrowthPresentationRules.imageFollowsKeyNotStage(
                key = StageImageKey.FORMED_IMAGE,
                stage = SpiritStage.WHELP,
            ),
        )
        assertEquals(
            "awake_image",
            GrowthPresentationRules.imageFollowsKeyNotStage(
                key = StageImageKey.AWAKE_IMAGE,
                stage = SpiritStage.WHELP,
            ),
        )

        val mismatched = GrowthPresentationRules.make(
            spirit = sampleSpirit(stage = SpiritStage.AWAKE),
            room = sampleRoom(StageImageKey.WHELP_IMAGE),
        )
        assertEquals(SpiritStage.AWAKE, mismatched.stage)
        assertEquals("觉醒", mismatched.stageTitle)
        assertEquals(StageImageKey.WHELP_IMAGE, mismatched.stageImageKey)
        assertEquals("whelp_image", mismatched.stageImageName)
    }

    @Test
    fun featureReadsStageAndImageFromSessionStoreOnly() {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val growth = GrowthFeatureModel(store.asReader())

        assertEquals(1, growth.snapshotVersion)
        assertEquals(SpiritStage.FORMED, growth.stage)
        assertEquals("成形期", growth.stageTitle)
        assertEquals(StageImageKey.FORMED_IMAGE, growth.stageImageKey)
        assertEquals("formed_image", growth.stageImageName)
        assertEquals("未名", growth.spiritName)

        // Patch only changes stage_image_key — title still from spirit.stage until spirit patch.
        store.apply(
            SessionPatch(
                snapshotVersion = 2,
                room = store.snapshot!!.room!!.copy(stageImageKey = StageImageKey.AWAKE_IMAGE),
            ),
        )
        assertEquals(StageImageKey.AWAKE_IMAGE, growth.stageImageKey)
        assertEquals("awake_image", growth.stageImageName)
        assertEquals(SpiritStage.FORMED, growth.stage)
        assertEquals("成形期", growth.stageTitle)
    }

    @Test
    fun noSpiritYieldsNullGrowthModel() {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/no_spirit.json"))
        val growth = GrowthFeatureModel(store.asReader())
        assertNull(growth.stageModel)
        assertNull(growth.stageImageName)
    }

    @Test
    fun featureExposesNoLocalStageMutationApis() {
        val banned = listOf(
            "setStage",
            "advanceStage",
            "upgradeStage",
            "setStageImage",
            "increaseBond",
            "applyTraits",
        )
        val methods = GrowthFeatureModel::class.java.methods.map { it.name }.toSet()
        for (name in banned) {
            assertFalse(name in methods)
        }
        for (field in ClientSettlementBan.forbiddenLocalMutations) {
            assertFalse(
                methods.any { it.contains(field, ignoreCase = true) && it.startsWith("set") },
            )
        }
        assertNotNull(GrowthFeatureModel::class.java)
        assertTrue(methods.any { it == "getStageImageName" || it == "getStageModel" })
    }

    @Test
    fun fullUserGrowthMatchesBootstrapFacts() {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/full_user.json"))
        val growth = GrowthFeatureModel(store.asReader())
        val model = requireNotNull(growth.stageModel)
        assertEquals(store.snapshot!!.spirit!!.stage, model.stage)
        assertEquals(store.snapshot!!.room!!.stageImageKey, model.stageImageKey)
        assertEquals(
            GrowthPresentationRules.stageImageName(store.snapshot!!.room!!.stageImageKey),
            model.stageImageName,
        )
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
}
