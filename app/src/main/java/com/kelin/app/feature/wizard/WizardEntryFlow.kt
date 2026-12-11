package com.kelin.app.feature.wizard

import com.kelin.app.core.error.AppError
import com.kelin.app.data.wizard.WizardService
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.model.WizardPhase
import com.kelin.app.domain.model.WizardReadingListItem
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

/**
 * One entry from the hub through a result (A5X-T25).
 * A missing spirit closes the form. The birth fields are not sent again.
 * The list for this entry loads only while the form is open (A5X-T27).
 * A finished write displays the POST response; returning to the form refreshes the list.
 */
class WizardEntryFlow(
    private val service: WizardService,
    val hub: WizardHub,
    val birth: WizardBirthForm,
    val divination: WizardDivinationForm,
    val tarot: WizardTarotForm,
    private val kind: WizardKind,
    private val onSpiritMissing: () -> Unit = {},
) {
    private val writes = Mutex()
    private val submitter = WizardServiceSubmitter(service, { birth }, { divination }, { tarot })
    val submit = WizardSubmitModel(kind, submitter)

    internal fun useJournal(journal: WizardJournal?) {
        submitter.journal = journal
    }

    internal suspend fun restoreSubmission() = writes.withLock {
        val saved = submitter.restore(kind)
        if (saved == null) submit.clearCancelledAttemptWithoutRecord()
        else submit.restore(UUID.fromString(saved.first.clientId), saved.first.rejected, saved.second)
    }

    internal suspend fun stopRetrying() = writes.withLock {
        if (!submit.showsRetry) return@withLock
        submitter.discardPending()
        submit.abandon()
    }

    val detail = WizardDetailModel(service)

    val history = WizardHistoryModel(service, kind)

    var presented: WizardPresentedResult = WizardPresentedResult(emptyList())
        private set

    fun open(hasSpirit: Boolean): Boolean = hub.open(kind, hasSpirit)

    suspend fun loadHistory() {
        if (hub.route != kind) return
        history.refresh()
    }

    suspend fun send() = writes.withLock {
        if (hub.route != kind) return@withLock
        submit.submitDraft(draftKey())
        publishWrite()
    }

    suspend fun retry() = writes.withLock {
        if (hub.route != kind) return@withLock
        submit.retry()
        publishWrite()
    }

    suspend fun openRecord(item: WizardReadingListItem) {
        if (hub.route != kind || item.kind != kind) return
        detail.openListed(item)
        presented = WizardResultPresenter.present(detail)
    }

    private suspend fun publishWrite() {
        currentCoroutineContext().ensureActive()
        if (hub.route != kind) return
        val id = submit.readingId
        if (submit.phase == WizardPhase.RESULT && id != null) {
            presented = submitter.presented
            return
        }
        if (submit.failure == AppError.NotFound) {
            hub.noteWriteNotFound()
            onSpiritMissing()
        }
        presented = WizardPresentedResult(emptyList())
    }

    private fun draftKey(): String? = when (kind) {
        WizardKind.PEACH, WizardKind.ZIWEI -> birth.draftKey()
        WizardKind.DIVINATION -> divination.draftKey()
        WizardKind.TAROT -> tarot.draftKey()
    }
}
