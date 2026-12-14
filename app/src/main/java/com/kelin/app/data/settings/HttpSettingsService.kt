package com.kelin.app.data.settings

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.KelinApiClient
import com.kelin.app.data.network.dto.PatchSpiritRequestDto
import com.kelin.app.data.network.dto.PreferencesPatchDto
import com.kelin.app.data.network.json.KelinJson
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import java.util.UUID

@Serializable
private data class MemoryClearRequestDto(
    @SerialName("client_id") val clientId: String,
    val confirm: String = "CLEAR_ALL_MEMORIES",
)

@Serializable
private data class DeleteAccountRequestDto(
    @SerialName("client_id") val clientId: String,
    val confirm: String = "DELETE_MY_ACCOUNT",
)

@Serializable
data class AccountDeletionDto(
    @SerialName("deletion_id") val deletionId: String,
    val status: String,
    @SerialName("requested_at") val requestedAt: String,
)

@Serializable
private data class FeedbackSubmitRequestDto(
    @SerialName("client_id") val clientId: String,
    val text: String,
)

@Serializable
data class FeedbackSubmitResultDto(
    val id: String,
)

interface SettingsService {
    suspend fun updateVisitOn(clientId: UUID, expectedVersion: Int, visitOn: Boolean)
    suspend fun clearAllMemories(clientId: UUID)
    suspend fun deleteAccount(clientId: UUID): AccountDeletionDto
    suspend fun submitFeedback(clientId: UUID, text: String): FeedbackSubmitResultDto
}

internal class HttpSettingsService(
    private val api: KelinApiClient,
    private val isCurrentSession: () -> Boolean = { true },
) : SettingsService {

    override suspend fun updateVisitOn(clientId: UUID, expectedVersion: Int, visitOn: Boolean) {
        ensureCurrent()
        val body = PatchSpiritRequestDto(
            clientId = clientId.toString(),
            expectedVersion = expectedVersion,
            preferences = PreferencesPatchDto(visitOn = visitOn),
        )
        api.patch(
            "/spirit",
            KelinJson.api.encodeToString(PatchSpiritRequestDto.serializer(), body),
            JsonElement.serializer(),
            TIMEOUT_SECONDS,
        )
    }

    override suspend fun clearAllMemories(clientId: UUID) {
        ensureCurrent()
        val body = MemoryClearRequestDto(clientId = clientId.toString())
        api.delete(
            "/memories",
            KelinJson.api.encodeToString(MemoryClearRequestDto.serializer(), body),
            JsonElement.serializer(),
            TIMEOUT_SECONDS,
        )
    }

    override suspend fun deleteAccount(clientId: UUID): AccountDeletionDto {
        ensureCurrent()
        val body = DeleteAccountRequestDto(clientId = clientId.toString())
        return api.delete(
            "/account",
            KelinJson.api.encodeToString(DeleteAccountRequestDto.serializer(), body),
            AccountDeletionDto.serializer(),
            TIMEOUT_SECONDS,
        )
    }

    override suspend fun submitFeedback(clientId: UUID, text: String): FeedbackSubmitResultDto {
        ensureCurrent()
        val body = FeedbackSubmitRequestDto(clientId = clientId.toString(), text = text)
        return api.post(
            "/feedback",
            KelinJson.api.encodeToString(FeedbackSubmitRequestDto.serializer(), body),
            FeedbackSubmitResultDto.serializer(),
            TIMEOUT_SECONDS,
        )
    }

    private fun ensureCurrent() {
        if (!isCurrentSession()) throw ApiRequestException(AppError.Unauthenticated)
    }

    private companion object {
        const val TIMEOUT_SECONDS = 15L
    }
}
