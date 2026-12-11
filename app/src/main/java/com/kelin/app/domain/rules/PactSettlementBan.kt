package com.kelin.app.domain.rules

/**
 * A7-T03: client must not invent pact score / completeness / bond / scholar mark.
 * Server patch.pact and answer.finalized are the only authority.
 */
object PactSettlementBan {
    fun setScoreLocally(score: Int): Nothing {
        error("client must not set pact score locally (score=$score); use server answer resource")
    }

    fun bumpCompletenessLocally(current: Int, delta: Int): Nothing {
        error(
            "client must not bump pact completeness locally" +
                " (current=$current delta=$delta); apply server patch.pact only",
        )
    }

    fun bumpCompletedSessionsLocally(current: Int, delta: Int = 1): Nothing {
        error(
            "client must not bump completed_sessions locally" +
                " (current=$current delta=$delta); apply server patch.pact only",
        )
    }

    fun increaseBondOnFinalize(current: Int, delta: Int = 5): Nothing {
        ClientSettlementBan.increaseBond(current, delta)
    }

    fun markFinalizedLocally(): Nothing {
        error("client must not mark pact answer finalized locally; trust server finalized flag")
    }

    fun callCompleteEndpoint(): Nothing {
        error("client must not call POST /pacts/{id}/complete; last answer finalizes on server")
    }
}
