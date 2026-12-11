package com.kelin.app.data.feed

import com.kelin.app.domain.model.FeedKind
import com.kelin.app.domain.model.FeedMutation
import com.kelin.app.domain.model.FeedMutationError
import com.kelin.app.domain.model.FeedPayload
import com.kelin.app.domain.model.FeedResource
import com.kelin.app.domain.model.FeedResourceStatus
import com.kelin.app.domain.model.QuotaUsage
import com.kelin.app.domain.model.SessionPatch
import com.kelin.app.domain.rules.FeedSubmissionRules
import java.util.UUID

/** Create feed facts (A7-T01). Promise / recall are later tasks. */
interface FeedService {
    suspend fun create(
        payload: FeedPayload,
        clientId: UUID,
    ): FeedMutation
}

/**
 * In-memory gateway for JVM tests.
 * Same client_id + body replays the first result; never invents local vitality.
 */
class FakeFeedService(
    private val resultFactory: (FeedPayload, UUID) -> FeedMutation = Companion::defaultFoodMutation,
) : FeedService {
    private val seen = mutableMapOf<UUID, Pair<String, FeedMutation>>()

    var lastPath: String? = null
        private set

    var lastClientId: UUID? = null
        private set

    var lastPayload: FeedPayload? = null
        private set

    var callCount: Int = 0
        private set

    var nextSnapshotVersion: Int = 2

    var failWith: FeedMutationError? = null

    override suspend fun create(
        payload: FeedPayload,
        clientId: UUID,
    ): FeedMutation {
        callCount += 1
        lastPath = FeedPaths.CREATE_PATH
        lastClientId = clientId
        lastPayload = payload
        val kind = FeedSubmissionRules.kindOf(payload)
        require(kind in FeedSubmissionRules.v1SubmitKinds) {
            "A7-T01 does not submit $kind"
        }
        val validated = try {
            FeedSubmissionRules.validate(payload)
        } catch (_: IllegalArgumentException) {
            throw FeedMutationError.InvalidInput
        }
        val bodyKey = bodyKey(validated)
        val existing = seen[clientId]
        if (existing != null) {
            require(existing.first == bodyKey) {
                "client_id reused with different feed body"
            }
            return existing.second
        }
        failWith?.let { throw it }
        val mutation = when (val factoryResult = resultFactory(validated, clientId)) {
            else -> factoryResult.copy(
                patch = factoryResult.patch.copy(
                    snapshotVersion = nextSnapshotVersion,
                ),
            )
        }
        seen[clientId] = bodyKey to mutation
        return mutation
    }

    private fun bodyKey(payload: FeedPayload): String = when (payload) {
        FeedPayload.Food -> "food"
        is FeedPayload.Knowledge -> "knowledge:${payload.text}"
        is FeedPayload.Emotion ->
            "emotion:${FeedSubmissionRules.emotionWire(payload.kind)}:${payload.note.orEmpty()}"
        is FeedPayload.Promise ->
            "promise:${payload.text}:${payload.remindAt}"
    }

    companion object {
        fun defaultFoodMutation(
            payload: FeedPayload,
            clientId: UUID,
        ): FeedMutation {
            val kind = FeedSubmissionRules.kindOf(payload)
            val capability = when (kind) {
                FeedKind.FOOD -> "food"
                FeedKind.KNOWLEDGE -> "knowledge"
                FeedKind.EMOTION -> "emotion"
                FeedKind.PROMISE -> error("promise not in A7-T01 fake")
            }
            val resourceId = UUID.fromString("00000000-0000-4000-8000-000000000060")
            return FeedMutation(
                resource = FeedResource(
                    id = resourceId,
                    version = 1,
                    kind = kind,
                    status = FeedResourceStatus.ACCEPTED,
                    promiseStatus = null,
                ),
                patch = SessionPatch(
                    snapshotVersion = 2,
                    quotas = listOf(
                        QuotaUsage(
                            capability = capability,
                            used = 1,
                            limit = if (kind == FeedKind.FOOD) 3 else 10,
                            resetAt = "2026-09-08T16:00:00Z",
                        ),
                    ),
                ),
            )
        }
    }
}
