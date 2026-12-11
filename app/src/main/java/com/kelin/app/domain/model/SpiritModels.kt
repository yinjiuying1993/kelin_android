@file:UseSerializers(LocalUuidSerializer::class)

package com.kelin.app.domain.model

import com.kelin.app.core.serialization.LocalUuidSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.util.UUID

enum class EggType {
    WARM,
    COLD,
    WILD,
}

enum class SpiritStage {
    WHELP,
    FORMED,
    AWAKE,
}

/**
 * Wire status for SpiritPublic / RoomPublic (OpenAPI): home | away.
 * Display four-state mapping lives in [SpiritStatus] / RoomPresenceRules.
 */
enum class PresenceStatus {
    HOME,
    AWAY,
}

/**
 * Room display destinations (product: lost > study > away > home).
 * Not the wire enum — only map from server status fields, never from elapsed time.
 */
enum class SpiritStatus {
    HOME,
    AWAY,
    STUDY,
    LOST,
}

fun PresenceStatus.toSpiritStatus(): SpiritStatus = when (this) {
    PresenceStatus.HOME -> SpiritStatus.HOME
    PresenceStatus.AWAY -> SpiritStatus.AWAY
}

enum class StageImageKey {
    WHELP_IMAGE,
    FORMED_IMAGE,
    AWAKE_IMAGE,
}

@Serializable
data class RoomSnapshot(
    val stageImageKey: StageImageKey,
    val letterKey: String?,
    val textStatus: String,
    val status: PresenceStatus,
)

@Serializable
data class Spirit(
    val id: UUID,
    val name: String,
    val egg: EggType,
    val inviteCode: String,
    val stage: SpiritStage,
    val status: PresenceStatus,
    val version: Int,
    val hatchedAt: String,
    val createdAt: String,
)
