package com.kelin.app.data.bootstrap

import com.kelin.app.domain.model.BootstrapSnapshot
import kotlinx.coroutines.CompletableDeferred
import java.util.UUID

/** A new scope for each entry into an account, even after signing back into the same account. */
internal class BootstrapAccountScope(val accountId: UUID)

/** Single-flight GET /bootstrap for callers in the same account scope. */
class BootstrapCoordinator {
    private val inFlight = mutableMapOf<BootstrapAccountScope, CompletableDeferred<BootstrapSnapshot>>()

    internal suspend fun fetch(scope: BootstrapAccountScope, service: BootstrapService): BootstrapSnapshot {
        val (deferred, isOwner) = synchronized(inFlight) {
            val existing = inFlight[scope]
            if (existing != null) {
                existing to false
            } else {
                CompletableDeferred<BootstrapSnapshot>().also { inFlight[scope] = it } to true
            }
        }

        if (!isOwner) {
            return deferred.await()
        }

        try {
            val snapshot = service.fetchBootstrap()
            deferred.complete(snapshot)
            return snapshot
        } catch (error: Throwable) {
            deferred.completeExceptionally(error)
            throw error
        } finally {
            synchronized(inFlight) {
                inFlight.remove(scope)
            }
        }
    }
}
