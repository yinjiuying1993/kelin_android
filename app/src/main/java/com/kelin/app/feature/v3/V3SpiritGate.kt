package com.kelin.app.feature.v3

import com.kelin.app.core.error.AppError
import com.kelin.app.core.session.SessionSnapshotReader
import com.kelin.app.domain.model.Spirit
import com.kelin.app.domain.rules.V3GatedListState
import com.kelin.app.domain.rules.V3SpiritGateRules

/**
 * Session-level craft/ask gate. Features read the snapshot and do not write it.
 */
class V3SpiritGate(
    private val session: SessionSnapshotReader,
) {
    val hasSpirit: Boolean
        get() = V3SpiritGateRules.hasSpirit(session.snapshot)

    fun <T> run(request: (Spirit) -> T): T {
        val spirit = V3SpiritGateRules.requireSpirit(session.snapshot)
        return request(spirit)
    }

    fun listState(itemCount: Int?, fetchError: AppError?): V3GatedListState =
        V3SpiritGateRules.listLoadState(hasSpirit, itemCount, fetchError)
}
