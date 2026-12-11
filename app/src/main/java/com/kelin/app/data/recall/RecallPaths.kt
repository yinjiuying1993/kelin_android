package com.kelin.app.data.recall

import com.kelin.app.data.network.dto.RecallMethodDto
import com.kelin.app.data.network.dto.RecallRequestDto
import com.kelin.app.domain.model.RecallMethod
import java.util.UUID

object RecallPaths {
    const val CREATE_PATH: String = "/recall"

    fun createBody(
        clientId: UUID,
        method: RecallMethod = RecallMethod.FOOD,
    ): RecallRequestDto {
        require(method == RecallMethod.FOOD) { "recall method must be food" }
        return RecallRequestDto(
            clientId = clientId.toString(),
            method = RecallMethodDto.FOOD,
        )
    }
}
