package com.kelin.app.feature.wizard

import com.kelin.app.domain.model.WizardKind
import java.util.UUID

fun interface WizardDetailLoader {
    suspend fun load(kind: WizardKind, id: UUID)
}

/**
 * Local reading lists (A5X-T04).
 * A list shows one kind. Opening a reading uses that id once and does not try another.
 */
class WizardReadingShelf(
    private val loader: WizardDetailLoader,
) {
    private val items = mutableListOf<Pair<WizardKind, UUID>>()

    fun remember(kind: WizardKind, id: UUID) {
        items.removeAll { it.second == id }
        items.add(0, kind to id)
    }

    fun ids(kind: WizardKind): List<UUID> = items.filter { it.first == kind }.map { it.second }

    suspend fun open(kind: WizardKind, id: UUID) {
        loader.load(kind, id)
    }
}
