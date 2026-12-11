package com.kelin.app.feature.launch

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.domain.model.EggType
import com.kelin.app.domain.model.RoomHostUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import java.util.UUID

internal data class HatchDocument(val version: String, val body: String)

internal data class HatchDocuments(
    val aiDisclosureVersion: String,
    val userTerms: HatchDocument,
    val dataNotice: HatchDocument,
)

/** Blank on each new agreement; only opening each document marks it as displayed. */
internal data class HatchAgreement(
    val aiAccepted: Boolean = false,
    val termsDisplayed: Boolean = false,
    val noticeDisplayed: Boolean = false,
) {
    fun confirmed(documents: HatchDocuments): HatchConsents? =
        if (aiAccepted && termsDisplayed && noticeDisplayed) {
            HatchConsents(documents.aiDisclosureVersion, documents.userTerms.version, documents.dataNotice.version)
        } else {
            null
        }
}

@Serializable
internal data class HatchConsents(
    val aiDisclosureVersion: String,
    val userTermsVersion: String,
    val dataNoticeVersion: String,
)

/** Local intent, not an HTTP DTO. Its versions record an accepted AI disclosure and two displayed documents. */
@Serializable
internal data class HatchRequest(
    val clientId: String,
    val egg: EggType,
    val name: String,
    val consents: HatchConsents,
)

@Serializable
internal data class PendingHatch(val request: HatchRequest, val refreshOnly: Boolean = false)

internal interface PendingHatchStore {
    suspend fun read(accountId: UUID): PendingHatch?
    suspend fun save(accountId: UUID, pending: PendingHatch)
    suspend fun clear(accountId: UUID)
}

internal fun interface HatchService {
    /** Return only after a confirmed creation response; do not project its patch into the room. */
    suspend fun create(accountId: UUID, request: HatchRequest)
}

internal sealed interface HatchOutcome {
    data class Retry(val error: AppError?) : HatchOutcome
    data class Rejected(val error: AppError) : HatchOutcome
    data class EnterRoom(val destination: BootstrapDestination.Room) : HatchOutcome
    data object NothingPending : HatchOutcome
    data object Busy : HatchOutcome
    data object StorageUnavailable : HatchOutcome
}

/** Owns one submit/retry at a time. An ambiguous response never creates a second intent. */
internal class HatchFlow(
    val documents: HatchDocuments,
    private val store: PendingHatchStore,
    private val service: HatchService,
    private val newClientId: () -> UUID = UUID::randomUUID,
) {
    private val submitLock = Mutex()
    private val confirmedAccounts = mutableSetOf<UUID>()

    suspend fun pending(accountId: UUID): PendingHatch? = store.read(accountId)

    suspend fun allowStartAfterFreshEmpty(accountId: UUID) = submitLock.withLock {
        confirmedAccounts.remove(accountId)
        Unit
    }

    suspend fun clearAfterFreshRoom(accountId: UUID) = submitLock.withLock {
        discardCompleted(accountId)
    }

    suspend fun submit(
        accountId: UUID,
        egg: EggType,
        agreement: HatchAgreement,
        refresh: suspend () -> BootstrapDestination,
    ): HatchOutcome = execute(accountId, refresh) {
        val consents = agreement.confirmed(documents) ?: return@execute null
        PendingHatch(HatchRequest(newClientId().toString(), egg, "未名", consents))
            .also { store.save(accountId, it) }
    }

    suspend fun retry(
        accountId: UUID,
        refresh: suspend () -> BootstrapDestination,
    ): HatchOutcome = execute(accountId, refresh) { null }

    private suspend fun execute(
        accountId: UUID,
        refresh: suspend () -> BootstrapDestination,
        createPending: suspend () -> PendingHatch?,
    ): HatchOutcome {
        if (!submitLock.tryLock()) return HatchOutcome.Busy
        try {
            if (accountId in confirmedAccounts) return HatchOutcome.NothingPending
            val pending = store.read(accountId) ?: createPending() ?: return HatchOutcome.NothingPending
            currentCoroutineContext().ensureActive()
            if (!pending.refreshOnly) {
                try {
                    service.create(accountId, pending.request)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    currentCoroutineContext().ensureActive()
                    val error = (failure as? ApiRequestException)?.error
                    when (error) {
                        is AppError.InvalidInput, AppError.ModerationRejected -> {
                            store.clear(accountId)
                            return HatchOutcome.Rejected(error)
                        }
                        AppError.Conflict, AppError.IdempotencyConflict -> Unit // Reconcile; never send a new POST.
                        else -> return HatchOutcome.Retry(error)
                    }
                }
                currentCoroutineContext().ensureActive()
                store.save(accountId, pending.copy(refreshOnly = true))
            }
            currentCoroutineContext().ensureActive()
            val destination = try {
                refresh()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                return HatchOutcome.Retry((failure as? ApiRequestException)?.error)
            }
            currentCoroutineContext().ensureActive()
            if (destination is BootstrapDestination.Room && destination.isConfirmedRoom() &&
                destination.navigationOwner(accountId) != null
            ) {
                discardCompleted(accountId)
                return HatchOutcome.EnterRoom(destination)
            }
            return HatchOutcome.Retry((destination as? BootstrapDestination.Retry)?.error)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return HatchOutcome.StorageUnavailable
        } finally {
            submitLock.unlock()
        }
    }

    private suspend fun discardCompleted(accountId: UUID) {
        confirmedAccounts.add(accountId)
        try {
            store.clear(accountId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // A confirmed room is usable. If clearing failed, the retained intent cannot mint a new ID.
        }
    }
}

internal fun BootstrapDestination.Room.isConfirmedRoom(): Boolean =
    state is RoomHostUiState.Ready && !state.isRefreshing
