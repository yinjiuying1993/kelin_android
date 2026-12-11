package com.kelin.app.domain.rules

import com.kelin.app.core.error.AppError
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.core.error.RoomErrorCopy
import com.kelin.app.domain.model.BootstrapSnapshot
import com.kelin.app.domain.model.Spirit

/**
 * Craft / ask stay closed until the session snapshot has a spirit (A3X-T03).
 * A missing spirit is not an empty skill or question list.
 */
enum class V3GatedListState {
    SPIRIT_REQUIRED,
    EMPTY,
    CONTENT,
    FAILED,
}

enum class V3GateSurface {
    CRAFT,
    ASK,
}

class V3SpiritRequired : Exception() {
    val appError: AppError = AppError.NotFound
}

object V3SpiritGateCopy {
    val craftBlocked = ErrorCopy(
        title = "还传不了艺",
        message = RoomErrorCopy.emptyNoSpirit.message,
        recoveryActionTitle = RoomErrorCopy.emptyNoSpirit.recoveryActionTitle,
    )

    val askBlocked = ErrorCopy(
        title = "还问不了艺",
        message = RoomErrorCopy.emptyNoSpirit.message,
        recoveryActionTitle = RoomErrorCopy.emptyNoSpirit.recoveryActionTitle,
    )

    fun blocked(surface: V3GateSurface): ErrorCopy = when (surface) {
        V3GateSurface.CRAFT -> craftBlocked
        V3GateSurface.ASK -> askBlocked
    }
}

object V3SpiritGateRules {
    fun hasSpirit(snapshot: BootstrapSnapshot?): Boolean = snapshot?.spirit != null

    /** Call before any craft or ask request. No spirit means the request is not sent. */
    fun requireSpirit(snapshot: BootstrapSnapshot?): Spirit =
        snapshot?.spirit ?: throw V3SpiritRequired()

    /**
     * [itemCount] is ignored when there is no spirit, so a sample list cannot look loaded.
     * [fetchError] is kept only after a spirit exists. NOT_FOUND without a spirit stays blocked.
     */
    fun listLoadState(
        hasSpirit: Boolean,
        itemCount: Int?,
        fetchError: AppError?,
    ): V3GatedListState {
        if (!hasSpirit) {
            return V3GatedListState.SPIRIT_REQUIRED
        }
        if (fetchError != null) {
            return V3GatedListState.FAILED
        }
        if (itemCount == null) {
            return V3GatedListState.CONTENT
        }
        return if (itemCount == 0) V3GatedListState.EMPTY else V3GatedListState.CONTENT
    }
}
