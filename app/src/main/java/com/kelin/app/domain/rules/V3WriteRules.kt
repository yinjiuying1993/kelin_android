package com.kelin.app.domain.rules

import com.kelin.app.core.error.AppError

/**
 * V3 writes keep the same client_id across retryable failures (A3X-T02).
 * A new id is not minted while the previous attempt can still land.
 */
object V3WriteRules {
    fun shouldRetryWithSameClientId(error: AppError, retryable: Boolean): Boolean =
        error is AppError.IdempotencyInProgress && retryable

    fun keepsClientId(error: AppError): Boolean = when (error) {
        AppError.NetworkUnavailable,
        AppError.TimedOut,
        AppError.RateLimited,
        AppError.IdempotencyInProgress,
        -> true
        else -> false
    }
}
