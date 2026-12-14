package com.kelin.app.feature.room

/**
 * Pure Kotlin asset resolution, fallback state machine, and layout constants for the Room 3D spirit.
 */
object RoomSpirit3DAssetResolver {
    const val DEFAULT_MODEL_ASSET_PATH: String = "models/spirit.glb"

    val CANDIDATE_ASSET_PATHS: List<String> = listOf(
        DEFAULT_MODEL_ASSET_PATH,
        "spirit.glb",
    )

    fun resolveAssetPath(assetExists: (String) -> Boolean): String? =
        CANDIDATE_ASSET_PATHS.firstOrNull { candidate ->
            try {
                assetExists(candidate)
            } catch (_: Throwable) {
                false
            }
        }

    /**
     * All growth stages (`whelp_image`, `formed_image`, `awake_image`) share the same 3D model,
     * matching iOS RoomSpiritEntityView behavior.
     */
    fun resolveModelAssetForStage(
        @Suppress("UNUSED_PARAMETER") stageImageName: String,
        assetExists: (String) -> Boolean,
    ): String? = resolveAssetPath(assetExists)
}

enum class Spirit3DFallbackReason {
    PREVIEW_OR_INSPECTION,
    GLES_UNSUPPORTED,
    ASSET_MISSING,
    RENDERER_INIT_FAILED,
    MODEL_LOAD_FAILED,
}

sealed interface RoomSpiritRenderMode {
    data class Model3D(
        val assetPath: String,
        val isReady: Boolean = false,
    ) : RoomSpiritRenderMode

    data class Fallback2D(
        val reason: Spirit3DFallbackReason,
    ) : RoomSpiritRenderMode
}

internal fun resolveInitialSpiritRenderMode(
    isInspectionMode: Boolean,
    supportsOpenGlEs3: Boolean,
    assetPath: String?,
): RoomSpiritRenderMode = when {
    isInspectionMode -> RoomSpiritRenderMode.Fallback2D(Spirit3DFallbackReason.PREVIEW_OR_INSPECTION)
    !supportsOpenGlEs3 -> RoomSpiritRenderMode.Fallback2D(Spirit3DFallbackReason.GLES_UNSUPPORTED)
    assetPath.isNullOrBlank() -> RoomSpiritRenderMode.Fallback2D(Spirit3DFallbackReason.ASSET_MISSING)
    else -> RoomSpiritRenderMode.Model3D(assetPath = assetPath, isReady = false)
}

internal fun RoomSpiritRenderMode.onModelReady(): RoomSpiritRenderMode = when (this) {
    is RoomSpiritRenderMode.Model3D -> copy(isReady = true)
    is RoomSpiritRenderMode.Fallback2D -> this
}

internal fun RoomSpiritRenderMode.onRenderFailed(
    reason: Spirit3DFallbackReason,
): RoomSpiritRenderMode = RoomSpiritRenderMode.Fallback2D(reason)

object RoomSpiritLayoutMetrics {
    /** Matches iOS RoomSceneStack spirit vertical placement (y = 0.46). */
    const val SPIRIT_VERTICAL_POSITION_FRACTION: Float = 0.46f

    /** Compose BiasAlignment verticalBias corresponding to y = 0.46: (0.46 * 2) - 1 = -0.08. */
    const val SPIRIT_VERTICAL_BIAS: Float = (SPIRIT_VERTICAL_POSITION_FRACTION * 2f) - 1f

    /** Matches iOS RoomSpiritEntityView modelDisplayScale relative to the 2D stage box. */
    const val MODEL_DISPLAY_SCALE: Float = 1.45f

    const val BASE_SPIRIT_MAX_SIZE_DP: Float = 300f
}
