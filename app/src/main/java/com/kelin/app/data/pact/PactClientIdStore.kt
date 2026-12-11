package com.kelin.app.data.pact

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** Stable client_id keys for pact mutations (A7-T03). */
class PactClientIdStore {
    private val byAccount = ConcurrentHashMap<UUID, ConcurrentHashMap<String, UUID>>()

    fun clientId(
        key: String,
        accountUserId: UUID,
    ): UUID {
        val map = byAccount.getOrPut(accountUserId) { ConcurrentHashMap() }
        return map.getOrPut(key) { UUID.randomUUID() }
    }

    fun forget(
        key: String,
        accountUserId: UUID,
    ) {
        byAccount[accountUserId]?.remove(key)
    }

    fun peek(
        key: String,
        accountUserId: UUID,
    ): UUID? = byAccount[accountUserId]?.get(key)

    companion object {
        fun createKey(theme: String): String = "pact:create:$theme"

        fun sessionKey(pactId: UUID, sessionDateHint: String = "today"): String =
            "pact:session:${pactId.toString().lowercase()}:$sessionDateHint"

        fun answerKey(
            sessionId: UUID,
            questionId: String,
        ): String = "pact:answer:${sessionId.toString().lowercase()}:$questionId"

        fun skipKey(
            pactId: UUID,
            sessionDate: String,
        ): String = "pact:skip:${pactId.toString().lowercase()}:$sessionDate"
    }
}
