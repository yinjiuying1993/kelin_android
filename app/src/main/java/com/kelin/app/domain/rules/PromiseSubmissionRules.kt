package com.kelin.app.domain.rules

import com.kelin.app.domain.model.FeedPayload
import com.kelin.app.domain.model.FeedResource
import com.kelin.app.domain.model.PromiseStatus
import com.kelin.app.domain.model.SpiritStatus

/**
 * A7-T02 promise create / patch / complete / cancel.
 * expected_version is spirit.version; never invent local bond on complete.
 */
object PromiseSubmissionRules {
    const val CREATE_TEXT_MIN: Int = 1
    const val CREATE_TEXT_MAX: Int = 500
    const val PATCH_TEXT_MIN: Int = 1
    const val PATCH_TEXT_MAX: Int = 200

    fun allowsCreate(status: SpiritStatus): Boolean =
        LostPresentationRules.allowsPromiseCreate(status)

    fun allowsLifecycle(status: SpiritStatus): Boolean =
        status != SpiritStatus.LOST

    fun isActive(resource: FeedResource?): Boolean =
        resource?.promiseStatus == PromiseStatus.ACTIVE

    fun validateCreate(
        text: String,
        remindAt: String,
    ): FeedPayload.Promise {
        val trimmed = text.trim()
        require(trimmed.length in CREATE_TEXT_MIN..CREATE_TEXT_MAX) {
            "promise text must be $CREATE_TEXT_MIN–$CREATE_TEXT_MAX chars"
        }
        val at = remindAt.trim()
        require(at.isNotEmpty()) { "promise remind_at required" }
        require(at.contains('T')) { "promise remind_at must be ISO-8601 with timezone" }
        return FeedPayload.Promise(text = trimmed, remindAt = at)
    }

    fun validatePatchText(raw: String): String {
        val text = raw.trim()
        require(text.length in PATCH_TEXT_MIN..PATCH_TEXT_MAX) {
            "promise patch text must be $PATCH_TEXT_MIN–$PATCH_TEXT_MAX chars"
        }
        return text
    }

    fun validateRemindAt(raw: String): String {
        val at = raw.trim()
        require(at.isNotEmpty()) { "promise remind_at required" }
        require(at.contains('T')) { "promise remind_at must be ISO-8601 with timezone" }
        return at
    }
}
