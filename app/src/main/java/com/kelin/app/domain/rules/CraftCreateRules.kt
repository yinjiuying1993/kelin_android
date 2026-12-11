package com.kelin.app.domain.rules

import com.kelin.app.core.error.AppError
import com.kelin.app.domain.model.CraftCreateDraft
import com.kelin.app.domain.model.CraftCreatePayload
import com.kelin.app.domain.model.CraftRequestException

/**
 * Local trim before POST /craft/skills (A3X-T05).
 * Empty title / body / keywords never leave the device.
 * The body field on the wire is `description`; an empty body is still field `detail`,
 * matching the server content error.
 */
object CraftCreateRules {
    fun normalize(draft: CraftCreateDraft): CraftCreatePayload {
        val title = draft.title.trim()
        val description = draft.description.trim()
        val keywords = lines(draft.keywords)
        val referenceLinks = lines(draft.referenceLinks)
        if (title.isEmpty()) {
            throw CraftRequestException(AppError.InvalidInput("title"))
        }
        if (description.isEmpty()) {
            throw CraftRequestException(AppError.InvalidInput("detail"))
        }
        if (keywords.isEmpty()) {
            throw CraftRequestException(AppError.InvalidInput("keywords"))
        }
        return CraftCreatePayload(
            title = title,
            keywords = keywords,
            description = description,
            referenceLinks = referenceLinks,
        )
    }

    private fun lines(raw: String): List<String> =
        raw.split('\n', '\r')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
}
