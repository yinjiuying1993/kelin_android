package com.kelin.app.core.session

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.data.bootstrap.BootstrapAccountScope
import com.kelin.app.data.bootstrap.BootstrapCoordinator
import com.kelin.app.data.bootstrap.BootstrapService
import com.kelin.app.data.local.BootstrapLocalStore
import com.kelin.app.domain.model.BootstrapSnapshot
import com.kelin.app.domain.model.SessionPatch
import com.kelin.app.domain.model.SessionStoreError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.util.UUID

sealed class BootstrapOpenResult {
    data class Fresh(val snapshot: BootstrapSnapshot) : BootstrapOpenResult()
    data class CachedFallback(
        val snapshot: BootstrapSnapshot,
        val cause: Throwable,
    ) : BootstrapOpenResult()
}

/**
 * A2-T03 launch path:
 * 1. Present cached snapshot for the current account (if any)
 * 2. Single-flight fetch bootstrap
 * 3. Persist + replace on success; keep old snapshot on failure
 * 4. Never show another account's room after logout / account switch
 */
class BootstrapSession(
    private val sessionStore: SessionStore,
    private val localStore: BootstrapLocalStore,
    private val coordinator: BootstrapCoordinator,
    private val service: BootstrapService,
) {
    private val lock = Mutex()
    private var activeScope: BootstrapAccountScope? = null
    val activeAccountUserId: UUID? get() = activeScope?.accountId
    internal val snapshots get() = sessionStore.snapshots

    internal fun scopedSnapshot(accountId: UUID, spiritId: UUID): SessionSnapshotReader {
        val scope = activeScope?.takeIf { it.accountId == accountId }
        return object : SessionSnapshotReader {
            override val snapshot: BootstrapSnapshot?
                get() = sessionStore.snapshot?.takeIf { scope != null && activeScope === scope && it.spirit?.id == spiritId }
            override val snapshotVersion: Int get() = snapshot?.snapshotVersion ?: 0
            override val needsBootstrapRefresh: Boolean get() = snapshot != null && sessionStore.needsBootstrapRefresh
        }
    }

    internal fun scopedPatchApplier(accountId: UUID, spiritId: UUID): SessionPatchApplier {
        val scope = activeScope?.takeIf { it.accountId == accountId }
        return object : SessionPatchApplier {
            override fun applyAuthoritativePatch(patch: SessionPatch) {
                if (scope == null || activeScope !== scope || sessionStore.snapshot?.spirit?.id != spiritId) {
                    throw SessionStoreError.MissingSnapshot
                }
                sessionStore.apply(patch)
            }
        }
    }

    var isShowingCachedSnapshot: Boolean = false
        private set

    var isOffline: Boolean = false
        private set

    suspend fun open(
        accountUserId: UUID,
        onCached: (BootstrapSnapshot) -> Unit = {},
    ): BootstrapOpenResult {
        val scope = lock.withLock {
            val current = activeScope?.takeIf { it.accountId == accountUserId } ?: run {
                resetProjection()
                BootstrapAccountScope(accountUserId).also { activeScope = it }
            }
            val cached = sessionStore.snapshot ?: try {
                localStore.fetch(accountUserId)
            } catch (_: IOException) {
                null // An unreadable cache is not authority, and must not block a live bootstrap.
            }
            if (cached != null) {
                if (sessionStore.snapshot == null) sessionStore.replace(cached)
                isShowingCachedSnapshot = true
                onCached(cached)
            }
            current
        }

        return try {
            val fresh = coordinator.fetch(scope, service)
            lock.withLock {
                requireActive(scope)
                try {
                    localStore.upsert(accountUserId, fresh)
                } catch (_: IOException) {
                    // This session can display the fresh server snapshot without a disk copy.
                }
                sessionStore.replace(fresh)
                isShowingCachedSnapshot = false
                isOffline = false
                BootstrapOpenResult.Fresh(fresh)
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            lock.withLock {
                requireActive(scope)
                if (error is ApiRequestException && error.error == AppError.Unauthenticated) {
                    activeScope = null
                    resetProjection()
                    try {
                        localStore.clear(accountUserId)
                    } catch (_: IOException) {
                        // Failed disk access must not turn a rejected session into a cached fallback.
                    }
                    throw error
                }
                val kept = sessionStore.snapshot
                isOffline = kept != null
                if (kept != null) BootstrapOpenResult.CachedFallback(kept, error) else throw error
            }
        }
    }

    suspend fun logout() = lock.withLock {
        val account = activeAccountUserId
        activeScope = null
        resetProjection()
        if (account != null) localStore.clear(account)
    }

    private fun resetProjection() {
        isShowingCachedSnapshot = false
        isOffline = false
        sessionStore.clear()
    }

    private fun requireActive(scope: BootstrapAccountScope) {
        if (activeScope !== scope) throw CancellationException("Bootstrap account changed")
    }
}
