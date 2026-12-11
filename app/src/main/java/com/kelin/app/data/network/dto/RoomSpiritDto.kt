package com.kelin.app.data.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Room four-piece public DTO.
 * Source: `4_server/app/schemas/room.py` RoomPublic.
 * Forbidden V0 keys (weather / layers / pending_sight / …) fail under strict Json.
 */
@Serializable
data class RoomPublicDto(
    @SerialName("stage_image_key") val stageImageKey: StageImageKeyDto,
    @SerialName("letter_key") val letterKey: String? = null,
    @SerialName("text_status") val textStatus: String,
    val status: PresenceStatusDto,
)

/**
 * Spirit public DTO (bootstrap / create patch).
 * Source: `4_server/app/schemas/spirit.py` SpiritPublic.
 * Forbidden V0 key scholar_marks fails under strict Json.
 */
@Serializable
data class SpiritPublicDto(
    val id: String,
    val name: String,
    val egg: EggTypeDto,
    @SerialName("invite_code") val inviteCode: String,
    val stage: SpiritStageDto,
    val status: PresenceStatusDto,
    val version: Int,
    @SerialName("hatched_at") val hatchedAt: String,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
enum class StageImageKeyDto {
    @SerialName("whelp_image")
    WHELP_IMAGE,

    @SerialName("formed_image")
    FORMED_IMAGE,

    @SerialName("awake_image")
    AWAKE_IMAGE,
}

@Serializable
enum class PresenceStatusDto {
    @SerialName("home")
    HOME,

    @SerialName("away")
    AWAY,
}

@Serializable
enum class EggTypeDto {
    @SerialName("warm")
    WARM,

    @SerialName("cold")
    COLD,

    @SerialName("wild")
    WILD,
}

@Serializable
enum class SpiritStageDto {
    @SerialName("whelp")
    WHELP,

    @SerialName("formed")
    FORMED,

    @SerialName("awake")
    AWAKE,
}
