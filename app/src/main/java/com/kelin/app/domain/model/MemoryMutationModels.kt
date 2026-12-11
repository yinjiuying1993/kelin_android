package com.kelin.app.domain.model

import java.util.UUID

enum class MemoryConfirm {
    CORRECT,
    SEAL,
    DELETE,
    CLEAR_ALL,
}

enum class MemoryRemovalAction {
    SEAL,
    DELETE,
}

data class MemoryMutation(
    val resourceType: String,
    val resourceId: UUID,
    val resourceStatus: String?,
    val patch: SessionPatch,
)

sealed class MemoryMutationError : Exception() {
    data object InvalidInput : MemoryMutationError()
    data object OfflineClearBlocked : MemoryMutationError()
    data object Conflict : MemoryMutationError()
    data object NotFound : MemoryMutationError()
    data object NetworkUnavailable : MemoryMutationError()
    data object InvalidCursor : MemoryMutationError()
    data object Unknown : MemoryMutationError()
}

/** Memory list surface states (A5-T05). Offline overlays cached rows; not a fifth filter. */
sealed class MemoryListUiState {
    data object Loading : MemoryListUiState()

    data class Empty(
        val copy: com.kelin.app.core.error.ErrorCopy,
    ) : MemoryListUiState()

    data class FilterEmpty(
        val copy: com.kelin.app.core.error.ErrorCopy,
    ) : MemoryListUiState()

    data class Ready(
        val isRefreshing: Boolean = false,
        val offlineCopy: com.kelin.app.core.error.ErrorCopy? = null,
        val loadErrorCopy: com.kelin.app.core.error.ErrorCopy? = null,
        val mutationErrorCopy: com.kelin.app.core.error.ErrorCopy? = null,
    ) : MemoryListUiState()

    data class Error(
        val copy: com.kelin.app.core.error.ErrorCopy,
    ) : MemoryListUiState()
}
