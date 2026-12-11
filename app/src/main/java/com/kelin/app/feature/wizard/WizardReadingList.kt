package com.kelin.app.feature.wizard

import com.kelin.app.core.error.AppError
import com.kelin.app.domain.model.WizardKind

/**
 * One kind's list cursor (A5X-T17).
 * A bad cursor is dropped and the first page is loaded once. A second failure stays on that error.
 */
class WizardReadingList(
    val kind: WizardKind,
) {
    var cursor: String? = null
        private set

    var loadError: AppError? = null
        private set

    private var didRetryInvalidCursor: Boolean = false

    fun replaceCursor(next: String?) {
        cursor = next
        loadError = null
    }

    fun onKindChanged() {
        cursor = null
        loadError = null
        didRetryInvalidCursor = false
    }

    /** @return true when the caller should load the first page again. */
    fun onInvalidCursor(): Boolean {
        cursor = null
        if (!didRetryInvalidCursor) {
            didRetryInvalidCursor = true
            loadError = null
            return true
        }
        loadError = AppError.InvalidCursor
        return false
    }
}
