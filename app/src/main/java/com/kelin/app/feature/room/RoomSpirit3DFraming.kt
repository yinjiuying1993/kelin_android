package com.kelin.app.feature.room

import kotlin.math.atan
import kotlin.math.max
import kotlin.math.sqrt
import kotlin.math.tan

data class SpiritBoundingBox(
    val centerX: Double,
    val centerY: Double,
    val centerZ: Double,
    val halfExtentX: Double,
    val halfExtentY: Double,
    val halfExtentZ: Double,
) {
    val extentX: Double get() = halfExtentX * 2.0
    val extentY: Double get() = halfExtentY * 2.0
    val extentZ: Double get() = halfExtentZ * 2.0

    val isValid: Boolean
        get() = centerX.isFinite() && centerY.isFinite() && centerZ.isFinite() &&
            halfExtentX.isFinite() && halfExtentY.isFinite() && halfExtentZ.isFinite() &&
            halfExtentX >= 0.0 && halfExtentY >= 0.0 && halfExtentZ >= 0.0 &&
            (halfExtentX > 0.0 || halfExtentY > 0.0 || halfExtentZ > 0.0)
}

data class SpiritModelTransform(
    val translationX: Float,
    val translationY: Float,
    val translationZ: Float,
) {
    /** Column-major 4x4 translation matrix expected by Filament TransformManager.setTransform. */
    fun toColumnMajorMatrix(): FloatArray = floatArrayOf(
        1f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f,
        0f, 0f, 1f, 0f,
        translationX, translationY, translationZ, 1f,
    )
}

data class SpiritCameraPose(
    val eyeX: Double,
    val eyeY: Double,
    val eyeZ: Double,
    val targetX: Double,
    val targetY: Double,
    val targetZ: Double,
    val upX: Double = 0.0,
    val upY: Double = 1.0,
    val upZ: Double = 0.0,
    val near: Double,
    val far: Double,
    val verticalFovDegrees: Double,
    val aspect: Double,
)

object RoomSpirit3DFraming {
    const val DEFAULT_VERTICAL_FOV_DEGREES: Double = 35.0
    const val DEFAULT_PADDING_FACTOR: Double = 1.28
    const val DEFAULT_VERTICAL_OFFSET_RATIO: Double = 0.02
    const val MIN_CAMERA_DISTANCE: Double = 0.25

    fun computeModelCenteringTransform(boundingBox: SpiritBoundingBox): SpiritModelTransform {
        if (!boundingBox.isValid) {
            return SpiritModelTransform(0f, 0f, 0f)
        }
        return SpiritModelTransform(
            translationX = (-boundingBox.centerX).toFloat(),
            translationY = (-boundingBox.centerY).toFloat(),
            translationZ = (-boundingBox.centerZ).toFloat(),
        )
    }

    fun computeCameraPose(
        boundingBox: SpiritBoundingBox,
        viewportWidth: Int,
        viewportHeight: Int,
        verticalFovDegrees: Double = DEFAULT_VERTICAL_FOV_DEGREES,
        paddingFactor: Double = DEFAULT_PADDING_FACTOR,
        verticalOffsetRatio: Double = DEFAULT_VERTICAL_OFFSET_RATIO,
    ): SpiritCameraPose {
        val safeAspect = if (viewportWidth > 0 && viewportHeight > 0) {
            viewportWidth.toDouble() / viewportHeight.toDouble()
        } else {
            1.0
        }
        val safeFov = verticalFovDegrees.coerceIn(10.0, 120.0)
        val safePadding = max(1.0, paddingFactor)

        val halfX = if (boundingBox.isValid) max(boundingBox.halfExtentX, 1e-4) else 0.5
        val halfY = if (boundingBox.isValid) max(boundingBox.halfExtentY, 1e-4) else 0.5
        val halfZ = if (boundingBox.isValid) max(boundingBox.halfExtentZ, 1e-4) else 0.5

        val halfVFovRad = Math.toRadians(safeFov) * 0.5
        val tanHalfVFov = tan(halfVFovRad)
        val halfHFovRad = atan(tanHalfVFov * safeAspect)
        val tanHalfHFov = tan(halfHFovRad)

        val distanceForHeight = (halfY * safePadding) / tanHalfVFov
        val distanceForWidth = (halfX * safePadding) / tanHalfHFov
        val distance = max(MIN_CAMERA_DISTANCE, max(distanceForHeight, distanceForWidth) + halfZ)

        // Slight downward camera/target shift matching iOS y = -modelExtents.y * 0.02.
        val targetY = -(halfY * 2.0) * verticalOffsetRatio
        val boundingRadius = sqrt(halfX * halfX + halfY * halfY + halfZ * halfZ)
        val near = max(0.05, distance - boundingRadius * 3.0)
        val far = max(near + 10.0, distance + boundingRadius * 6.0)

        return SpiritCameraPose(
            eyeX = 0.0,
            eyeY = targetY,
            eyeZ = distance,
            targetX = 0.0,
            targetY = targetY,
            targetZ = 0.0,
            near = near,
            far = far,
            verticalFovDegrees = safeFov,
            aspect = safeAspect,
        )
    }
}

object RoomSpirit3DLighting {
    /** Purple-tinted directional key light matching iOS RGB(140, 124, 255). */
    const val KEY_LIGHT_COLOR_R: Float = 140f / 255f
    const val KEY_LIGHT_COLOR_G: Float = 124f / 255f
    const val KEY_LIGHT_COLOR_B: Float = 255f / 255f
    const val KEY_LIGHT_INTENSITY_LUX: Float = 80_000f

    /** White ambient light matching iOS 350 / 1000 ratio relative to key light. */
    const val AMBIENT_LIGHT_INTENSITY: Float = 28_000f

    fun normalizedKeyLightDirection(): FloatArray {
        val x = -0.35f
        val y = -0.55f
        val z = -0.75f
        val len = sqrt(x * x + y * y + z * z)
        return floatArrayOf(x / len, y / len, z / len)
    }

    fun whiteAmbientIrradianceSh(): FloatArray = floatArrayOf(1f, 1f, 1f)
}
