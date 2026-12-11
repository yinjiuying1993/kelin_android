package com.kelin.app.feature.wizard

import com.kelin.app.core.error.AppError
import com.kelin.app.data.wizard.WizardService
import com.kelin.app.domain.model.WizardDivinationReading
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.model.WizardPeachReading
import com.kelin.app.domain.model.WizardReadingListItem
import com.kelin.app.domain.model.WizardRequestException
import com.kelin.app.domain.model.WizardTarotReading
import com.kelin.app.domain.model.WizardZiweiReading
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.util.UUID

/**
 * Opens one reading (A5X-T21).
 * The list item's kind picks the page. A missing id is not replaced with another reading.
 */
class WizardDetailModel(
    private val service: WizardService,
) {
    private var generation = 0

    var kind: WizardKind? = null
        private set

    var peach: WizardPeachReading? = null
        private set

    var ziwei: WizardZiweiReading? = null
        private set

    var divination: WizardDivinationReading? = null
        private set

    var tarot: WizardTarotReading? = null
        private set

    var loadError: AppError? = null
        private set

    suspend fun openListed(item: WizardReadingListItem) {
        open(item.kind, item.id)
    }

    suspend fun open(kind: WizardKind, id: UUID) {
        val request = ++generation
        this.kind = kind
        clearReadings()
        loadError = null
        try {
            when (kind) {
                WizardKind.PEACH -> read(request, { service.peachDetail(id) }) { peach = it }
                WizardKind.ZIWEI -> read(request, { service.ziweiDetail(id) }) { ziwei = it }
                WizardKind.DIVINATION -> read(request, { service.divinationDetail(id) }) { divination = it }
                WizardKind.TAROT -> read(request, { service.tarotDetail(id) }) { tarot = it }
            }
        } catch (error: WizardRequestException) {
            currentCoroutineContext().ensureActive()
            if (request == generation) loadError = error.error
        }
    }

    private suspend fun <T> read(request: Int, load: suspend () -> T, publish: (T) -> Unit) {
        val reading = load()
        currentCoroutineContext().ensureActive()
        if (request == generation) publish(reading)
    }

    private fun clearReadings() {
        peach = null
        ziwei = null
        divination = null
        tarot = null
    }
}
