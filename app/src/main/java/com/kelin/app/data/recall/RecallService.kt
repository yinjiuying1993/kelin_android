package com.kelin.app.data.recall

import com.kelin.app.domain.model.RecallMethod
import com.kelin.app.domain.model.RecallMutation
import com.kelin.app.domain.model.RecallMutationError
import com.kelin.app.domain.model.RecallResource
import com.kelin.app.domain.model.SessionPatch
import com.kelin.app.domain.rules.RecallSubmissionRules
import java.util.UUID

interface RecallService {
    suspend fun recallFood(clientId: UUID): RecallMutation
}

class FakeRecallService(
    private val resultFactory: (UUID) -> RecallMutation,
) : RecallService {
    private val seen = mutableMapOf<UUID, RecallMutation>()

    var lastPath: String? = null
        private set

    var lastClientId: UUID? = null
        private set

    var lastMethod: RecallMethod? = null
        private set

    var callCount: Int = 0
        private set

    var failWith: RecallMutationError? = null

    override suspend fun recallFood(clientId: UUID): RecallMutation {
        callCount += 1
        lastPath = RecallPaths.CREATE_PATH
        lastClientId = clientId
        lastMethod = RecallMethod.FOOD
        RecallSubmissionRules.requireFoodOnly(RecallMethod.FOOD)
        seen[clientId]?.let { return it }
        failWith?.let { throw it }
        val mutation = resultFactory(clientId)
        require(mutation.resource.method == RecallMethod.FOOD)
        seen[clientId] = mutation
        return mutation
    }

    companion object {
        fun emptyHomeMutation(clientId: UUID): RecallMutation =
            RecallMutation(
                resource = RecallResource(
                    id = clientId,
                    version = 2,
                    method = RecallMethod.FOOD,
                ),
                patch = SessionPatch(snapshotVersion = 2),
            )
    }
}
