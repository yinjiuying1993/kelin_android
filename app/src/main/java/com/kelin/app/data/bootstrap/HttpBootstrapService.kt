package com.kelin.app.data.bootstrap

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.KelinApiClient
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.domain.model.BootstrapSnapshot

/** Transport verified against the Android fixtures; not installed in the live app graph. */
internal class HttpBootstrapService(private val api: KelinApiClient) : BootstrapService {
    override suspend fun fetchBootstrap(): BootstrapSnapshot {
        val response = api.getWithMetadata("/bootstrap", BootstrapSnapshotDto.serializer(), timeoutSeconds = 15)
        return try {
            BootstrapMapper.toDomain(response.data, response.serverTime, response.requestId)
        } catch (_: IllegalArgumentException) {
            throw ApiRequestException(AppError.Decoding)
        } catch (_: IllegalStateException) {
            throw ApiRequestException(AppError.Decoding)
        }
    }
}
