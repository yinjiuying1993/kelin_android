package com.kelin.app.domain.rules

import com.kelin.app.core.error.MemoryErrorCopy
import com.kelin.app.domain.model.MemoryFilter
import com.kelin.app.domain.model.MemoryListUiState
import com.kelin.app.domain.model.MemoryMutationError
import com.kelin.app.domain.model.MemoryPublic

/** Derive memory list UI state from filter / load / connectivity (A5-T05). */
object MemoryHostStateRules {
    fun resolve(
        filter: MemoryFilter,
        items: List<MemoryPublic>,
        isLoading: Boolean,
        isOffline: Boolean,
        loadError: MemoryMutationError?,
        mutationError: MemoryMutationError?,
        spiritName: String,
        hasLoadedOnce: Boolean,
    ): MemoryListUiState {
        val mutationCopy = mutationError?.let(MemoryErrorCopy::mutation)
        val loadCopy = loadError?.let(MemoryErrorCopy::load)
        val offlineCopy = if (isOffline) MemoryErrorCopy.offline else null

        if (isLoading && !hasLoadedOnce && items.isEmpty()) {
            return MemoryListUiState.Loading
        }

        if (items.isEmpty() && loadError != null) {
            return MemoryListUiState.Error(copy = requireNotNull(loadCopy))
        }

        if (isEmptyAll(filter, items, loadError, isLoading)) {
            return MemoryListUiState.Empty(
                copy = MemoryErrorCopy.empty(spiritName),
            )
        }

        if (hasNoFilterMatches(filter, items, loadError, isLoading)) {
            return MemoryListUiState.FilterEmpty(copy = MemoryErrorCopy.noFilterMatches)
        }

        return MemoryListUiState.Ready(
            isRefreshing = isLoading,
            offlineCopy = offlineCopy,
            loadErrorCopy = loadCopy,
            mutationErrorCopy = mutationCopy,
        )
    }

    fun isEmptyAll(
        filter: MemoryFilter,
        items: List<MemoryPublic>,
        loadError: MemoryMutationError?,
        isLoading: Boolean,
    ): Boolean =
        filter == MemoryFilter.ALL &&
            items.isEmpty() &&
            loadError == null &&
            !isLoading

    fun hasNoFilterMatches(
        filter: MemoryFilter,
        items: List<MemoryPublic>,
        loadError: MemoryMutationError?,
        isLoading: Boolean,
    ): Boolean =
        filter != MemoryFilter.ALL &&
            items.isEmpty() &&
            loadError == null &&
            !isLoading
}
