package com.kelin.app.domain.rules

import com.kelin.app.domain.model.EggType
import com.kelin.app.domain.model.PresenceStatus
import com.kelin.app.domain.model.RoomSnapshot
import com.kelin.app.domain.model.Spirit
import com.kelin.app.domain.model.SpiritStage
import com.kelin.app.domain.model.StageImageKey
import com.kelin.app.domain.model.StageImagePlaceholderReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class GrowthResourcePlaceholderTest {
    @Test
    fun knownKeysResolveWithoutPlaceholder() {
        for (key in StageImageKey.entries) {
            val resolved = GrowthResourcePlaceholderRules.resolve(key)
            assertFalse(resolved.isPlaceholder)
            assertNull(resolved.reason)
            assertEquals(key, resolved.sourceKey)
            assertTrue(resolved.resourceName in GrowthResourcePlaceholderRules.knownStageImageNames)
        }
        assertEquals(
            "formed_image",
            GrowthResourcePlaceholderRules.resourceName(StageImageKey.FORMED_IMAGE),
        )
    }

    @Test
    fun missingAndUnknownKeysFallBackToWhelpPlaceholder() {
        val missing = GrowthResourcePlaceholderRules.resolve(null)
        assertTrue(missing.isPlaceholder)
        assertEquals(StageImagePlaceholderReason.MISSING_KEY, missing.reason)
        assertEquals(GrowthResourcePlaceholderRules.PLACEHOLDER_STAGE_IMAGE, missing.resourceName)
        assertNull(missing.sourceKey)

        val blank = GrowthResourcePlaceholderRules.resolveWire("  ")
        assertEquals(StageImagePlaceholderReason.MISSING_KEY, blank.reason)
        assertEquals("whelp_image", blank.resourceName)

        val unknown = GrowthResourcePlaceholderRules.resolveWire("scholar_mark_v2")
        assertTrue(unknown.isPlaceholder)
        assertEquals(StageImagePlaceholderReason.UNKNOWN_KEY, unknown.reason)
        assertEquals("whelp_image", unknown.resourceName)

        // Must not invent formed/awake from unknown names.
        assertFalse(unknown.resourceName.contains("formed"))
        assertFalse(unknown.resourceName.contains("awake"))
    }

    @Test
    fun missingAssetUsesSamePlaceholderNotInventedSprite() {
        val available = setOf("whelp_image")
        val formedMissing = GrowthResourcePlaceholderRules.resolveWithAssetCheck(
            key = StageImageKey.FORMED_IMAGE,
            assetExists = { it in available },
        )
        assertTrue(formedMissing.isPlaceholder)
        assertEquals(StageImagePlaceholderReason.ASSET_UNAVAILABLE, formedMissing.reason)
        assertEquals("whelp_image", formedMissing.resourceName)
        assertEquals(StageImageKey.FORMED_IMAGE, formedMissing.sourceKey)

        val whelpOk = GrowthResourcePlaceholderRules.resolveWithAssetCheck(
            key = StageImageKey.WHELP_IMAGE,
            assetExists = { it in available },
        )
        assertFalse(whelpOk.isPlaceholder)
        assertEquals("whelp_image", whelpOk.resourceName)
    }

    @Test
    fun roomAndGrowthSharePlaceholderFallback() {
        assertEquals(
            "whelp_image",
            RoomSceneRules.stageImageName(null),
        )
        assertEquals(
            "awake_image",
            RoomSceneRules.stageImageName(StageImageKey.AWAKE_IMAGE),
        )
        val resolved = GrowthPresentationRules.resolveStageImage(null)
        assertTrue(resolved.isPlaceholder)
        assertEquals("whelp_image", resolved.resourceName)
    }

    @Test
    fun placeholderDoesNotFollowSpiritStage() {
        // Awake spirit with missing room key still gets whelp placeholder — not awake_image.
        val missing = GrowthResourcePlaceholderRules.resolve(null)
        assertEquals("whelp_image", missing.resourceName)
        assertEquals(
            "whelp_image",
            GrowthPresentationRules.imageFollowsKeyNotStage(
                key = StageImageKey.WHELP_IMAGE,
                stage = SpiritStage.AWAKE,
            ),
        )
        val model = GrowthPresentationRules.make(
            spirit = sampleSpirit(SpiritStage.AWAKE),
            room = sampleRoom(StageImageKey.WHELP_IMAGE),
        )
        assertFalse(model.stageImageIsPlaceholder)
        assertEquals("whelp_image", model.stageImageName)
        assertEquals("觉醒", model.stageTitle)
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
}
