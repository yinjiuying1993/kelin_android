package com.kelin.app.data.auth

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.executeForPayload
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URI
import java.time.Instant
import java.util.UUID
import java.util.concurrent.TimeUnit

@Serializable
internal data class AuthSession(
    val userId: String,
    val accessToken: String,
    val refreshToken: String,
    val expiresAt: Long,
) {
    val accountId: UUID get() = UUID.fromString(userId)

    init {
        require(accessToken.isNotBlank() && refreshToken.isNotBlank() && expiresAt > 0)
        UUID.fromString(userId)
    }

    override fun toString(): String = "AuthSession(redacted)"
}

internal interface AuthApi {
    suspend fun signInAnonymously(): AuthSession
    suspend fun refresh(refreshToken: String): AuthSession
    suspend fun signOut(accessToken: String)
}

/** Auth confirmed these credentials no longer belong to a usable session. */
internal class InvalidAuthSession : Exception()

internal class SupabaseAuthApi(
    projectUrl: URI,
    private val apiKey: String,
    http: OkHttpClient = OkHttpClient(),
    private val epochSeconds: () -> Long = { Instant.now().epochSecond },
) : AuthApi {
    private val base = projectUrl.toString().trimEnd('/') + "/auth/v1"
    private val client = http.newBuilder()
        .callTimeout(15, TimeUnit.SECONDS)
        .followRedirects(false)
        .retryOnConnectionFailure(false)
        .build()

    // Supabase Auth treats signup without email or phone as anonymous signup.
    override suspend fun signInAnonymously(): AuthSession = session("/signup", "{}")

    override suspend fun refresh(refreshToken: String): AuthSession = session(
        path = "/token?grant_type=refresh_token",
        body = remoteJson.encodeToString(RefreshRequest.serializer(), RefreshRequest(refreshToken)),
    )

    override suspend fun signOut(accessToken: String) {
        try {
            post("/logout?scope=local", body = null, accessToken = accessToken)
        } catch (_: InvalidAuthSession) {
            // Auth no longer knows this session; local sign-out already completed.
        }
    }

    private suspend fun session(path: String, body: String): AuthSession {
        val response = post(path, body)
        return try {
            val dto = remoteJson.decodeFromString(SessionResponse.serializer(), response)
            val now = epochSeconds()
            val expiresAt = dto.expiresAt ?: Math.addExact(now, requireNotNull(dto.expiresIn))
            require(expiresAt > now)
            AuthSession(dto.user.id, dto.accessToken, dto.refreshToken, expiresAt)
        } catch (_: IllegalArgumentException) {
            throw ApiRequestException(AppError.Decoding)
        } catch (_: ArithmeticException) {
            throw ApiRequestException(AppError.Decoding)
        }
    }

    private suspend fun post(path: String, body: String?, accessToken: String? = null): String {
        val request = Request.Builder()
            .url("$base$path")
            .header("apikey", apiKey)
            .header("Accept", "application/json")
            .apply { accessToken?.let { header("Authorization", "Bearer $it") } }
            .post(body?.toRequestBody(jsonType) ?: ByteArray(0).toRequestBody())
            .build()
        val response = client.executeForPayload(request)
        if (response.status in 200..299) return response.body
        val code = try {
            remoteJson.decodeFromString(ErrorResponse.serializer(), response.body).code
        } catch (_: SerializationException) {
            null
        }
        when {
            code in terminalSessionCodes && response.status in setOf(400, 401, 403, 404) -> throw InvalidAuthSession()
            response.status == 401 || response.status == 403 -> throw ApiRequestException(AppError.Unauthenticated)
            response.status == 429 -> throw ApiRequestException(AppError.RateLimited)
            response.status == 408 || response.status == 504 -> throw ApiRequestException(AppError.TimedOut)
            response.status >= 500 -> throw ApiRequestException(AppError.NetworkUnavailable)
            else -> throw ApiRequestException(AppError.Unknown(""))
        }
    }

    @Serializable
    private data class RefreshRequest(@SerialName("refresh_token") val refreshToken: String)

    @Serializable
    private data class SessionResponse(
        @SerialName("access_token") val accessToken: String,
        @SerialName("refresh_token") val refreshToken: String,
        @SerialName("expires_at") val expiresAt: Long? = null,
        @SerialName("expires_in") val expiresIn: Long? = null,
        val user: UserResponse,
    )

    @Serializable
    private data class UserResponse(val id: String)

    @Serializable
    private data class ErrorResponse(@SerialName("error_code") val code: String? = null)

    private companion object {
        val remoteJson = Json { ignoreUnknownKeys = true }
        val jsonType = "application/json; charset=utf-8".toMediaType()
        val terminalSessionCodes = setOf(
            "refresh_token_not_found", "refresh_token_already_used", "session_not_found", "session_expired",
            "user_not_found",
        )
    }
}
