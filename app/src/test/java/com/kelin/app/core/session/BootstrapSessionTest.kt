package com.kelin.app.core.session

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.data.bootstrap.BootstrapCoordinator
import com.kelin.app.data.bootstrap.BootstrapService
import com.kelin.app.data.local.InMemoryBootstrapLocalStore
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.domain.model.BootstrapSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

class BootstrapSessionTest {
    private val json = KelinJson.api
    private val envelopeSerializer =
        ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())

    private val accountA: UUID = UUID.fromString("00000000-0000-4000-8000-0000000000aa")
    private val accountB: UUID = UUID.fromString("00000000-0000-4000-8000-0000000000bb")

    @Test
    fun cacheIsPresentedBeforeFreshBootstrap() = runTest {
        val store = SessionStore()
        val local = InMemoryBootstrapLocalStore()
        val cached = fixture("fixtures/bootstrap/full_user.json")
        local.upsert(accountA, cached)

        val gate = Mutex(locked = true)
        var presentedVersionDuringFetch = -1
        val service = BootstrapService {
            presentedVersionDuringFetch = store.snapshotVersion
            gate.withLock { }
            fixture("fixtures/bootstrap/just_created.json").copy(snapshotVersion = 200)
        }
        val session = BootstrapSession(store, local, BootstrapCoordinator(), service)

        val job = async { session.open(accountA) }
        // Give open() time to load cache before service resumes.
        delay(20)
        assertEquals(184, presentedVersionDuringFetch)
        assertTrue(session.isShowingCachedSnapshot)
        gate.unlock()

        val result = job.await()
        assertTrue(result is BootstrapOpenResult.Fresh)
        assertEquals(200, store.snapshotVersion)
        assertFalse(session.isShowingCachedSnapshot)
        assertFalse(session.isOffline)
    }

    @Test
    fun bootstrapFailureKeepsCachedSnapshot() = runTest {
        val store = SessionStore()
        val local = InMemoryBootstrapLocalStore()
        val cached = fixture("fixtures/bootstrap/full_user.json")
        local.upsert(accountA, cached)

        val session = BootstrapSession(
            sessionStore = store,
            localStore = local,
            coordinator = BootstrapCoordinator(),
            service = BootstrapService { error("network down") },
        )

        val result = session.open(accountA)
        assertTrue(result is BootstrapOpenResult.CachedFallback)
        assertEquals(184, store.snapshotVersion)
        assertEquals("雾生", store.snapshot?.spirit?.name)
        assertTrue(session.isOffline)
    }

    @Test
    fun concurrentOpenSharesSingleFlight() = runTest {
        val calls = AtomicInteger(0)
        val gate = Mutex(locked = true)
        val service = BootstrapService {
            calls.incrementAndGet()
            gate.withLock { }
            fixture("fixtures/bootstrap/just_created.json")
        }
        val coordinator = BootstrapCoordinator()
        val session = BootstrapSession(
            sessionStore = SessionStore(),
            localStore = InMemoryBootstrapLocalStore(),
            coordinator = coordinator,
            service = service,
        )

        val jobs = List(5) { async { session.open(accountA) } }
        delay(20)
        assertEquals(1, calls.get())
        gate.unlock()
        jobs.awaitAll()
        assertEquals(1, calls.get())
    }

    @Test
    fun logoutClearsSnapshotAndDoesNotShowPreviousAccountRoom() = runTest {
        val store = SessionStore()
        val local = InMemoryBootstrapLocalStore()
        val session = BootstrapSession(
            sessionStore = store,
            localStore = local,
            coordinator = BootstrapCoordinator(),
            service = BootstrapService { fixture("fixtures/bootstrap/full_user.json") },
        )
        session.open(accountA)
        assertEquals("雾生", store.snapshot?.spirit?.name)

        session.logout()
        assertNull(store.snapshot)
        assertNull(session.activeAccountUserId)

        val other = BootstrapSession(
            sessionStore = store,
            localStore = local,
            coordinator = BootstrapCoordinator(),
            service = BootstrapService { error("no network") },
        )
        try {
            other.open(accountB)
            throw AssertionError("expected failure with no cache for account B")
        } catch (_: IllegalStateException) {
            assertNull(store.snapshot)
        }
    }

    @Test
    fun switchingAccountDoesNotShowOtherAccountCache() = runTest {
        val store = SessionStore()
        val local = InMemoryBootstrapLocalStore()
        local.upsert(accountA, fixture("fixtures/bootstrap/full_user.json"))

        val session = BootstrapSession(
            sessionStore = store,
            localStore = local,
            coordinator = BootstrapCoordinator(),
            service = BootstrapService { fixture("fixtures/bootstrap/no_spirit.json") },
        )
        val result = session.open(accountB)
        assertTrue(result is BootstrapOpenResult.Fresh)
        assertNull(store.snapshot?.spirit)
        assertEquals(0, store.snapshotVersion)
    }

    @Test
    fun lateResponseFromPreviousAccountIsNotSharedOrCached() = runTest {
        val store = SessionStore()
        val local = InMemoryBootstrapLocalStore()
        val started = CompletableDeferred<Unit>()
        val late = CompletableDeferred<BootstrapSnapshot>()
        var requests = 0
        val session = BootstrapSession(store, local, BootstrapCoordinator(), BootstrapService {
            if (++requests == 1) {
                started.complete(Unit)
                late.await()
            } else {
                fixture("fixtures/bootstrap/no_spirit.json")
            }
        })

        val first = async { runCatching { session.open(accountA) } }
        started.await()
        assertTrue(session.open(accountB) is BootstrapOpenResult.Fresh)
        late.complete(fixture("fixtures/bootstrap/full_user.json"))
        assertTrue(first.await().exceptionOrNull() is CancellationException)
        assertEquals(2, requests)
        assertNull(local.fetch(accountA))
        assertNull(local.fetch(accountB)?.spirit)
        assertNull(store.snapshot?.spirit)
    }

    @Test
    fun cancellationReleasesSingleFlightForRetry() = runTest {
        val store = SessionStore()
        val started = CompletableDeferred<Unit>()
        val never = CompletableDeferred<BootstrapSnapshot>()
        var requests = 0
        val session = BootstrapSession(store, InMemoryBootstrapLocalStore(), BootstrapCoordinator(), BootstrapService {
            if (++requests == 1) {
                started.complete(Unit)
                never.await()
            } else {
                fixture("fixtures/bootstrap/full_user.json")
            }
        })

        val first = async { session.open(accountA) }
        started.await()
        first.cancelAndJoin()
        assertTrue(session.open(accountA) is BootstrapOpenResult.Fresh)
        assertEquals(2, requests)
        assertEquals(184, store.snapshotVersion)
    }

    @Test
    fun unauthorizedDoesNotLeaveCachedRoomVisible() = runTest {
        val store = SessionStore()
        val local = InMemoryBootstrapLocalStore()
        local.upsert(accountA, fixture("fixtures/bootstrap/full_user.json"))
        val session = BootstrapSession(store, local, BootstrapCoordinator(), BootstrapService {
            throw ApiRequestException(AppError.Unauthenticated)
        })
        val failure = runCatching { session.open(accountA) }.exceptionOrNull() as ApiRequestException
        assertEquals(AppError.Unauthenticated, failure.error)
        assertNull(session.activeAccountUserId)
        assertNull(local.fetch(accountA))
        assertNull(store.snapshot)
    }

    private fun fixture(path: String): BootstrapSnapshot {
        val envelope = json.decodeFromString(envelopeSerializer, readResource(path))
        return BootstrapMapper.toDomain(envelope)
    }

    private fun readResource(path: String): String {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return stream.bufferedReader().use { it.readText() }
    }
}
