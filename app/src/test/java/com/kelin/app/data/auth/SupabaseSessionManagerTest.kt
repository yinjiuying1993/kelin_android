package com.kelin.app.data.auth

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SupabaseSessionManagerTest {
    @Test
    fun coldStartRestoresTheSameAccountWithoutASecondSignup() = runTest {
        val api = FakeAuthApi()
        val store = MemoryStore()
        val first = manager(api, store)
        assertEquals(ORIGINAL.accountId, first.open())
        assertEquals(ORIGINAL, store.saved)

        val restarted = manager(api, store)
        assertEquals(ORIGINAL.accountId, restarted.open())
        assertEquals(ORIGINAL.accessToken, restarted.currentAccessToken())
        assertEquals(1, api.signIns)
        assertEquals(0, api.refreshes)
    }

    @Test
    fun concurrentExpiredRequestsShareOneRefreshAndPersistRotation() = runTest {
        val finish = CompletableDeferred<AuthSession>()
        val api = FakeAuthApi(onRefresh = { finish.await() })
        val store = MemoryStore(EXPIRED)
        val manager = manager(api, store)
        val first = async { manager.currentAccessToken() }
        val second = async { manager.currentAccessToken() }
        runCurrent()
        assertEquals(1, api.refreshes)
        finish.complete(ROTATED)
        assertEquals(ROTATED.accessToken, first.await())
        assertEquals(ROTATED.accessToken, second.await())
        assertEquals(ROTATED.refreshToken, store.saved?.refreshToken)
        assertEquals(ROTATED.accountId, manager.activeAccountId.value)
    }

    @Test
    fun overlappingFailuresDoNotLoopOrDiscardAnOfflineAccount() = runTest {
        val finish = CompletableDeferred<AuthSession>()
        val api = FakeAuthApi(onRefresh = { finish.await() })
        val store = MemoryStore(EXPIRED)
        val manager = manager(api, store)
        val first = async { error { manager.currentAccessToken() } }
        val second = async { error { manager.currentAccessToken() } }
        runCurrent()
        assertEquals(1, api.refreshes)
        finish.completeExceptionally(ApiRequestException(AppError.NetworkUnavailable))
        assertEquals(AppError.NetworkUnavailable, first.await())
        assertEquals(AppError.NetworkUnavailable, second.await())
        assertEquals(1, api.refreshes)
        assertEquals(EXPIRED, store.saved)
        assertEquals(0, api.signIns)
    }

    @Test
    fun terminalRefreshFailureClearsIdentityWithoutCreatingAnotherForBusinessCalls() = runTest {
        val api = FakeAuthApi(onRefresh = { throw InvalidAuthSession() })
        val store = MemoryStore(EXPIRED)
        val manager = manager(api, store)
        assertEquals(AppError.Unauthenticated, error { manager.currentAccessToken() })
        assertNull(manager.activeAccountId.value)
        assertNull(store.saved)
        assertEquals(AppError.Unauthenticated, error { manager.currentAccessToken() })
        assertEquals(1, api.refreshes)
        assertEquals(0, api.signIns)
    }

    @Test
    fun stale401DoesNotForceAnotherRefreshAfterRotation() = runTest {
        val api = FakeAuthApi()
        val manager = manager(api, MemoryStore(ORIGINAL))
        assertEquals(ROTATED.accessToken, manager.refreshAfterUnauthorized(ORIGINAL.accessToken))
        assertEquals(ROTATED.accessToken, manager.refreshAfterUnauthorized(ORIGINAL.accessToken))
        assertEquals(1, api.refreshes)
    }

    @Test
    fun signOutCancelsRefreshAndClearsLocallyEvenWhenAuthIsUnreachable() = runTest {
        val finish = CompletableDeferred<AuthSession>()
        val api = FakeAuthApi(
            onRefresh = { finish.await() },
            onSignOut = { throw ApiRequestException(AppError.NetworkUnavailable) },
        )
        val store = MemoryStore(EXPIRED)
        val manager = manager(api, store)
        val pending = async { manager.currentAccessToken() }
        runCurrent()

        assertEquals(AppError.NetworkUnavailable, error { manager.signOut() })
        assertTrue(runCatching { pending.await() }.exceptionOrNull() is CancellationException)
        assertNull(manager.activeAccountId.value)
        assertNull(store.saved)
        assertEquals(AppError.Unauthenticated, error { manager.currentAccessToken() })
        assertEquals(0, api.signIns)
    }

    private fun TestScope.manager(api: FakeAuthApi, store: MemoryStore): SupabaseSessionManager {
        val context = backgroundScope.coroutineContext
        val appScope = CoroutineScope(context + SupervisorJob(context[Job]))
        return SupabaseSessionManager(api, store, appScope, epochSeconds = { NOW })
    }

    private suspend fun error(action: suspend () -> Any?): AppError =
        (runCatching { action() }.exceptionOrNull() as ApiRequestException).error

    private class MemoryStore(var saved: AuthSession? = null) : AuthSessionStore {
        override suspend fun load(): AuthSession? = saved
        override suspend fun save(session: AuthSession) { saved = session }
        override suspend fun clear() { saved = null }
    }

    private class FakeAuthApi(
        private val onRefresh: suspend () -> AuthSession = { ROTATED },
        private val onSignOut: suspend () -> Unit = {},
    ) : AuthApi {
        var signIns = 0
        var refreshes = 0

        override suspend fun signInAnonymously(): AuthSession {
            signIns += 1
            return ORIGINAL
        }

        override suspend fun refresh(refreshToken: String): AuthSession {
            assertEquals(ORIGINAL.refreshToken, refreshToken)
            refreshes += 1
            return onRefresh()
        }

        override suspend fun signOut(accessToken: String) {
            assertEquals(ORIGINAL.accessToken, accessToken)
            onSignOut()
        }
    }

    private companion object {
        const val NOW = 1_800_000_000L
        val ORIGINAL = AuthSession("2f2ffe19-4b24-448f-9014-afd733c47506", "first-token", "first-refresh", NOW + 100)
        val EXPIRED = ORIGINAL.copy(expiresAt = NOW - 1)
        val ROTATED = ORIGINAL.copy(accessToken = "rotated-token", refreshToken = "rotated-refresh")
    }
}
