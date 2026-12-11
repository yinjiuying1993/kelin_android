package com.kelin.app.data.network.mapper

import com.kelin.app.core.error.AppError
import com.kelin.app.core.error.QuotaKind
import com.kelin.app.data.network.dto.ApiErrorDto
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.time.Instant

/**
 * Wire `error.code` → [AppError]. English `error.message` is never forwarded.
 * Codes without their own case stay [AppError.Unknown] so the raw code is not shown.
 */
object ApiErrorMapper {
    fun map(error: ApiErrorDto, requestId: String): AppError =
        map(code = error.code, details = error.details, requestId = requestId)

    fun map(code: String, details: JsonElement?, requestId: String): AppError {
        val field = detail(details, "field")
        return when (code) {
            "UNAUTHENTICATED" -> AppError.Unauthenticated
            "INVALID_INPUT", "DOMAIN_INVALID" -> AppError.InvalidInput(field)
            "ASK_CLOSED" -> AppError.AskClosed
            "INVALID_CURSOR" -> AppError.InvalidCursor
            "NOT_FOUND", "NOT_VISIT_HOST" -> AppError.NotFound
            "IDEMPOTENCY_IN_PROGRESS" -> AppError.IdempotencyInProgress
            "SELF_FRIEND_NOT_ALLOWED" -> AppError.SelfFriendNotAllowed
            "ACCOUNT_DELETE_PENDING" -> AppError.AccountDeletePending
            "SPIRIT_NOT_LOST" -> AppError.SpiritNotLost
            "SPIRIT_NOT_AWAY" -> AppError.SpiritNotAway
            "RECALL_SOURCE_INVALID" -> AppError.RecallSourceInvalid
            "IDEMPOTENCY_CONFLICT" -> AppError.IdempotencyConflict
            "CARD_TEXT_REJECTED" -> AppError.CardTextRejected
            "CARD_VOICE_REJECTED" -> AppError.CardVoiceRejected
            "CARD_IMAGE_REJECTED" -> AppError.CardImageRejected
            "VISIT_CARD_CLOSED" -> AppError.VisitCardClosed
            "CONFLICT",
            "MEMORY_NOT_ACTIVE",
            "PROMISE_NOT_ACTIVE",
            "UPLOAD_NOT_READY",
            "ONBOARDING_INCOMPLETE",
            "ONBOARDING_ALREADY_COMPLETED",
            -> AppError.Conflict
            "UPLOAD_EXPIRED", "PROVIDER_TIMEOUT" -> AppError.TimedOut
            "RATE_LIMITED" -> AppError.RateLimited
            "QUOTA_EXCEEDED" -> quota(details, requestId)
            "ASR_EMPTY_RESULT" -> AppError.AsrEmptyResult
            "MODEL_UNAVAILABLE" -> AppError.ModelUnavailable
            "DEPENDENCY_UNAVAILABLE" -> AppError.NetworkUnavailable
            "MODERATION_REJECTED" -> AppError.ModerationRejected
            "CHART_FAILED" -> AppError.ChartFailed
            "CAST_FAILED" -> AppError.CastFailed
            "DRAW_FAILED" -> AppError.DrawFailed
            else -> AppError.Unknown(requestId)
        }
    }

    private fun quota(details: JsonElement?, requestId: String): AppError {
        val kind = detail(details, "quota")?.let(QuotaKind::fromWire)
            ?: return AppError.Unknown(requestId)
        val resetAt = detail(details, "reset_at")?.let { raw ->
            runCatching { Instant.parse(raw) }.getOrNull()
        }
        return AppError.QuotaExceeded(kind, resetAt)
    }

    private fun detail(details: JsonElement?, key: String): String? {
        val obj = details as? JsonObject ?: return null
        val primitive = obj[key] as? JsonPrimitive ?: return null
        if (!primitive.isString) return null
        return primitive.contentOrNull?.takeIf { it.isNotBlank() }
    }
}
