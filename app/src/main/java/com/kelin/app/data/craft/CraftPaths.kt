package com.kelin.app.data.craft

import java.net.URLEncoder
import java.util.UUID

/** Paths under `/api/v1`. DELETE skill sends [com.kelin.app.data.network.dto.CraftDeleteRequestDto] as JSON. */
object CraftPaths {
    const val SKILLS: String = "/craft/skills"

    fun skills(cursor: String? = null): String =
        if (cursor.isNullOrEmpty()) SKILLS else "$SKILLS?cursor=${encoded(cursor)}"

    fun skill(craftId: UUID): String = "$SKILLS/$craftId"

    fun visibility(craftId: UUID): String = "${skill(craftId)}/visibility"

    fun selfTest(craftId: UUID): String = "${skill(craftId)}/self-test"

    const val SELF_TEST_TURNS: String = "/craft/self-test/turns"

    const val REDEEM: String = "/craft/redeem"

    private fun encoded(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name())
}
