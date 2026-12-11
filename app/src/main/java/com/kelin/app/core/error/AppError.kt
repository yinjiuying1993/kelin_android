package com.kelin.app.core.error

import java.time.Instant

enum class PermissionKind {
    MICROPHONE,
    PHOTO_LIBRARY,
    LOCATION,
    NOTIFICATIONS,
}

enum class QuotaKind {
    CHAT,
    ASR,
    TTS,
    SEARCH,
    VISIT,
    ;

    companion object {
        fun fromWire(value: String): QuotaKind? =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) }
    }
}

/**
 * Client error after a wire code is recognized.
 * User-facing text lives in [ErrorCopy], not on this type.
 */
sealed class AppError {
    data object Unauthenticated : AppError()
    data object NetworkUnavailable : AppError()
    data object TimedOut : AppError()
    data class InvalidInput(val field: String?) : AppError()
    data object AskClosed : AppError()
    data object InvalidCursor : AppError()
    data class PermissionDenied(val kind: PermissionKind) : AppError()
    data object RateLimited : AppError()
    data class QuotaExceeded(val kind: QuotaKind, val resetAt: Instant?) : AppError()
    data object AsrEmptyResult : AppError()
    data object ModelUnavailable : AppError()
    data object ModerationRejected : AppError()
    data object ChartFailed : AppError()
    data object CastFailed : AppError()
    data object DrawFailed : AppError()
    data object NotFound : AppError()
    data object Conflict : AppError()
    data object SelfFriendNotAllowed : AppError()
    data object AccountDeletePending : AppError()
    data object SpiritNotLost : AppError()
    data object SpiritNotAway : AppError()
    data object RecallSourceInvalid : AppError()
    data object IdempotencyConflict : AppError()
    data object IdempotencyInProgress : AppError()
    data object CardTextRejected : AppError()
    data object CardVoiceRejected : AppError()
    data object CardImageRejected : AppError()
    data object VisitCardClosed : AppError()
    data object Decoding : AppError()
    data object Cancelled : AppError()
    data class Unknown(val requestId: String) : AppError()
}

/** Request failure shared by services; wire messages and payloads stay out of the exception. */
class ApiRequestException(val error: AppError, val retryAfterMillis: Long? = null) : Exception()
