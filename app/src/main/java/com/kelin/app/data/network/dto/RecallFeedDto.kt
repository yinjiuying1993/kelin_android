package com.kelin.app.data.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
enum class RecallMethodDto {
    @SerialName("food")
    FOOD,
}

@Serializable
data class RecallRequestDto(
    @SerialName("client_id") val clientId: String,
    val method: RecallMethodDto = RecallMethodDto.FOOD,
)

@Serializable
data class RecallResourceDto(
    val type: String,
    val id: String,
    val version: Int,
    val method: RecallMethodDto,
)

@Serializable
enum class FeedKindDto {
    @SerialName("food")
    FOOD,

    @SerialName("knowledge")
    KNOWLEDGE,

    @SerialName("emotion")
    EMOTION,

    @SerialName("promise")
    PROMISE,
}

@Serializable
enum class FeedResourceStatusDto {
    @SerialName("accepted")
    ACCEPTED,

    @SerialName("cancelled")
    CANCELLED,
}

@Serializable
data class PromisePatchRequestDto(
    @SerialName("client_id") val clientId: String,
    @SerialName("expected_version") val expectedVersion: Int,
    val text: String,
    @SerialName("remind_at") val remindAt: String,
)

@Serializable
data class PromiseActionRequestDto(
    @SerialName("client_id") val clientId: String,
    @SerialName("expected_version") val expectedVersion: Int,
)

@Serializable
enum class PromiseStatusDto {
    @SerialName("active")
    ACTIVE,

    @SerialName("completed")
    COMPLETED,

    @SerialName("cancelled")
    CANCELLED,
}

@Serializable
data class FeedCreateRequestDto(
    @SerialName("client_id") val clientId: String,
    val kind: FeedKindDto,
    val payload: JsonObject = JsonObject(emptyMap()),
)

@Serializable
data class FeedResourceDto(
    val type: String,
    val id: String,
    val version: Int,
    val kind: FeedKindDto,
    val status: FeedResourceStatusDto,
    @SerialName("promise_status") val promiseStatus: PromiseStatusDto? = null,
)

@Serializable
data class QuotaUsageDto(
    val capability: String,
    val used: Int,
    val limit: Int,
    @SerialName("reset_at") val resetAt: String,
)
