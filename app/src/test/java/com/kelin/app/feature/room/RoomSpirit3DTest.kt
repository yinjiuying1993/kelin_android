package com.kelin.app.feature.room

import java.io.File
import kotlin.math.atan
import kotlin.math.max
import kotlin.math.sqrt
import kotlin.math.tan
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomSpirit3DTest {
    @Test
    fun assetResolverPrefersModelsSubdirectoryAndSharesAcrossGrowthStages() {
        assertEquals(
            "models/spirit.glb",
            RoomSpirit3DAssetResolver.resolveAssetPath { it == "models/spirit.glb" || it == "spirit.glb" },
        )
        assertEquals(
            "spirit.glb",
            RoomSpirit3DAssetResolver.resolveAssetPath { it == "spirit.glb" },
        )
        assertNull(RoomSpirit3DAssetResolver.resolveAssetPath { false })
        assertNull(RoomSpirit3DAssetResolver.resolveAssetPath { throw IllegalStateException("io failure") })

        val stages = listOf("whelp_image", "formed_image", "awake_image", "future_stage")
        val resolved = stages.map { stage ->
            RoomSpirit3DAssetResolver.resolveModelAssetForStage(stage) { it == "models/spirit.glb" }
        }
        assertTrue(resolved.all { it == "models/spirit.glb" })
    }

    @Test
    fun bundledSpiritGlbAssetExistsAndHasValidGlbHeader() {
        val candidates = listOf(
            File("src/main/assets/models/spirit.glb"),
            File("app/src/main/assets/models/spirit.glb"),
        )
        val assetFile = candidates.firstOrNull { it.isFile }
        assertTrue("Expected bundled GLB at src/main/assets/models/spirit.glb", assetFile != null)
        val header = ByteArray(8)
        assetFile!!.inputStream().use { input ->
            assertEquals(8, input.read(header))
        }
        assertEquals("glTF", String(header, 0, 4, Charsets.US_ASCII))
        // glTF version 2 in little-endian uint32
        val version = (header[4].toInt() and 0xFF) or
            ((header[5].toInt() and 0xFF) shl 8) or
            ((header[6].toInt() and 0xFF) shl 16) or
            ((header[7].toInt() and 0xFF) shl 24)
        assertEquals(2, version)
    }

    @Test
    fun fallbackStateCoversPreviewGlesMissingAssetAndRuntimeFailures() {
        assertEquals(
            RoomSpiritRenderMode.Fallback2D(Spirit3DFallbackReason.PREVIEW_OR_INSPECTION),
            resolveInitialSpiritRenderMode(
                isInspectionMode = true,
                supportsOpenGlEs3 = true,
                assetPath = "models/spirit.glb",
            ),
        )
        assertEquals(
            RoomSpiritRenderMode.Fallback2D(Spirit3DFallbackReason.GLES_UNSUPPORTED),
            resolveInitialSpiritRenderMode(
                isInspectionMode = false,
                supportsOpenGlEs3 = false,
                assetPath = "models/spirit.glb",
            ),
        )
        assertEquals(
            RoomSpiritRenderMode.Fallback2D(Spirit3DFallbackReason.ASSET_MISSING),
            resolveInitialSpiritRenderMode(
                isInspectionMode = false,
                supportsOpenGlEs3 = true,
                assetPath = null,
            ),
        )
        assertEquals(
            RoomSpiritRenderMode.Fallback2D(Spirit3DFallbackReason.ASSET_MISSING),
            resolveInitialSpiritRenderMode(
                isInspectionMode = false,
                supportsOpenGlEs3 = true,
                assetPath = "   ",
            ),
        )

        val initial3D = resolveInitialSpiritRenderMode(
            isInspectionMode = false,
            supportsOpenGlEs3 = true,
            assetPath = "models/spirit.glb",
        )
        // isReady=false must stay Model3D (blank/loading) — UI must not flash Fallback2D stage art.
        assertEquals(RoomSpiritRenderMode.Model3D("models/spirit.glb", isReady = false), initial3D)

        val ready3D = initial3D.onModelReady()
        assertEquals(RoomSpiritRenderMode.Model3D("models/spirit.glb", isReady = true), ready3D)

        val failedInit = initial3D.onRenderFailed(Spirit3DFallbackReason.RENDERER_INIT_FAILED)
        assertEquals(RoomSpiritRenderMode.Fallback2D(Spirit3DFallbackReason.RENDERER_INIT_FAILED), failedInit)
        assertEquals(failedInit, failedInit.onModelReady())

        val failedLoad = ready3D.onRenderFailed(Spirit3DFallbackReason.MODEL_LOAD_FAILED)
        assertEquals(RoomSpiritRenderMode.Fallback2D(Spirit3DFallbackReason.MODEL_LOAD_FAILED), failedLoad)
    }

    @Test
    fun centeringTransformNegatesBoundingBoxCenterInColumnMajorMatrix() {
        val box = SpiritBoundingBox(
            centerX = 0.011269,
            centerY = -0.159309,
            centerZ = -0.522689,
            halfExtentX = 0.348483,
            halfExtentY = 0.382917,
            halfExtentZ = 0.522689,
        )
        val transform = RoomSpirit3DFraming.computeModelCenteringTransform(box)
        assertEquals(-0.011269f, transform.translationX, 1e-5f)
        assertEquals(0.159309f, transform.translationY, 1e-5f)
        assertEquals(0.522689f, transform.translationZ, 1e-5f)

        val matrix = transform.toColumnMajorMatrix()
        assertEquals(16, matrix.size)
        assertArrayEquals(
            floatArrayOf(
                1f, 0f, 0f, 0f,
                0f, 1f, 0f, 0f,
                0f, 0f, 1f, 0f,
                transform.translationX, transform.translationY, transform.translationZ, 1f,
            ),
            matrix,
            1e-6f,
        )

        val invalidBox = SpiritBoundingBox(1.0, 2.0, 3.0, 0.0, 0.0, 0.0)
        val identity = RoomSpirit3DFraming.computeModelCenteringTransform(invalidBox)
        assertEquals(SpiritModelTransform(0f, 0f, 0f), identity)
    }

    @Test
    fun cameraPoseFramesModelWith35DegFovPaddingAndVerticalOffset() {
        val box = SpiritBoundingBox(
            centerX = 0.011269,
            centerY = -0.159309,
            centerZ = -0.522689,
            halfExtentX = 0.348483,
            halfExtentY = 0.382917,
            halfExtentZ = 0.522689,
        )

        // Square viewport
        val squarePose = RoomSpirit3DFraming.computeCameraPose(box, viewportWidth = 800, viewportHeight = 800)
        val tanHalfVFov = tan(Math.toRadians(35.0) * 0.5)
        val expectedSquareDist = max(box.halfExtentY * 1.28 / tanHalfVFov, box.halfExtentX * 1.28 / tanHalfVFov) + box.halfExtentZ
        val expectedTargetY = -(box.extentY * 0.02)

        assertEquals(35.0, squarePose.verticalFovDegrees, 1e-6)
        assertEquals(1.0, squarePose.aspect, 1e-6)
        assertEquals(expectedSquareDist, squarePose.eyeZ, 1e-5)
        assertEquals(expectedTargetY, squarePose.eyeY, 1e-6)
        assertEquals(expectedTargetY, squarePose.targetY, 1e-6)
        assertTrue(squarePose.near > 0.0)
        assertTrue(squarePose.far > squarePose.eyeZ)

        // Narrow portrait viewport must pull camera farther back to fit model width
        val portraitPose = RoomSpirit3DFraming.computeCameraPose(box, viewportWidth = 400, viewportHeight = 800)
        val portraitAspect = 0.5
        val tanHalfHFov = tan(atan(tanHalfVFov * portraitAspect))
        val expectedPortraitDist = max(box.halfExtentY * 1.28 / tanHalfVFov, box.halfExtentX * 1.28 / tanHalfHFov) + box.halfExtentZ
        assertEquals(expectedPortraitDist, portraitPose.eyeZ, 1e-5)
        assertTrue(portraitPose.eyeZ > squarePose.eyeZ)

        // Degenerate viewport and bounding box stay finite and safe
        val safePose = RoomSpirit3DFraming.computeCameraPose(
            SpiritBoundingBox(0.0, 0.0, 0.0, 0.0, 0.0, 0.0),
            viewportWidth = 0,
            viewportHeight = -10,
        )
        assertEquals(1.0, safePose.aspect, 1e-6)
        assertTrue(safePose.eyeZ >= RoomSpirit3DFraming.MIN_CAMERA_DISTANCE)
        assertTrue(safePose.near > 0.0 && safePose.far > safePose.near)
    }

    @Test
    fun layoutMetricsAndLightingMatchIosRoomSpec() {
        assertEquals(0.46f, RoomSpiritLayoutMetrics.SPIRIT_VERTICAL_POSITION_FRACTION, 1e-6f)
        assertEquals(-0.08f, RoomSpiritLayoutMetrics.SPIRIT_VERTICAL_BIAS, 1e-6f)
        assertEquals(1.45f, RoomSpiritLayoutMetrics.MODEL_DISPLAY_SCALE, 1e-6f)

        val dir = RoomSpirit3DLighting.normalizedKeyLightDirection()
        val len = sqrt(dir[0] * dir[0] + dir[1] * dir[1] + dir[2] * dir[2])
        assertEquals(1f, len, 1e-5f)
        assertEquals(0.35f, RoomSpirit3DLighting.AMBIENT_LIGHT_INTENSITY / RoomSpirit3DLighting.KEY_LIGHT_INTENSITY_LUX, 1e-4f)
    }
}
