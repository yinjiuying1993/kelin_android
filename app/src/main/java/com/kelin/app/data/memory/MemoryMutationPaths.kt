package com.kelin.app.data.memory

import com.kelin.app.data.network.dto.MemoryClearRequestDto
import com.kelin.app.data.network.dto.MemoryDeleteRequestDto
import com.kelin.app.data.network.dto.MemoryPatchActionDto
import com.kelin.app.data.network.dto.MemoryPatchRequestDto
import com.kelin.app.domain.rules.MemoryMutationRules
import java.util.UUID

/** Path + body builders for memory control actions (A5-T03). */
object MemoryMutationPaths {
    fun patchPath(memoryId: UUID): String = "/memories/$memoryId"

    fun deletePath(memoryId: UUID): String = "/memories/$memoryId"

    const val CLEAR_PATH: String = "/memories"

    fun correctBody(
        clientId: UUID,
        expectedVersion: Int,
        summary: String,
    ): MemoryPatchRequestDto =
        MemoryPatchRequestDto(
            clientId = clientId.toString(),
            expectedVersion = expectedVersion,
            action = MemoryPatchActionDto.CORRECT,
            summary = summary,
        )

    fun sealBody(
        clientId: UUID,
        expectedVersion: Int,
    ): MemoryPatchRequestDto =
        MemoryPatchRequestDto(
            clientId = clientId.toString(),
            expectedVersion = expectedVersion,
            action = MemoryPatchActionDto.SEAL,
            summary = null,
        )

    fun deleteBody(
        clientId: UUID,
        expectedVersion: Int,
    ): MemoryDeleteRequestDto =
        MemoryDeleteRequestDto(
            clientId = clientId.toString(),
            expectedVersion = expectedVersion,
        )

    fun clearBody(clientId: UUID): MemoryClearRequestDto =
        MemoryClearRequestDto(
            clientId = clientId.toString(),
            confirm = MemoryMutationRules.CLEAR_CONFIRM,
        )
}
