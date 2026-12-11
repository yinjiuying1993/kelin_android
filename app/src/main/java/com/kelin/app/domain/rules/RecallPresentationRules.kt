package com.kelin.app.domain.rules

import com.kelin.app.domain.model.SpiritStatus

/** A7-T04 recall surface (lost guide + food button). */
object RecallPresentationRules {
    val title: String
        get() = LostPresentationRules.guideTitle

    val message: String
        get() = LostPresentationRules.guideMessage

    val foodButton: String
        get() = LostPresentationRules.foodButton

    fun canSubmit(
        status: SpiritStatus?,
        isOffline: Boolean,
        isMutating: Boolean,
    ): Boolean {
        if (isOffline || isMutating || status == null) return false
        return RecallSubmissionRules.allows(status)
    }
}
