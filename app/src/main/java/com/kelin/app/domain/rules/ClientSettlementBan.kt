package com.kelin.app.domain.rules

/**
 * Client must never settle vitality / presence fields.
 * Server patch via SessionStore is the only write path.
 *
 * A2-T02: keep these APIs as hard failures so tests can lock
 * "本地 +1 羁绊" and similar optimistic mutations.
 */
object ClientSettlementBan {
    /** Numeric vitality counters that must not exist on client Spirit domain. */
    val forbiddenVitalityCounters: Set<String> = setOf(
        "bond",
        "hunger",
        "energy",
        "mood",
    )

    /** Fields that must never be locally incremented or assigned by Feature code. */
    val forbiddenLocalMutations: Set<String> =
        forbiddenVitalityCounters + setOf("status", "stage")

    fun increaseBond(current: Int, delta: Int = 1): Nothing {
        reject("bond", current, delta)
    }

    fun adjustHunger(current: Int, delta: Int): Nothing {
        reject("hunger", current, delta)
    }

    fun adjustEnergy(current: Int, delta: Int): Nothing {
        reject("energy", current, delta)
    }

    fun adjustMood(current: Int, delta: Int): Nothing {
        reject("mood", current, delta)
    }

    fun setStatusLocally(value: String): Nothing {
        reject("status", value, null)
    }

    fun setStageLocally(value: String): Nothing {
        reject("stage", value, null)
    }

    private fun reject(field: String, current: Any?, delta: Any?): Nothing {
        error(
            "client must not settle $field locally" +
                (current?.let { " (current=$it)" } ?: "") +
                (delta?.let { " delta=$it" } ?: "") +
                "; apply server patch only",
        )
    }
}
