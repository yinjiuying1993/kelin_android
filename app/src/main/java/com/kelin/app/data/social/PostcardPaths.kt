package com.kelin.app.data.social

import com.kelin.app.data.network.dto.PostcardReadRequestDto
import java.net.URLEncoder
import java.util.UUID

object PostcardPaths {
    const val LIST_PATH: String = "/postcards"

    fun listPath(
        unreadOnly: Boolean = true,
        cursor: String? = null,
        limit: Int = 30,
    ): String {
        val clampedLimit = limit.coerceIn(1, 50)
        val params = mutableListOf<String>()
        if (unreadOnly) {
            params += "unread_only=true"
        }
        params += "limit=$clampedLimit"
        if (!cursor.isNullOrEmpty()) {
            params += "cursor=${URLEncoder.encode(cursor, Charsets.UTF_8.name())}"
        }
        return "$LIST_PATH?${params.joinToString("&")}"
    }

    fun readPath(postcardId: UUID): String =
        "/postcards/${postcardId.toString().lowercase()}/read"

    fun readBody(clientId: UUID): PostcardReadRequestDto =
        PostcardReadRequestDto(clientId = clientId.toString().lowercase())
}
