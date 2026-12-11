package com.kelin.app.feature.wizard

import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.dto.WizardBirthRequestDto
import com.kelin.app.data.network.dto.WizardCalendarDto
import com.kelin.app.data.network.dto.WizardDivinationRequestDto
import com.kelin.app.data.network.dto.WizardGenderDto
import com.kelin.app.data.network.dto.WizardTarotRequestDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.wizard.LiveWizardService
import com.kelin.app.data.wizard.WizardPendingRequest
import com.kelin.app.data.wizard.WizardPendingStore
import com.kelin.app.data.wizard.WizardService
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.model.WizardRequestException
import com.kelin.app.domain.model.WizardSubmitter
import com.kelin.app.domain.rules.WizardCalendar
import com.kelin.app.domain.rules.WizardFormRules
import com.kelin.app.domain.rules.WizardGender
import com.kelin.app.domain.rules.WizardSubmitRules
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.IOException
import java.util.UUID

/**
 * Freezes the confirmed form before the first send. Retries never read mutable form fields.
 */
class WizardServiceSubmitter(
    private val service: WizardService,
    private val birth: () -> WizardBirthForm,
    private val divination: () -> WizardDivinationForm,
    private val tarot: () -> WizardTarotForm,
) : WizardSubmitter {
    internal var journal: WizardJournal? = null
    private var prepared: WizardPendingRequest? = null
    internal var presented = WizardPresentedResult(emptyList())
        private set

    internal suspend fun restore(kind: WizardKind): Pair<WizardPendingRequest, String?>? = disk {
        val saved = journal?.load(kind) ?: prepared?.takeIf { it.kind == kind && journal == null }
        val restored = try {
            saved?.let { record ->
                UUID.fromString(record.clientId)
                require(json.parseToJsonElement(record.body).jsonObject["client_id"]?.jsonPrimitive?.content == record.clientId)
                record to if (record.rejected) rejectedDraftKey(record) else null
            }
        } catch (_: IllegalArgumentException) {
            throw IOException("Unreadable wizard request")
        } catch (_: IllegalStateException) {
            throw IOException("Unreadable wizard request")
        }
        prepared = saved
        restored
    }

    internal suspend fun discardPending() {
        prepared?.let { discard(it) }
    }

    override suspend fun submit(kind: WizardKind, clientId: UUID): UUID {
        // A failed disk write must not send anything. If the save was interrupted, a later
        // retry uses the same record; a completed POST is safe to replay until cleanup commits.
        val record = disk {
            val pending = prepared?.takeIf { it.kind == kind && it.clientId == clientId.toString() }
                ?: freeze(kind, clientId).also { prepared = it }
            journal?.save(pending)
            pending
        }
        currentCoroutineContext().ensureActive()
        val (id, result) = try {
            execute(record)
        } catch (failure: WizardRequestException) {
            currentCoroutineContext().ensureActive()
            when {
                failure.error == AppError.ModerationRejected -> disk {
                    val rejection = record.rejected()
                    prepared = rejection
                    journal?.save(rejection)
                }
                WizardSubmitRules.clearsClientId(failure.error) -> discard(record)
            }
            throw failure
        }
        currentCoroutineContext().ensureActive()
        discard(record)
        presented = result
        return id
    }

    private suspend fun discard(record: WizardPendingRequest) = disk {
        journal?.remove(record)
        prepared = null
    }

    private suspend inline fun <T> disk(operation: () -> T): T = try {
        operation()
    } catch (_: IOException) {
        throw WizardRequestException(AppError.NetworkUnavailable)
    }

    private fun freeze(kind: WizardKind, id: UUID): WizardPendingRequest {
        val body = when (kind) {
            WizardKind.PEACH, WizardKind.ZIWEI -> json.encodeToString(WizardBirthRequestDto.serializer(), birthRequest(id))
            WizardKind.DIVINATION -> json.encodeToString(WizardDivinationRequestDto.serializer(), divinationRequest(id))
            WizardKind.TAROT -> json.encodeToString(WizardTarotRequestDto.serializer(), tarotRequest(id))
        }
        return WizardPendingRequest(journal?.spiritId.orEmpty(), kind, id.toString(), body)
    }

    private suspend fun execute(record: WizardPendingRequest): Pair<UUID, WizardPresentedResult> {
        val live = service as? LiveWizardService
        val body = record.body
        return when (record.kind) {
            WizardKind.PEACH ->
                (live?.submitPeach(body) ?: service.submitPeach(json.decodeFromString(WizardBirthRequestDto.serializer(), body)))
                    .let { it.id to WizardResultPresenter.peach(it) }
            WizardKind.ZIWEI ->
                (live?.submitZiwei(body) ?: service.submitZiwei(json.decodeFromString(WizardBirthRequestDto.serializer(), body)))
                    .let { it.id to WizardResultPresenter.ziwei(it) }
            WizardKind.DIVINATION ->
                (live?.submitDivination(body) ?: service.submitDivination(json.decodeFromString(WizardDivinationRequestDto.serializer(), body)))
                    .let { it.id to WizardResultPresenter.divination(it) }
            WizardKind.TAROT ->
                (live?.submitTarot(body) ?: service.submitTarot(json.decodeFromString(WizardTarotRequestDto.serializer(), body)))
                    .let { it.id to WizardResultPresenter.tarot(it) }
        }
    }

    private fun rejectedDraftKey(record: WizardPendingRequest): String? = when (record.kind) {
        WizardKind.PEACH, WizardKind.ZIWEI -> null
        WizardKind.DIVINATION -> json.decodeFromString(WizardDivinationRequestDto.serializer(), record.body).let {
            require(it.numbers.size == 2)
            WizardFormRules.divinationDraftKey(it.numbers[0].toString(), it.numbers[1].toString(), it.question)
        }
        WizardKind.TAROT -> json.decodeFromString(WizardTarotRequestDto.serializer(), record.body).let {
            WizardFormRules.tarotDraftKey(it.question)
        }
    }

    private fun birthRequest(clientId: UUID): WizardBirthRequestDto {
        val form = birth()
        if (form.draftKey() == null) throw WizardRequestException(AppError.InvalidInput(null))
        val calendar = requireNotNull(form.calendar)
        val year = requireNotNull(WizardFormRules.parsedYear(form.yearText))
        val month = requireNotNull(WizardFormRules.parsedMonth(form.monthText))
        val day = requireNotNull(WizardFormRules.parsedDay(form.dayText))
        val hour = requireNotNull(form.hour)
        return WizardBirthRequestDto(
            clientId = clientId.toString(),
            calendar = when (calendar) {
                WizardCalendar.SOLAR -> WizardCalendarDto.SOLAR
                WizardCalendar.LUNAR -> WizardCalendarDto.LUNAR
            },
            year = year,
            month = month,
            day = day,
            hour = hour,
            leapMonth = WizardFormRules.settledLeapMonth(calendar, year, month, form.leapRequested),
            gender = when (requireNotNull(form.gender)) {
                WizardGender.MALE -> WizardGenderDto.MALE
                WizardGender.FEMALE -> WizardGenderDto.FEMALE
            },
        )
    }

    private fun divinationRequest(clientId: UUID): WizardDivinationRequestDto {
        val form = divination()
        val numbers = WizardFormRules.parsedNumbers(form.firstText, form.secondText)
            ?: throw WizardRequestException(AppError.InvalidInput("numbers"))
        if (form.draftKey() == null) throw WizardRequestException(AppError.InvalidInput("question"))
        return WizardDivinationRequestDto(
            clientId = clientId.toString(),
            numbers = listOf(numbers.first, numbers.second),
            question = WizardFormRules.trimmedQuestion(form.question),
        )
    }

    private fun tarotRequest(clientId: UUID): WizardTarotRequestDto {
        val form = tarot()
        if (form.draftKey() == null) throw WizardRequestException(AppError.InvalidInput("question"))
        return WizardTarotRequestDto(
            clientId = clientId.toString(),
            question = WizardFormRules.trimmedQuestion(form.question),
        )
    }

    private companion object {
        val json = KelinJson.api
    }
}

internal class WizardJournal(
    private val store: WizardPendingStore,
    private val account: UUID,
    private val spirit: UUID,
    private val isCurrent: () -> Boolean,
) {
    val spiritId: String get() = spirit.toString()

    suspend fun load(kind: WizardKind): WizardPendingRequest? {
        requireCurrent()
        return store.load(account, spirit, kind).also { requireCurrent() }
    }

    suspend fun save(record: WizardPendingRequest) {
        requireCurrent()
        store.save(account, record)
        requireCurrent()
    }

    suspend fun remove(record: WizardPendingRequest) {
        requireCurrent()
        store.remove(account, record)
        requireCurrent()
    }

    private suspend fun requireCurrent() {
        currentCoroutineContext().ensureActive()
        if (!isCurrent()) throw CancellationException("Wizard room changed")
    }
}
