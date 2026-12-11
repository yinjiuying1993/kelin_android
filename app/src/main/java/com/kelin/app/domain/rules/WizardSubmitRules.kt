package com.kelin.app.domain.rules

import com.kelin.app.core.error.AppError

/** Waiting-page failures. A result is a different phase, not a field on the failure. */
object WizardSubmitRules {
    const val WRITING: String = "正在写"
    const val RETRY_AFTER_MS: Long = 500

    fun waitingLine(error: AppError?): String = when (error) {
        null -> WRITING
        AppError.ChartFailed, AppError.CastFailed -> "这次没排出来"
        AppError.DrawFailed -> "这次没抽出来"
        AppError.ModerationRejected -> "这句话不能发"
        AppError.Unauthenticated -> "身份已失效，请重新进入。"
        AppError.IdempotencyConflict, AppError.NotFound, is AppError.InvalidInput -> ""
        else -> "连不上，再试一次"
    }

    /** Same client id and same body. A new reading, a new question, or another kind needs a new id. */
    fun replaysSameClientId(error: AppError): Boolean = when (error) {
        AppError.ChartFailed,
        AppError.CastFailed,
        AppError.DrawFailed,
        AppError.IdempotencyInProgress,
        AppError.RateLimited,
        AppError.NetworkUnavailable,
        AppError.TimedOut,
        AppError.Decoding,
        is AppError.Unknown,
        -> true
        else -> false
    }

    fun showsRetry(error: AppError): Boolean = error == AppError.Unauthenticated || replaysSameClientId(error)

    fun clearsClientId(error: AppError): Boolean = when (error) {
        AppError.IdempotencyConflict,
        AppError.NotFound,
        is AppError.InvalidInput,
        -> true
        else -> false
    }
}
