package com.kelin.app.domain.model

/**
 * A7-T04 recall mutation result.
 * Separate from feed food — lost must not reuse POST /feed.
 */
data class RecallMutation(
    val resource: RecallResource,
    val patch: SessionPatch,
)

sealed class RecallMutationError : Exception() {
    data object InvalidInput : RecallMutationError()
    data object NotAllowed : RecallMutationError()
    data object NotLost : RecallMutationError()
    data object SpiritNotAway : RecallMutationError()
    data object RateLimited : RecallMutationError()
    data object OfflineBlocked : RecallMutationError()
    data object Conflict : RecallMutationError()
    data object NetworkUnavailable : RecallMutationError()
    data object Unknown : RecallMutationError()
}
