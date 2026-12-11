package com.kelin.app.data.memory

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.ApiResponse
import com.kelin.app.data.network.KelinApiClient
import com.kelin.app.data.network.dto.MemoryClearRequestDto
import com.kelin.app.data.network.dto.MemoryDeleteRequestDto
import com.kelin.app.data.network.dto.MemoryPageDto
import com.kelin.app.data.network.dto.MemoryPatchRequestDto
import com.kelin.app.data.network.dto.MutationResultDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.MemoryFeedSettingsMapper
import com.kelin.app.data.network.mapper.SessionPatchMapper
import com.kelin.app.domain.model.MemoryFilter
import com.kelin.app.domain.model.MemoryMutation
import com.kelin.app.domain.model.MemoryMutationError
import com.kelin.app.domain.model.MemoryPage
import kotlinx.coroutines.CancellationException
import java.util.UUID

/** Transport verified against the Android memory fixtures; not installed in the live app graph. */
internal class HttpMemoryService(private val api: KelinApiClient) : MemoryService {
    override suspend fun list(filter: MemoryFilter, cursor: String?, limit: Int): MemoryPage = call {
        val dto = api.get(MemoryListQuery.buildPath(filter, cursor, limit), MemoryPageDto.serializer(), 15)
        MemoryFeedSettingsMapper.toDomain(dto)
    }

    override suspend fun correct(id: UUID, expectedVersion: Int, summary: String, clientId: UUID): MemoryMutation =
        patch(id, MemoryMutationPaths.correctBody(clientId, expectedVersion, summary))

    override suspend fun seal(id: UUID, expectedVersion: Int, clientId: UUID): MemoryMutation =
        patch(id, MemoryMutationPaths.sealBody(clientId, expectedVersion))

    private suspend fun patch(id: UUID, body: MemoryPatchRequestDto): MemoryMutation = call {
        mutation(id, api.patchWithMetadata(
            MemoryMutationPaths.patchPath(id),
            KelinJson.api.encodeToString(MemoryPatchRequestDto.serializer(), body),
            MutationResultDto.serializer(),
            timeoutSeconds = 30,
        ))
    }

    override suspend fun delete(id: UUID, expectedVersion: Int, clientId: UUID): MemoryMutation = call {
        val body = MemoryMutationPaths.deleteBody(clientId, expectedVersion)
        mutation(id, api.deleteWithMetadata(
            MemoryMutationPaths.deletePath(id),
            KelinJson.api.encodeToString(MemoryDeleteRequestDto.serializer(), body),
            MutationResultDto.serializer(),
            timeoutSeconds = 30,
        ))
    }

    override suspend fun clearAll(clientId: UUID): MemoryMutation = call {
        val body = MemoryMutationPaths.clearBody(clientId)
        mutation(null, api.deleteWithMetadata(
            MemoryMutationPaths.CLEAR_PATH,
            KelinJson.api.encodeToString(MemoryClearRequestDto.serializer(), body),
            MutationResultDto.serializer(),
            timeoutSeconds = 30,
        ))
    }

    private fun mutation(expectedId: UUID?, response: ApiResponse<MutationResultDto>): MemoryMutation {
        val patch = SessionPatchMapper.toDomain(response.data, response.serverTime)
        val resource = requireNotNull(patch.resource)
        if (expectedId == null) {
            require(resource.type == "memory_clear")
        } else {
            require(resource.type == "memory" && resource.id == expectedId)
        }
        return MemoryMutation(resource.type, resource.id, response.data.resource.status, patch)
    }

    private suspend fun <T> call(request: suspend () -> T): T = try {
        request()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: ApiRequestException) {
        throw when (error.error) {
            AppError.InvalidCursor -> MemoryMutationError.InvalidCursor
            AppError.Conflict, AppError.IdempotencyConflict, AppError.IdempotencyInProgress -> MemoryMutationError.Conflict
            AppError.NotFound -> MemoryMutationError.NotFound
            AppError.NetworkUnavailable, AppError.TimedOut -> MemoryMutationError.NetworkUnavailable
            is AppError.InvalidInput -> MemoryMutationError.InvalidInput
            else -> MemoryMutationError.Unknown
        }
    } catch (_: IllegalArgumentException) {
        throw MemoryMutationError.Unknown
    } catch (_: IllegalStateException) {
        throw MemoryMutationError.Unknown
    }
}
