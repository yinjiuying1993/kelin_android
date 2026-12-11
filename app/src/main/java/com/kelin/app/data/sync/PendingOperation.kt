@file:UseSerializers(LocalUuidSerializer::class, LocalInstantSerializer::class)

package com.kelin.app.data.sync

import com.kelin.app.core.serialization.LocalInstantSerializer
import com.kelin.app.core.serialization.LocalUuidSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.Instant
import java.util.UUID

enum class PendingOperationKind {
    CHAT,
    MEMORY_SEAL,
    MEMORY_DELETE,
}

enum class PendingOperationState {
    PENDING,
    IN_FLIGHT,
    FAILED,
    SUCCEEDED,
}

/**
 * One queued write. [clientId] is the idempotency id sent again on replay.
 * [MISSING_CLIENT_ID] means the write has no id and must not replay by itself.
 */
@Serializable
data class PendingOperation(
    val id: UUID,
    val accountUserId: UUID,
    val kind: PendingOperationKind,
    val clientId: UUID,
    val payload: ByteArray,
    val createdAt: Instant,
    val attemptCount: Int = 0,
    val nextRetryAt: Instant? = null,
    val lastErrorCode: String? = null,
    val state: PendingOperationState = PendingOperationState.PENDING,
) {
    val replaysAutomatically: Boolean
        get() = clientId != MISSING_CLIENT_ID

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PendingOperation) return false
        return id == other.id &&
            accountUserId == other.accountUserId &&
            kind == other.kind &&
            clientId == other.clientId &&
            payload.contentEquals(other.payload) &&
            createdAt == other.createdAt &&
            attemptCount == other.attemptCount &&
            nextRetryAt == other.nextRetryAt &&
            lastErrorCode == other.lastErrorCode &&
            state == other.state
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + accountUserId.hashCode()
        result = 31 * result + kind.hashCode()
        result = 31 * result + clientId.hashCode()
        result = 31 * result + payload.contentHashCode()
        result = 31 * result + createdAt.hashCode()
        result = 31 * result + attemptCount
        result = 31 * result + (nextRetryAt?.hashCode() ?: 0)
        result = 31 * result + (lastErrorCode?.hashCode() ?: 0)
        result = 31 * result + state.hashCode()
        return result
    }

    companion object {
        val MISSING_CLIENT_ID: UUID = UUID.fromString("00000000-0000-0000-0000-000000000000")
    }
}

sealed class PendingReplayResult {
    data object Success : PendingReplayResult()
    data class RetryableFailure(val errorCode: String) : PendingReplayResult()
    data class PermanentFailure(val errorCode: String) : PendingReplayResult()
}

fun interface PendingOperationExecutor {
    suspend fun execute(operation: PendingOperation): PendingReplayResult
}
