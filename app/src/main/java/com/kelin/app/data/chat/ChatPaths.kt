package com.kelin.app.data.chat

import com.kelin.app.data.network.dto.ChatRequestDto
import com.kelin.app.data.network.mapper.ChatMapper
import com.kelin.app.domain.model.ChatContext
import com.kelin.app.domain.model.ChatSource
import java.net.URLEncoder
import java.util.UUID

object ChatPaths {
    const val CREATE_PATH: String = "/chat"

    fun messagesPath(
        limit: Int = 30,
        cursor: String? = null,
    ): String {
        val base = "/messages?limit=${limit.coerceIn(1, 50)}"
        return if (cursor.isNullOrEmpty()) base else "$base&cursor=${URLEncoder.encode(cursor, Charsets.UTF_8.name())}"
    }

    fun createBody(
        clientMessageId: UUID,
        content: String,
        context: ChatContext,
        source: ChatSource = ChatSource.TEXT,
    ): ChatRequestDto =
        ChatMapper.makeRequest(
            clientMessageId = clientMessageId,
            content = content,
            context = context,
            source = source,
        )
}
