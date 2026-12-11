package com.kelin.app.data.social

import com.kelin.app.data.network.dto.AddFriendRequestDto
import java.util.UUID

object FriendPaths {
    const val LIST_PATH: String = "/friends"
    const val CREATE_PATH: String = "/friends"

    fun listPath(
        limit: Int = 30,
        cursor: String? = null,
    ): String {
        val base = "/friends?limit=$limit"
        return if (cursor.isNullOrEmpty()) base else "$base&cursor=$cursor"
    }

    fun createBody(
        clientId: UUID,
        inviteCode: String,
    ): AddFriendRequestDto =
        AddFriendRequestDto(
            clientId = clientId.toString(),
            inviteCode = inviteCode,
        )
}
