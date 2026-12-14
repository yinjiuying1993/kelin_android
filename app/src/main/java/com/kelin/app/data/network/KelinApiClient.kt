package com.kelin.app.data.network

import com.kelin.app.core.error.AppError
import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.ApiErrorMapper
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.io.InterruptedIOException
import java.net.URI
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

fun interface AccessTokenProvider {
    suspend fun currentAccessToken(): String

    suspend fun refreshAfterUnauthorized(rejectedToken: String): String? = null
}

internal class ApiResponse<T>(val data: T, val requestId: String, val serverTime: String)

/**
 * Shared JSON transport for `/api/v1`. Session recovery belongs to the token provider.
 */
class KelinApiClient(
    private val baseUrl: URI,
    private val accessToken: AccessTokenProvider,
    private val http: OkHttpClient = OkHttpClient(),
) {
    internal val apiBaseUri: URI
        get() = baseUrl

    internal val httpClient: OkHttpClient
        get() = http

    suspend fun <T> get(path: String, serializer: KSerializer<T>, timeoutSeconds: Long): T =
        getWithMetadata(path, serializer, timeoutSeconds).data

    internal suspend fun <T> getWithMetadata(path: String, serializer: KSerializer<T>, timeoutSeconds: Long): ApiResponse<T> =
        exchange(method = "GET", path = path, body = null, serializer = serializer, timeoutSeconds = timeoutSeconds)

    suspend fun <T> post(path: String, jsonBody: String? = null, serializer: KSerializer<T>, timeoutSeconds: Long): T =
        postWithMetadata(path, jsonBody, serializer, timeoutSeconds).data

    internal suspend fun <T> postWithMetadata(
        path: String,
        jsonBody: String?,
        serializer: KSerializer<T>,
        timeoutSeconds: Long,
    ): ApiResponse<T> = exchange(method = "POST", path = path, body = jsonBody, serializer = serializer, timeoutSeconds = timeoutSeconds)

    internal suspend fun <T> postMultipartWithMetadata(
        path: String,
        bodyBytes: ByteArray,
        boundary: String,
        serializer: KSerializer<T>,
        timeoutSeconds: Long,
    ): ApiResponse<T> = exchangeBody(
        method = "POST",
        path = path,
        requestBody = bodyBytes.toRequestBody("multipart/form-data; boundary=$boundary".toMediaType()),
        serializer = serializer,
        timeoutSeconds = timeoutSeconds,
    )

    suspend fun <T> patch(path: String, jsonBody: String, serializer: KSerializer<T>, timeoutSeconds: Long): T =
        patchWithMetadata(path, jsonBody, serializer, timeoutSeconds).data

    internal suspend fun <T> patchWithMetadata(path: String, jsonBody: String, serializer: KSerializer<T>, timeoutSeconds: Long): ApiResponse<T> =
        exchange(method = "PATCH", path = path, body = jsonBody, serializer = serializer, timeoutSeconds = timeoutSeconds)

    suspend fun <T> put(path: String, jsonBody: String? = null, serializer: KSerializer<T>, timeoutSeconds: Long): T =
        exchange(method = "PUT", path = path, body = jsonBody, serializer = serializer, timeoutSeconds = timeoutSeconds).data

    suspend fun <T> delete(path: String, jsonBody: String? = null, serializer: KSerializer<T>, timeoutSeconds: Long): T =
        deleteWithMetadata(path, jsonBody, serializer, timeoutSeconds).data

    internal suspend fun <T> deleteWithMetadata(path: String, jsonBody: String?, serializer: KSerializer<T>, timeoutSeconds: Long): ApiResponse<T> =
        exchange(method = "DELETE", path = path, body = jsonBody, serializer = serializer, timeoutSeconds = timeoutSeconds)

    internal fun spiritChatStreamTransport(): com.kelin.app.data.spiritchat.SpiritChatStreamTransport =
        com.kelin.app.data.spiritchat.SpiritChatStreamTransport(
            baseUrl = baseUrl,
            accessToken = accessToken,
            http = http,
        )

    private suspend fun <T> exchange(
        method: String,
        path: String,
        body: String?,
        serializer: KSerializer<T>,
        timeoutSeconds: Long,
    ): ApiResponse<T> {
        val requestBody = when {
            body != null -> body.toRequestBody(JSON)
            // OkHttp requires a body object for these verbs; zero bytes is not a JSON body.
            method == "POST" || method == "PUT" -> EMPTY_BODY
            else -> null
        }
        return exchangeBody(
            method = method,
            path = path,
            requestBody = requestBody,
            serializer = serializer,
            timeoutSeconds = timeoutSeconds,
        )
    }

    private suspend fun <T> exchangeBody(
        method: String,
        path: String,
        requestBody: okhttp3.RequestBody?,
        serializer: KSerializer<T>,
        timeoutSeconds: Long,
    ): ApiResponse<T> {
        require(timeoutSeconds > 0) { "A request timeout must be positive" }
        coroutineContext.ensureActive()
        val token = accessToken.currentAccessToken().trim()
        if (token.isEmpty()) throw ApiRequestException(AppError.Unauthenticated)
        val request = Request.Builder()
            .url(resolve(path))
            .header("Authorization", "Bearer $token")
            .header("X-Request-ID", UUID.randomUUID().toString())
            .header("Accept", "application/json")
            .method(method, requestBody)
            .build()
        val client = http.newBuilder()
            .callTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .connectTimeout(timeoutSeconds.coerceAtMost(15), TimeUnit.SECONDS)
            .readTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .writeTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .followRedirects(false)
            .retryOnConnectionFailure(false)
            .build()
        var response = client.executeForPayload(request)
        if (response.status == 401) {
            val refreshed = accessToken.refreshAfterUnauthorized(token)?.trim()
            if (!refreshed.isNullOrEmpty()) {
                val retry = request.newBuilder()
                    .header("Authorization", "Bearer $refreshed")
                    .header("X-Request-ID", UUID.randomUUID().toString())
                    .build()
                response = client.executeForPayload(retry)
            }
        }
        if (response.status == 401) {
            throw ApiRequestException(AppError.Unauthenticated)
        }
        val envelope = try {
            KelinJson.api.decodeFromString(ApiEnvelopeDto.serializer(serializer), response.body)
        } catch (_: SerializationException) {
            throw ApiRequestException(AppError.Decoding)
        }
        envelope.error?.let {
            val error = ApiErrorMapper.map(it, envelope.requestId)
            val retryAfter = if (error == AppError.IdempotencyInProgress) {
                ((it.details as? JsonObject)?.get("retry_after_ms") as? JsonPrimitive)
                    ?.takeUnless { value -> value.isString }?.longOrNull?.takeIf { ms -> ms in 0..30_000 }
            } else null
            throw ApiRequestException(error, retryAfter)
        }
        if (!envelope.ok || response.status !in 200..299) {
            throw ApiRequestException(AppError.Unknown(envelope.requestId))
        }
        val data = envelope.data ?: throw ApiRequestException(AppError.Decoding)
        return ApiResponse(data, envelope.requestId, envelope.serverTime)
    }

    private fun resolve(path: String): String {
        require(path.startsWith("/") && !path.startsWith("//")) { "Expected an API-relative path" }
        require(baseUrl.rawUserInfo == null && baseUrl.rawQuery == null && baseUrl.rawFragment == null) {
            "Expected an API base URL without credentials, query, or fragment"
        }
        val base = baseUrl.toString().trimEnd('/')
        return "$base/api/v1$path"
    }

    private companion object {
        val JSON = "application/json; charset=utf-8".toMediaType()
        val EMPTY_BODY = ByteArray(0).toRequestBody()
    }
}

internal data class HttpPayload(val status: Int, val body: String) {
    override fun toString(): String = "HttpPayload(status=$status)"
}

internal suspend fun OkHttpClient.executeForPayload(request: Request): HttpPayload = try {
    coroutineContext.ensureActive()
    newCall(request).awaitPayload()
} catch (_: InterruptedIOException) {
    throw ApiRequestException(AppError.TimedOut)
} catch (_: IOException) {
    throw ApiRequestException(AppError.NetworkUnavailable)
}

private suspend fun Call.awaitPayload(): HttpPayload = suspendCancellableCoroutine { continuation ->
    continuation.invokeOnCancellation { cancel() }
    enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) {
            continuation.resumeWithException(e)
        }

        override fun onResponse(call: Call, response: Response) {
            val payload = try {
                response.use { HttpPayload(it.code, it.body?.string().orEmpty()) }
            } catch (e: IOException) {
                continuation.resumeWithException(e)
                return
            }
            continuation.resume(payload)
        }
    })
}
