package com.kelin.app.domain.model

enum class RoomMoreMenuDestination {
    MEMORY,
    MESSAGES,
    SOCIAL,
    SETTINGS,
}

enum class RoomMoreMenuTint {
    ACCENT,
    COLD,
    WARM,
    SECONDARY,
}

data class RoomMoreMenuRow(
    val destination: RoomMoreMenuDestination,
    val title: String,
    val subtitle: String,
    val tint: RoomMoreMenuTint,
    val showsIndicator: Boolean,
)

data class RoomMoreMenuModel(
    val spiritName: String,
    val stageTitle: String,
    val inviteCode: String,
    val companionDayText: String,
    val rows: List<RoomMoreMenuRow>,
    val avatarUrl: String? = null,
) {
    companion object {
        const val DRAWER_WIDTH_DP: Int = 292
    }
}
