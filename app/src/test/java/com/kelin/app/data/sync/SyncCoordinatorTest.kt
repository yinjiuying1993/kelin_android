package com.kelin.app.data.sync

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class SyncCoordinatorTest {
    private val account = UUID.fromString("00000000-0000-0000-0000-0000000000A1")
    private val otherAccount = UUID.fromString("00000000-0000-0000-0000-0000000000A2")

    @Test
    fun replayProcessesPendingOperationsInFifoOrder() = runTest {
        val harness = harness(this)
        val base = Instant.ofEpochSecond(1_700_010_000)
        harness.coordinator.enqueue(pending(id(1), uuid("11"), base))
        harness.coordinator.enqueue(pending(id(2), uuid("12"), base.plusSeconds(1)))
        harness.coordinator.enqueue(pending(id(3), uuid("13"), base.plusSeconds(2)))

        harness.coordinator.resumePendingOperations()

        assertEquals(listOf(id(1), id(2), id(3)), harness.executor.operationIds)
        assertTrue(harness.store.fetch(account).isEmpty())
    }

    @Test
    fun retryPreservesStableClientId() = runTest {
        val harness = harness(this)
        val operationId = id(4)
        val clientId = uuid("31")
        harness.executor.failRetryable(operationId, "NETWORK_UNAVAILABLE")
        harness.coordinator.enqueue(pending(operationId, clientId))

        harness.coordinator.resumePendingOperations()

        val stored = harness.store.fetch(account).single()
        assertEquals(clientId, stored.clientId)
        assertEquals(PendingOperationState.FAILED, stored.state)
        assertEquals(1, stored.attemptCount)

        harness.store.upsert(stored.copy(nextRetryAt = Instant.EPOCH))
        harness.executor.succeed(operationId)
        harness.coordinator.resumePendingOperations()

        assertTrue(harness.store.fetch(account).isEmpty())
        assertEquals(listOf(clientId, clientId), harness.executor.clientIds)
    }

    @Test
    fun singleFlightReplayDoesNotRunConcurrentExecutions() = runTest {
        val harness = harness(this)
        harness.executor.delayMillis = 100
        harness.coordinator.enqueue(pending(id(5), uuid("51")))
        harness.coordinator.enqueue(pending(id(6), uuid("52"), Instant.ofEpochSecond(1_700_010_001)))

        val first = async { harness.coordinator.resumePendingOperations() }
        val second = async { harness.coordinator.resumePendingOperations() }
        first.await()
        second.await()

        assertEquals(listOf(id(5), id(6)), harness.executor.operationIds)
    }

    @Test
    fun networkRecoveryDebounceCoalescesReplay() = runTest {
        val harness = harness(this, debounceMillis = 50)
        harness.coordinator.enqueue(pending(id(7), uuid("71")))

        harness.coordinator.notifyNetworkRecovered()
        harness.coordinator.notifyNetworkRecovered()
        harness.coordinator.notifyNetworkRecovered()
        advanceTimeBy(49)
        assertTrue(harness.executor.operationIds.isEmpty())

        advanceUntilIdle()
        assertEquals(listOf(id(7)), harness.executor.operationIds)
    }

    @Test
    fun permanentFailureKeepsTheOperationForManualRetry() = runTest {
        val harness = harness(this)
        val operationId = id(8)
        val clientId = uuid("41")
        harness.executor.failPermanent(operationId, "INVALID_INPUT")
        harness.coordinator.enqueue(pending(operationId, clientId))

        harness.coordinator.resumePendingOperations()
        harness.coordinator.resumePendingOperations()

        val stored = harness.store.fetch(account).single()
        assertEquals(clientId, stored.clientId)
        assertEquals("PERMANENT:INVALID_INPUT", stored.lastErrorCode)
        assertEquals(listOf(operationId), harness.executor.operationIds)
    }

    @Test
    fun restartResumesInterruptedInFlightOperation() = runTest {
        val store = InMemoryPendingOperationStore()
        val executor = FakeExecutor()
        val operationId = id(9)
        val clientId = uuid("51")
        store.upsert(
            pending(operationId, clientId).copy(state = PendingOperationState.IN_FLIGHT),
        )
        val restarted = SyncCoordinator(store, executor, this)
        restarted.accountUserId = account

        restarted.resumePendingOperations()

        assertTrue(store.fetch(account).isEmpty())
        assertEquals(listOf(clientId), executor.clientIds)
        assertEquals(listOf(operationId), executor.operationIds)
    }

    @Test
    fun replayKeepsOriginalClientIdAndSkipsWritesWithoutOne() = runTest {
        val harness = harness(this)
        val base = Instant.ofEpochSecond(1_700_020_000)
        val clientId = uuid("61")
        val laterClientId = uuid("62")
        harness.store.upsert(pending(id(0x0A), clientId, base))
        harness.store.upsert(
            pending(id(0x0B), PendingOperation.MISSING_CLIENT_ID, base.plusSeconds(1)),
        )
        harness.store.upsert(pending(id(0x0C), laterClientId, base.plusSeconds(2)))
        harness.store.upsert(pending(id(0x0A), uuid("99"), base))

        harness.coordinator.resumePendingOperations()
        harness.coordinator.resumePendingOperations()

        assertEquals(listOf(id(0x0A), id(0x0C)), harness.executor.operationIds)
        assertEquals(listOf(clientId, laterClientId), harness.executor.clientIds)
        val stored = harness.store.fetch(account).single()
        assertEquals(id(0x0B), stored.id)
        assertEquals(PendingOperation.MISSING_CLIENT_ID, stored.clientId)
    }

    @Test
    fun replayDoesNotPassAnEarlierWriteThatIsNotReady() = runTest {
        val harness = harness(this)
        val base = Instant.ofEpochSecond(1_700_030_000)
        val firstClient = uuid("71")
        val secondClient = uuid("72")
        harness.store.upsert(
            pending(id(0x0D), firstClient, base).copy(
                nextRetryAt = Instant.now().plusSeconds(60),
                lastErrorCode = "NETWORK_UNAVAILABLE",
                state = PendingOperationState.FAILED,
            ),
        )
        harness.store.upsert(pending(id(0x0E), secondClient, base.plusSeconds(1)))

        harness.coordinator.resumePendingOperations()

        assertTrue(harness.executor.operationIds.isEmpty())
        val stored = harness.store.fetch(account).sortedBy { it.createdAt }
        assertEquals(listOf(id(0x0D), id(0x0E)), stored.map { it.id })
        assertEquals(listOf(firstClient, secondClient), stored.map { it.clientId })
    }

    @Test
    fun replayStaysInsideTheCurrentAccount() = runTest {
        val harness = harness(this)
        harness.store.upsert(pending(id(1), uuid("81")).copy(accountUserId = otherAccount))
        harness.coordinator.enqueue(pending(id(2), uuid("82")))

        harness.coordinator.resumePendingOperations()

        assertEquals(listOf(id(2)), harness.executor.operationIds)
        assertEquals(otherAccount, harness.store.fetch(otherAccount).single().accountUserId)
    }

    private fun harness(scope: CoroutineScope, debounceMillis: Long = 500): Harness {
        val store = InMemoryPendingOperationStore()
        val executor = FakeExecutor()
        val coordinator = SyncCoordinator(
            store = store,
            executor = executor,
            scope = scope,
            debounceMillis = debounceMillis,
        )
        coordinator.accountUserId = account
        return Harness(store, executor, coordinator)
    }

    private fun pending(
        id: UUID,
        clientId: UUID,
        createdAt: Instant = Instant.ofEpochSecond(1_700_010_000),
    ) = PendingOperation(
        id = id,
        accountUserId = account,
        kind = PendingOperationKind.CHAT,
        clientId = clientId,
        payload = "payload".toByteArray(),
        createdAt = createdAt,
    )

    private fun id(value: Int): UUID =
        UUID.fromString("00000000-0000-0000-0000-%012x".format(value))

    private fun uuid(suffix: String): UUID =
        UUID.fromString("00000000-0000-0000-0000-0000000000$suffix")

    private data class Harness(
        val store: InMemoryPendingOperationStore,
        val executor: FakeExecutor,
        val coordinator: SyncCoordinator,
    )

    private class FakeExecutor : PendingOperationExecutor {
        val operationIds = mutableListOf<UUID>()
        val clientIds = mutableListOf<UUID>()
        var delayMillis: Long = 0
        private val results = mutableMapOf<UUID, PendingReplayResult>()

        fun succeed(id: UUID) {
            results.remove(id)
        }

        fun failRetryable(id: UUID, code: String) {
            results[id] = PendingReplayResult.RetryableFailure(code)
        }

        fun failPermanent(id: UUID, code: String) {
            results[id] = PendingReplayResult.PermanentFailure(code)
        }

        override suspend fun execute(operation: PendingOperation): PendingReplayResult {
            if (delayMillis > 0) delay(delayMillis)
            operationIds += operation.id
            clientIds += operation.clientId
            return results[operation.id] ?: PendingReplayResult.Success
        }
    }
}
