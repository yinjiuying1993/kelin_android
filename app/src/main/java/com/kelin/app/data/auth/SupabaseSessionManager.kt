package com.kelin.app.data.auth

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.AccessTokenProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Instant
import java.util.UUID
import kotlin.coroutines.coroutineContext

internal class SupabaseSessionManager(
    private val auth: AuthApi,
    private val store: AuthSessionStore,
    private val applicationScope: CoroutineScope,
    private val epochSeconds: () -> Long = { Instant.now().epochSecond },
    private val onAccountCleared: suspend (UUID) -> Unit = {},
) : AccessTokenProvider {
    private val lock = Mutex()
    private var restored = false
    private var session: AuthSession? = null
    private var inFlight: Deferred<AuthSession>? = null
    private val accountId = MutableStateFlow<UUID?>(null)
    val activeAccountId = accountId.asStateFlow()

    /** Only the startup flow may create an identity; business operations cannot silently switch accounts. */
    suspend fun open(): UUID = obtain(createIfMissing = true).accountId

    override suspend fun currentAccessToken(): String = obtain(createIfMissing = false).accessToken

    override suspend fun refreshAfterUnauthorized(rejectedToken: String): String =
        obtain(createIfMissing = false, rejectedToken = rejectedToken).accessToken

    suspend fun signOut() {
        val previous = lock.withLock {
            inFlight?.cancel()
            inFlight = null
            val saved = if (restored) session else try {
                store.load()
            } catch (_: ApiRequestException) {
                null // Explicit sign-out must still be able to remove an unreadable session.
            }
            clearLocked(saved?.accountId)
            saved
        }
        // Clear locally first, even if the device cannot reach Auth.
        if (previous != null) auth.signOut(previous.accessToken)
    }

    private suspend fun obtain(createIfMissing: Boolean, rejectedToken: String? = null): AuthSession {
        val pending = lock.withLock {
            if (!restored) {
                publish(store.load())
                restored = true
            }
            val previous = session
            if (previous != null &&
                previous.expiresAt - epochSeconds() > REFRESH_LEEWAY_SECONDS &&
                previous.accessToken != rejectedToken
            ) {
                return previous
            }
            inFlight?.takeUnless { it.isCompleted }?.let { return@withLock it }
            if (previous == null && !createIfMissing) throw ApiRequestException(AppError.Unauthenticated)
            // Independent of any caller's lifecycle: cancelling one caller must not lose a rotated refresh token.
            applicationScope.async(start = CoroutineStart.LAZY) { renew(previous) }.also {
                inFlight = it
                it.start()
            }
        }
        return pending.await()
    }

    private suspend fun renew(previous: AuthSession?): AuthSession {
        val renewed = try {
            if (previous == null) auth.signInAnonymously() else auth.refresh(previous.refreshToken)
        } catch (_: InvalidAuthSession) {
            lock.withLock {
                coroutineContext.ensureActive()
                clearLocked(previous?.accountId)
            }
            throw ApiRequestException(AppError.Unauthenticated)
        }
        if (previous != null && previous.accountId != renewed.accountId) {
            throw ApiRequestException(AppError.Decoding)
        }
        lock.withLock {
            coroutineContext.ensureActive()
            store.save(renewed)
            publish(renewed)
        }
        return renewed
    }

    private suspend fun clearLocked(previousAccount: UUID?) {
        publish(null)
        restored = true
        withContext(NonCancellable) {
            try {
                store.clear()
            } finally {
                if (previousAccount != null) onAccountCleared(previousAccount)
            }
        }
    }

    private fun publish(session: AuthSession?) {
        this.session = session
        accountId.value = session?.accountId
    }

    private companion object {
        const val REFRESH_LEEWAY_SECONDS = 30
    }
}
