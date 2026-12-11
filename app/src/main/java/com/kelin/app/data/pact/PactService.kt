package com.kelin.app.data.pact

import com.kelin.app.domain.model.PactMutation
import com.kelin.app.domain.model.PactMutationError
import com.kelin.app.domain.model.PactTheme
import com.kelin.app.domain.rules.PactSettlementBan
import com.kelin.app.domain.rules.PactSubmissionRules
import java.util.UUID

interface PactService {
    suspend fun create(
        theme: PactTheme,
        title: String,
        notesMemoryId: String?,
        clientId: UUID,
    ): PactMutation

    suspend fun openSession(
        pactId: UUID,
        clientId: UUID,
    ): PactMutation

    suspend fun answer(
        sessionId: UUID,
        expectedSessionVersion: Int,
        questionId: String,
        text: String,
        clientId: UUID,
    ): PactMutation

    suspend fun skip(
        pactId: UUID,
        sessionDate: String,
        clientId: UUID,
    ): PactMutation
}

class FakePactService(
    private val createFactory: () -> PactMutation,
    private val sessionFactory: () -> PactMutation,
    private val answerFactory: () -> PactMutation,
    private val skipFactory: () -> PactMutation,
) : PactService {
    private val seen = mutableMapOf<UUID, Pair<String, PactMutation>>()

    var lastPath: String? = null
        private set

    var lastClientId: UUID? = null
        private set

    var lastExpectedSessionVersion: Int? = null
        private set

    var callCount: Int = 0
        private set

    var failWith: PactMutationError? = null

    override suspend fun create(
        theme: PactTheme,
        title: String,
        notesMemoryId: String?,
        clientId: UUID,
    ): PactMutation {
        val validatedTitle = try {
            PactSubmissionRules.validateTitle(title)
        } catch (_: IllegalArgumentException) {
            throw PactMutationError.InvalidInput
        }
        try {
            PactSubmissionRules.requireNotesMemoryId(theme, notesMemoryId)
        } catch (_: IllegalArgumentException) {
            throw PactMutationError.InvalidInput
        }
        return run(
            clientId,
            "create:$theme:$validatedTitle:${notesMemoryId.orEmpty()}",
            PactPaths.CREATE_PATH,
            createFactory,
        )
    }

    override suspend fun openSession(
        pactId: UUID,
        clientId: UUID,
    ): PactMutation =
        run(clientId, "session:$pactId", PactPaths.SESSION_PATH, sessionFactory)

    override suspend fun answer(
        sessionId: UUID,
        expectedSessionVersion: Int,
        questionId: String,
        text: String,
        clientId: UUID,
    ): PactMutation {
        val validated = try {
            PactSubmissionRules.validateAnswerText(text)
        } catch (_: IllegalArgumentException) {
            throw PactMutationError.InvalidInput
        }
        lastExpectedSessionVersion = expectedSessionVersion
        return run(
            clientId,
            "answer:$sessionId:$expectedSessionVersion:$questionId:$validated",
            PactPaths.ANSWER_PATH,
            answerFactory,
        )
    }

    override suspend fun skip(
        pactId: UUID,
        sessionDate: String,
        clientId: UUID,
    ): PactMutation =
        run(clientId, "skip:$pactId:$sessionDate", PactPaths.SKIP_PATH, skipFactory)

    fun assertNoCompletePath() {
        PactSettlementBan.callCompleteEndpoint()
    }

    private fun run(
        clientId: UUID,
        bodyKey: String,
        path: String,
        factory: () -> PactMutation,
    ): PactMutation {
        callCount += 1
        lastPath = path
        lastClientId = clientId
        require(!path.contains("/complete")) { "pact complete path is forbidden" }
        val existing = seen[clientId]
        if (existing != null) {
            require(existing.first == bodyKey) { "client_id reused with different pact body" }
            return existing.second
        }
        failWith?.let { throw it }
        val mutation = factory()
        seen[clientId] = bodyKey to mutation
        return mutation
    }
}
