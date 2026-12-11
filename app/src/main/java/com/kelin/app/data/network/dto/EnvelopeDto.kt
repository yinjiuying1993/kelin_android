package com.kelin.app.data.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class ApiEnvelopeDto<T>(
    val ok: Boolean,
    val data: T? = null,
    val error: ApiErrorDto? = null,
    @SerialName("request_id") val requestId: String,
    @SerialName("server_time") val serverTime: String,
)

@Serializable
data class ApiErrorDto(
    val code: String,
    val message: String,
    val retryable: Boolean = false,
    val details: JsonElement? = null,
)
