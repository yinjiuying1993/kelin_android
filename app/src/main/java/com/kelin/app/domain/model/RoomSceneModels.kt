package com.kelin.app.domain.model

/**
 * A4-T01 canvas stack order (bottom → top).
 * Weather / motion / light layers are intentionally absent.
 */
enum class RoomCanvasLayer {
    BACKGROUND,
    SPIRIT,
    DOCK,
    OVERLAY,
    ;

    companion object {
        val ordered: List<RoomCanvasLayer> = entries.toList()

        val forbiddenLegacyLayers: Set<String> = setOf(
            "weather",
            "motion",
            "light",
            "layers",
            "pending_sight",
        )
    }
}

data class RoomLetter(
    val titleKey: String,
    val displayTitle: String,
)

/** Read-only room presentation assembled from server presence + room fields. */
data class RoomSceneModel(
    val primaryState: SpiritStatus,
    val isOffline: Boolean,
    val title: String,
    val statusText: String,
    val offlineBannerText: String?,
    val letter: RoomLetter?,
    val spiritVisible: Boolean,
    val primaryDockAction: RoomDockAction,
    val stageImageName: String,
)
