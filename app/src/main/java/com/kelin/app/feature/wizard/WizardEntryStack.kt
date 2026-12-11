package com.kelin.app.feature.wizard

import com.kelin.app.domain.model.WizardKind
import java.util.ArrayDeque
import java.util.UUID

enum class WizardPlace {
    FORM,
    WAITING,
    RESULT,
}

/**
 * One entry's back stack (A5X-T12).
 * Success replaces the waiting page. Leaving the waiting page does not keep a reading.
 */
class WizardEntryStack(
    private val kind: WizardKind,
    private val shelf: WizardReadingShelf,
) {
    private val places = ArrayDeque<WizardPlace>()

    var readingId: UUID? = null
        private set

    var dismissed: Boolean = false
        private set

    val top: WizardPlace
        get() = places.last()

    val path: List<WizardPlace>
        get() = places.toList()

    val allowsBack: Boolean
        get() = top != WizardPlace.WAITING && places.size > 1

    init {
        places.add(WizardPlace.FORM)
    }

    fun start() {
        if (top != WizardPlace.FORM) return
        places.add(WizardPlace.WAITING)
    }

    fun succeed(id: UUID) {
        if (top != WizardPlace.WAITING) return
        places.removeLast()
        readingId = id
        shelf.remember(kind, id)
        places.add(WizardPlace.RESULT)
    }

    fun abandon() {
        if (top != WizardPlace.WAITING) return
        places.removeLast()
        readingId = null
    }

    fun conflict() {
        if (top != WizardPlace.WAITING) return
        places.removeLast()
        readingId = null
    }

    fun notFound(hub: WizardHub) {
        if (top != WizardPlace.WAITING) return
        places.removeLast()
        readingId = null
        dismissed = true
        hub.noteWriteNotFound()
    }

    fun openRecord(id: UUID) {
        if (top != WizardPlace.FORM) return
        readingId = id
        places.add(WizardPlace.RESULT)
    }

    fun back() {
        if (!allowsBack) return
        places.removeLast()
        if (top == WizardPlace.FORM) readingId = null
    }
}
