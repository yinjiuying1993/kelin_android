package com.kelin.app.domain.rules

import com.kelin.app.domain.model.RecallMethod
import com.kelin.app.domain.model.SpiritStatus

/**
 * A7-T04: lost → POST /recall method=food only.
 * Never treat POST /feed food as recall; never sight_memory.
 */
object RecallSubmissionRules {
    val allowedMethod: RecallMethod = RecallMethod.FOOD

    fun allows(status: SpiritStatus): Boolean =
        LostPresentationRules.allowsFoodRecallEntry(status)

    fun requireFoodOnly(method: RecallMethod) {
        require(method == RecallMethod.FOOD) {
            "recall method must be food; sight_memory is not public"
        }
    }

    fun rejectSightMemoryMethod(raw: String) {
        require(raw != "sight" && raw != "sight_memory") {
            "recall must not use sight_memory"
        }
    }
}
