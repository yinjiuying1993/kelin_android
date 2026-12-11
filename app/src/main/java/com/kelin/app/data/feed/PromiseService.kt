package com.kelin.app.data.feed

import com.kelin.app.domain.model.FeedKind
import com.kelin.app.domain.model.FeedMutation
import com.kelin.app.domain.model.FeedMutationError
import com.kelin.app.domain.model.FeedResource
import com.kelin.app.domain.model.FeedResourceStatus
import com.kelin.app.domain.model.PromiseStatus
import com.kelin.app.domain.model.SessionPatch
import com.kelin.app.domain.rules.PromiseSubmissionRules
import java.util.UUID

/** Promise create / patch / complete / cancel (A7-T02). */
interface PromiseService {
    suspend fun create(
        text: String,
        remindAt: String,
        clientId: UUID,
    ): FeedMutation

    suspend fun patch(
        feedId: UUID,
        expectedVersion: Int,
        text: String,
        remindAt: String,
        clientId: UUID,
    ): FeedMutation

    suspend fun complete(
        feedId: UUID,
        expectedVersion: Int,
        clientId: UUID,
    ): FeedMutation

    suspend fun cancel(
        feedId: UUID,
        expectedVersion: Int,
        clientId: UUID,
    ): FeedMutation
}

/**
 * In-memory gateway for JVM tests.
 * Same client_id + body replays first result; never invents local bond.
 */
class FakePromiseService(
    private val createFactory: () -> FeedMutation = { defaultCreateMutation() },
    private val patchFactory: () -> FeedMutation = { defaultPatchMutation() },
    private val completeFactory: () -> FeedMutation = { defaultCompleteMutation() },
    private val cancelFactory: () -> FeedMutation = { defaultCancelMutation() },
) : PromiseService {
    private val seen = mutableMapOf<UUID, Pair<String, FeedMutation>>()

    var lastPath: String? = null
        private set

    var lastClientId: UUID? = null
        private set

    var lastExpectedVersion: Int? = null
        private set

    var callCount: Int = 0
        private set

    var failWith: FeedMutationError? = null

    var nextSnapshotVersion: Int? = null

    override suspend fun create(
        text: String,
        remindAt: String,
        clientId: UUID,
    ): FeedMutation {
        val payload = try {
            PromiseSubmissionRules.validateCreate(text, remindAt)
        } catch (_: IllegalArgumentException) {
            throw FeedMutationError.InvalidInput
        }
        return run(clientId, "create:${payload.text}:${payload.remindAt}", FeedPaths.CREATE_PATH) {
            createFactory()
        }
    }

    override suspend fun patch(
        feedId: UUID,
        expectedVersion: Int,
        text: String,
        remindAt: String,
        clientId: UUID,
    ): FeedMutation {
        val validatedText = try {
            PromiseSubmissionRules.validatePatchText(text)
        } catch (_: IllegalArgumentException) {
            throw FeedMutationError.InvalidInput
        }
        val validatedAt = try {
            PromiseSubmissionRules.validateRemindAt(remindAt)
        } catch (_: IllegalArgumentException) {
            throw FeedMutationError.InvalidInput
        }
        lastExpectedVersion = expectedVersion
        return run(
            clientId,
            "patch:$feedId:$expectedVersion:$validatedText:$validatedAt",
            FeedPaths.patchPath(feedId),
        ) {
            patchFactory()
        }
    }

    override suspend fun complete(
        feedId: UUID,
        expectedVersion: Int,
        clientId: UUID,
    ): FeedMutation {
        lastExpectedVersion = expectedVersion
        return run(
            clientId,
            "complete:$feedId:$expectedVersion",
            FeedPaths.completePath(feedId),
        ) {
            completeFactory()
        }
    }

    override suspend fun cancel(
        feedId: UUID,
        expectedVersion: Int,
        clientId: UUID,
    ): FeedMutation {
        lastExpectedVersion = expectedVersion
        return run(
            clientId,
            "cancel:$feedId:$expectedVersion",
            FeedPaths.cancelPath(feedId),
        ) {
            cancelFactory()
        }
    }

    private fun run(
        clientId: UUID,
        bodyKey: String,
        path: String,
        factory: () -> FeedMutation,
    ): FeedMutation {
        callCount += 1
        lastPath = path
        lastClientId = clientId
        val existing = seen[clientId]
        if (existing != null) {
            require(existing.first == bodyKey) { "client_id reused with different promise body" }
            return existing.second
        }
        failWith?.let { throw it }
        var mutation = factory()
        nextSnapshotVersion?.let { version ->
            mutation = mutation.copy(patch = mutation.patch.copy(snapshotVersion = version))
        }
        seen[clientId] = bodyKey to mutation
        return mutation
    }

    companion object {
        private val promiseId: UUID = UUID.fromString("00000000-0000-4000-8000-000000000070")

        fun defaultCreateMutation(): FeedMutation =
            FeedMutation(
                resource = FeedResource(
                    id = promiseId,
                    version = 1,
                    kind = FeedKind.PROMISE,
                    status = FeedResourceStatus.ACCEPTED,
                    promiseStatus = PromiseStatus.ACTIVE,
                ),
                patch = SessionPatch(snapshotVersion = 2),
            )

        fun defaultPatchMutation(): FeedMutation =
            FeedMutation(
                resource = FeedResource(
                    id = promiseId,
                    version = 2,
                    kind = FeedKind.PROMISE,
                    status = FeedResourceStatus.ACCEPTED,
                    promiseStatus = PromiseStatus.ACTIVE,
                ),
                patch = SessionPatch(snapshotVersion = 3),
            )

        fun defaultCompleteMutation(): FeedMutation =
            FeedMutation(
                resource = FeedResource(
                    id = promiseId,
                    version = 2,
                    kind = FeedKind.PROMISE,
                    status = FeedResourceStatus.ACCEPTED,
                    promiseStatus = PromiseStatus.COMPLETED,
                ),
                patch = SessionPatch(snapshotVersion = 3),
            )

        fun defaultCancelMutation(): FeedMutation =
            FeedMutation(
                resource = FeedResource(
                    id = promiseId,
                    version = 2,
                    kind = FeedKind.PROMISE,
                    status = FeedResourceStatus.CANCELLED,
                    promiseStatus = PromiseStatus.CANCELLED,
                ),
                patch = SessionPatch(snapshotVersion = 3),
            )
    }
}
