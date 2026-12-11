package com.kelin.app.data.sync

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.util.UUID

/**
 * Replays pending writes in created order with the original client id (A9-T03).
 * A write with [PendingOperation.MISSING_CLIENT_ID] stays queued and is not sent.
 * An earlier write that is not ready blocks everything behind it.
 */
class SyncCoordinator(
    private val store: PendingOperationStore,
    private val executor: PendingOperationExecutor,
    private val scope: CoroutineScope,
    private val debounceMillis: Long = 500L,
    private val now: () -> Instant = Instant::now,
) {
    private class ReplayAccount(val id: UUID)
    private val accountLock = Any()
    private var account: ReplayAccount? = null
    private val workers = mutableSetOf<Job>()
    private val replayMutex = Mutex()
    private var debounceJob: Job? = null

    var accountUserId: UUID?
        get() = synchronized(accountLock) { account?.id }
        set(value) {
            synchronized(accountLock) {
                if (account?.id == value) return
                account = value?.let(::ReplayAccount)
                debounceJob?.cancel()
                debounceJob = null
                workers.toList().forEach { it.cancel() }
            }
        }

    suspend fun enqueue(record: PendingOperation) {
        store.upsert(record)
    }

    fun notifyNetworkRecovered() {
        synchronized(accountLock) {
            val owner = account ?: return
            debounceJob?.cancel()
            debounceJob = scope.launch {
                delay(debounceMillis)
                resume(owner)
            }
        }
    }

    suspend fun resumePendingOperations() {
        val owner = synchronized(accountLock) { account } ?: return
        resume(owner)
    }

    private suspend fun resume(owner: ReplayAccount): Unit = coroutineScope {
        val worker = launch(start = CoroutineStart.LAZY) { replay(owner) }
        synchronized(accountLock) {
            if (account === owner) {
                workers.add(worker)
                worker.invokeOnCompletion { synchronized(accountLock) { workers.remove(worker) } }
                worker.start()
            } else {
                worker.cancel()
            }
        }
        worker.join()
    }

    private suspend fun replay(owner: ReplayAccount) {
        replayMutex.withLock {
            requireCurrent(owner)
            val accountUserId = owner.id
            normalizeInterrupted(owner)
            while (true) {
                val next = nextReplayable(accountUserId) ?: break
                requireCurrent(owner)
                val inFlight = next.copy(state = PendingOperationState.IN_FLIGHT)
                store.upsert(inFlight)
                requireCurrent(owner)
                val result = executor.execute(inFlight)
                requireCurrent(owner)
                when (result) {
                    PendingReplayResult.Success ->
                        store.delete(next.id, accountUserId)
                    is PendingReplayResult.RetryableFailure ->
                        store.upsert(
                            next.copy(
                                attemptCount = next.attemptCount + 1,
                                nextRetryAt = now().plusMillis(RETRY_DELAY_MILLIS),
                                lastErrorCode = result.errorCode,
                                state = PendingOperationState.FAILED,
                            ),
                        )
                    is PendingReplayResult.PermanentFailure ->
                        store.upsert(
                            next.copy(
                                lastErrorCode = "PERMANENT:${result.errorCode}",
                                state = PendingOperationState.FAILED,
                            ),
                        )
                }
            }
        }
    }

    private suspend fun normalizeInterrupted(owner: ReplayAccount) {
        store.fetch(owner.id)
            .filter { it.state == PendingOperationState.IN_FLIGHT }
            .forEach {
                requireCurrent(owner)
                store.upsert(it.copy(state = PendingOperationState.PENDING))
            }
    }

    private suspend fun requireCurrent(owner: ReplayAccount) {
        currentCoroutineContext().ensureActive()
        if (synchronized(accountLock) { account !== owner }) throw CancellationException("Replay account changed")
    }

    private suspend fun nextReplayable(accountUserId: UUID): PendingOperation? {
        val ordered = store.fetch(accountUserId).sortedWith(
            compareBy<PendingOperation> { it.createdAt }.thenBy { it.id.toString() },
        )
        val now = now()
        for (operation in ordered) {
            if (!operation.replaysAutomatically) continue
            when (operation.state) {
                PendingOperationState.PENDING -> return operation
                PendingOperationState.FAILED -> {
                    val errorCode = operation.lastErrorCode
                    if (errorCode != null && errorCode.startsWith(PERMANENT_PREFIX)) continue
                    if (operation.nextRetryAt != null && operation.nextRetryAt > now) return null
                    return operation
                }
                PendingOperationState.IN_FLIGHT -> return null
                PendingOperationState.SUCCEEDED -> continue
            }
        }
        return null
    }

    private companion object {
        const val RETRY_DELAY_MILLIS: Long = 1_000L
        const val PERMANENT_PREFIX: String = "PERMANENT:"
    }
}
