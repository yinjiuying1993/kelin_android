package com.kelin.app.data.social

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.KelinApiClient
import com.kelin.app.data.network.dto.AddFriendRequestDto
import com.kelin.app.data.network.dto.AddFriendResultDto
import com.kelin.app.data.network.dto.FriendPageDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.domain.model.FriendAddResult
import com.kelin.app.domain.model.FriendMutationError
import com.kelin.app.domain.model.FriendPage
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import java.util.UUID

@Serializable
private data class DeleteFriendRequestDto(
    @SerialName("client_id") val clientId: String,
)

interface FriendDeleteService {
    suspend fun deleteFriend(friendId: UUID, clientId: UUID)
}

internal class HttpFriendService(
    private val api: KelinApiClient,
    private val isCurrentSession: () -> Boolean = { true },
) : FriendService, FriendDeleteService {

    override suspend fun list(cursor: String?, limit: Int): FriendPage {
        ensureCurrent()
        val dto = call {
            api.get(FriendPaths.listPath(limit = limit, cursor = cursor), FriendPageDto.serializer(), TIMEOUT_SECONDS)
        }
        ensureCurrent()
        return decode { FriendMapper.toDomain(dto) }
    }

    override suspend fun add(inviteCode: String, clientId: UUID): FriendAddResult {
        ensureCurrent()
        val body = FriendPaths.createBody(clientId, inviteCode)
        val response = call {
            api.postWithMetadata(
                FriendPaths.CREATE_PATH,
                KelinJson.api.encodeToString(AddFriendRequestDto.serializer(), body),
                AddFriendResultDto.serializer(),
                TIMEOUT_SECONDS,
            )
        }
        ensureCurrent()
        return decode { FriendMapper.toDomain(response.data, response.serverTime) }
    }

    override suspend fun deleteFriend(friendId: UUID, clientId: UUID) {
        ensureCurrent()
        val body = DeleteFriendRequestDto(clientId = clientId.toString())
        call {
            api.delete(
                "/friends/$friendId",
                KelinJson.api.encodeToString(DeleteFriendRequestDto.serializer(), body),
                JsonElement.serializer(),
                TIMEOUT_SECONDS,
            )
        }
    }

    private fun ensureCurrent() {
        if (!isCurrentSession()) throw FriendMutationError.Unknown
    }

    private suspend fun <T> call(request: suspend () -> T): T = try {
        request()
    } catch (failure: ApiRequestException) {
        throw when (failure.error) {
            AppError.NetworkUnavailable, AppError.TimedOut -> FriendMutationError.OfflineBlocked
            is AppError.InvalidInput -> FriendMutationError.InvalidInput
            else -> FriendMutationError.Service(failure.error)
        }
    }

    private fun <T> decode(map: () -> T): T = try {
        map()
    } catch (_: IllegalArgumentException) {
        throw FriendMutationError.Service(AppError.Decoding)
    } catch (_: IllegalStateException) {
        throw FriendMutationError.Service(AppError.Decoding)
    }

    private companion object {
        const val TIMEOUT_SECONDS = 15L
    }
}
