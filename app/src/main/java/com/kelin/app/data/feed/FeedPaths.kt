package com.kelin.app.data.feed

import com.kelin.app.data.network.dto.FeedCreateRequestDto
import com.kelin.app.data.network.dto.FeedKindDto
import com.kelin.app.data.network.dto.PromiseActionRequestDto
import com.kelin.app.data.network.dto.PromisePatchRequestDto
import com.kelin.app.domain.model.FeedKind
import com.kelin.app.domain.model.FeedPayload
import com.kelin.app.domain.rules.FeedSubmissionRules
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.util.UUID

/** Path + body builders for POST /feed (A7-T01). */
object FeedPaths {
    const val CREATE_PATH: String = "/feed"

    fun createBody(
        clientId: UUID,
        payload: FeedPayload,
    ): FeedCreateRequestDto =
        FeedCreateRequestDto(
            clientId = clientId.toString(),
            kind = kindDto(FeedSubmissionRules.kindOf(payload)),
            payload = payloadJson(payload),
        )

    fun kindDto(kind: FeedKind): FeedKindDto = when (kind) {
        FeedKind.FOOD -> FeedKindDto.FOOD
        FeedKind.KNOWLEDGE -> FeedKindDto.KNOWLEDGE
        FeedKind.EMOTION -> FeedKindDto.EMOTION
        FeedKind.PROMISE -> FeedKindDto.PROMISE
    }

    fun payloadJson(payload: FeedPayload): JsonObject = when (payload) {
        FeedPayload.Food -> JsonObject(emptyMap())
        is FeedPayload.Knowledge -> JsonObject(
            mapOf("text" to JsonPrimitive(payload.text)),
        )
        is FeedPayload.Emotion -> {
            val map = linkedMapOf(
                "emotion" to JsonPrimitive(FeedSubmissionRules.emotionWire(payload.kind)),
            )
            if (payload.note == null) {
                map["note"] = JsonNull
            } else {
                map["note"] = JsonPrimitive(payload.note)
            }
            JsonObject(map)
        }
        is FeedPayload.Promise -> JsonObject(
            mapOf(
                "text" to JsonPrimitive(payload.text),
                "remind_at" to JsonPrimitive(payload.remindAt),
            ),
        )
    }

    fun patchPath(feedId: UUID): String = "/feeds/$feedId"

    fun completePath(feedId: UUID): String = "/feeds/$feedId/complete"

    fun cancelPath(feedId: UUID): String = "/feeds/$feedId/cancel"

    fun patchBody(
        clientId: UUID,
        expectedVersion: Int,
        text: String,
        remindAt: String,
    ): PromisePatchRequestDto =
        PromisePatchRequestDto(
            clientId = clientId.toString(),
            expectedVersion = expectedVersion,
            text = text,
            remindAt = remindAt,
        )

    fun actionBody(
        clientId: UUID,
        expectedVersion: Int,
    ): PromiseActionRequestDto =
        PromiseActionRequestDto(
            clientId = clientId.toString(),
            expectedVersion = expectedVersion,
        )
}
