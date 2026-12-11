package com.kelin.app.domain.model

import kotlinx.serialization.Serializable
import java.util.UUID

/** V1 feed kinds. sight is not public. Promise lifecycle is A7-T02. */
enum class FeedKind {
    FOOD,
    KNOWLEDGE,
    EMOTION,
    PROMISE,
}

enum class FeedResourceStatus {
    ACCEPTED,
    CANCELLED,
}

enum class PromiseStatus {
    ACTIVE,
    COMPLETED,
    CANCELLED,
}

enum class RecallMethod {
    FOOD,
}

/** Emotion feed enum. Wire values match OpenAPI / iOS handoff. */
enum class FeedEmotionKind {
    CALM,
    HAPPY,
    TIRED,
    ANXIOUS,
    ANGRY,
}

/**
 * Typed feed create payload. Feature must not invent raw JSON dictionaries.
 * Sight is intentionally absent (A7-T01).
 */
sealed class FeedPayload {
    data object Food : FeedPayload()

    data class Knowledge(
        val text: String,
    ) : FeedPayload()

    data class Emotion(
        val kind: FeedEmotionKind,
        val note: String?,
    ) : FeedPayload()

    /** Create-only promise payload (A7-T02). */
    data class Promise(
        val text: String,
        val remindAt: String,
    ) : FeedPayload()
}

data class FeedResource(
    val id: UUID,
    val version: Int,
    val kind: FeedKind,
    val status: FeedResourceStatus,
    val promiseStatus: PromiseStatus?,
)

data class RecallResource(
    val id: UUID,
    val version: Int,
    val method: RecallMethod,
)

@Serializable
data class QuotaUsage(
    val capability: String,
    val used: Int,
    val limit: Int,
    val resetAt: String,
)

/** Read-only quota chip for feed / TTS surfaces (A7-T01). */
data class QuotaChipModel(
    val capability: String,
    val used: Int,
    val limit: Int,
    val resetAt: String,
    val text: String,
    val isExhausted: Boolean,
)

data class FeedMutation(
    val resource: FeedResource,
    val patch: SessionPatch,
)

sealed class FeedMutationError : Exception() {
    data object InvalidInput : FeedMutationError()
    data object NotAllowed : FeedMutationError()
    data object QuotaExhausted : FeedMutationError()
    data object OfflineBlocked : FeedMutationError()
    data object Conflict : FeedMutationError()
    data object NetworkUnavailable : FeedMutationError()
    data object Unknown : FeedMutationError()
}
