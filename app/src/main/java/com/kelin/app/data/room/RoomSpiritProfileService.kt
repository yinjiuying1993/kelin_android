package com.kelin.app.data.room

import com.kelin.app.data.network.KelinApiClient
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

data class OwnSpiritProfile(
    val displayName: String?,
    val avatarUrl: String?,
)

interface RoomSpiritProfileService {
    suspend fun fetchOwnSpiritProfile(): OwnSpiritProfile
}

/** Live `GET /api/v1/spirits/me` transport for Room directory header chrome. */
internal class HttpRoomSpiritProfileService(
    private val api: KelinApiClient,
    private val isCurrent: () -> Boolean = { true },
) : RoomSpiritProfileService {
    override suspend fun fetchOwnSpiritProfile(): OwnSpiritProfile {
        if (!isCurrent()) return OwnSpiritProfile(displayName = null, avatarUrl = null)
        val payload = api.get(
            path = OWN_SPIRIT_PATH,
            serializer = JsonObject.serializer(),
            timeoutSeconds = PROFILE_TIMEOUT_SECONDS,
        )
        val displayName = payload.trimmedString("display_name")
            ?: payload.trimmedString("nickname")
            ?: payload.trimmedString("name")
        val avatarUrl = payload.trimmedString("avatar_url")
        return OwnSpiritProfile(displayName = displayName, avatarUrl = avatarUrl)
    }

    private fun JsonObject.trimmedString(key: String): String? =
        (this[key] as? JsonPrimitive)
            ?.takeIf { it.isString }
            ?.contentOrNull
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

    companion object {
        const val OWN_SPIRIT_PATH: String = "/spirits/me"
        private const val PROFILE_TIMEOUT_SECONDS = 15L
    }
}
