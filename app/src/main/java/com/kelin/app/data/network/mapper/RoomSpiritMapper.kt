package com.kelin.app.data.network.mapper

import com.kelin.app.data.network.dto.EggTypeDto
import com.kelin.app.data.network.dto.PresenceStatusDto
import com.kelin.app.data.network.dto.RoomPublicDto
import com.kelin.app.data.network.dto.SpiritPublicDto
import com.kelin.app.data.network.dto.SpiritStageDto
import com.kelin.app.data.network.dto.StageImageKeyDto
import com.kelin.app.domain.model.EggType
import com.kelin.app.domain.model.PresenceStatus
import com.kelin.app.domain.model.RoomSnapshot
import com.kelin.app.domain.model.Spirit
import com.kelin.app.domain.model.SpiritStage
import com.kelin.app.domain.model.StageImageKey
import java.util.UUID

object RoomSpiritMapper {
    private val inviteCodePattern = Regex("^[A-HJ-NP-Z2-9]{8}$")

    fun toDomain(dto: RoomPublicDto): RoomSnapshot {
        require(dto.textStatus.length in 1..64) {
            "text_status length must be 1..64"
        }
        return RoomSnapshot(
            stageImageKey = dto.stageImageKey.toDomain(),
            letterKey = dto.letterKey,
            textStatus = dto.textStatus,
            status = dto.status.toDomain(),
        )
    }

    fun toDomain(dto: SpiritPublicDto): Spirit {
        require(dto.name.isNotBlank() && dto.name.length <= 20) {
            "spirit name length must be 1..20"
        }
        require(inviteCodePattern.matches(dto.inviteCode)) {
            "invite_code must match ^[A-HJ-NP-Z2-9]{8}$"
        }
        require(dto.version >= 1) { "spirit version must be >= 1" }
        return Spirit(
            id = UUID.fromString(dto.id),
            name = dto.name,
            egg = dto.egg.toDomain(),
            inviteCode = dto.inviteCode,
            stage = dto.stage.toDomain(),
            status = dto.status.toDomain(),
            version = dto.version,
            hatchedAt = dto.hatchedAt,
            createdAt = dto.createdAt,
        )
    }

    private fun StageImageKeyDto.toDomain(): StageImageKey = when (this) {
        StageImageKeyDto.WHELP_IMAGE -> StageImageKey.WHELP_IMAGE
        StageImageKeyDto.FORMED_IMAGE -> StageImageKey.FORMED_IMAGE
        StageImageKeyDto.AWAKE_IMAGE -> StageImageKey.AWAKE_IMAGE
    }

    private fun PresenceStatusDto.toDomain(): PresenceStatus = when (this) {
        PresenceStatusDto.HOME -> PresenceStatus.HOME
        PresenceStatusDto.AWAY -> PresenceStatus.AWAY
    }

    private fun EggTypeDto.toDomain(): EggType = when (this) {
        EggTypeDto.WARM -> EggType.WARM
        EggTypeDto.COLD -> EggType.COLD
        EggTypeDto.WILD -> EggType.WILD
    }

    private fun SpiritStageDto.toDomain(): SpiritStage = when (this) {
        SpiritStageDto.WHELP -> SpiritStage.WHELP
        SpiritStageDto.FORMED -> SpiritStage.FORMED
        SpiritStageDto.AWAKE -> SpiritStage.AWAKE
    }
}
