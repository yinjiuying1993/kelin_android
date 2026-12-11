package com.kelin.app.domain.rules

import com.kelin.app.domain.model.ResolvedStageImage
import com.kelin.app.domain.model.StageImageKey
import com.kelin.app.domain.model.StageImagePlaceholderReason

/**
 * Stage image resource resolution + missing-key placeholder (A6-T04).
 * Unknown / null / unloaded assets fall back to [PLACEHOLDER_STAGE_IMAGE].
 * Never maps placeholder from spirit.stage, bond, or traits.
 */
object GrowthResourcePlaceholderRules {
    const val PLACEHOLDER_STAGE_IMAGE: String = "whelp_image"

    val knownStageImageNames: Set<String> = setOf(
        "whelp_image",
        "formed_image",
        "awake_image",
    )

    fun resourceName(key: StageImageKey): String =
        when (key) {
            StageImageKey.WHELP_IMAGE -> "whelp_image"
            StageImageKey.FORMED_IMAGE -> "formed_image"
            StageImageKey.AWAKE_IMAGE -> "awake_image"
        }

    fun resolve(key: StageImageKey?): ResolvedStageImage {
        if (key == null) {
            return placeholder(reason = StageImagePlaceholderReason.MISSING_KEY, sourceKey = null)
        }
        val name = resourceName(key)
        return ResolvedStageImage(
            resourceName = name,
            sourceKey = key,
            isPlaceholder = false,
            reason = null,
        )
    }

    /**
     * Resolve a raw wire/resource string that may be blank or unknown
     * (e.g. before DTO enum mapping, or a stale cache key).
     */
    fun resolveWire(raw: String?): ResolvedStageImage {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) {
            return placeholder(reason = StageImagePlaceholderReason.MISSING_KEY, sourceKey = null)
        }
        if (trimmed !in knownStageImageNames) {
            return placeholder(reason = StageImagePlaceholderReason.UNKNOWN_KEY, sourceKey = null)
        }
        val key = when (trimmed) {
            "whelp_image" -> StageImageKey.WHELP_IMAGE
            "formed_image" -> StageImageKey.FORMED_IMAGE
            "awake_image" -> StageImageKey.AWAKE_IMAGE
            else -> null
        }
        return ResolvedStageImage(
            resourceName = trimmed,
            sourceKey = key,
            isPlaceholder = false,
            reason = null,
        )
    }

    /**
     * After resolving the key, verify the drawable/asset exists.
     * Missing asset → same placeholder (not a different invented sprite).
     */
    fun resolveWithAssetCheck(
        key: StageImageKey?,
        assetExists: (String) -> Boolean,
    ): ResolvedStageImage {
        val resolved = resolve(key)
        if (resolved.isPlaceholder) return resolved
        return if (assetExists(resolved.resourceName)) {
            resolved
        } else {
            placeholder(
                reason = StageImagePlaceholderReason.ASSET_UNAVAILABLE,
                sourceKey = resolved.sourceKey,
            )
        }
    }

    private fun placeholder(
        reason: StageImagePlaceholderReason,
        sourceKey: StageImageKey?,
    ): ResolvedStageImage =
        ResolvedStageImage(
            resourceName = PLACEHOLDER_STAGE_IMAGE,
            sourceKey = sourceKey,
            isPlaceholder = true,
            reason = reason,
        )
}
