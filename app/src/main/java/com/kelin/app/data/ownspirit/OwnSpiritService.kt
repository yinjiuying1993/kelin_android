package com.kelin.app.data.ownspirit

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.KelinApiClient
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.domain.model.OwnSpiritDetailProfile
import com.kelin.app.domain.model.OwnSpiritSkill
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import java.util.Base64
import java.util.UUID

object OwnSpiritPaths {
    const val MINE: String = "/spirits/me"
    const val NICKNAME: String = "/spirits/me/nickname"
    const val AVATAR: String = "/spirits/me/avatar"
    const val AVATAR_DEFAULT: String = "/spirits/me/avatar/default"
}

@Serializable
data class OwnSpiritSkillDto(
    val title: String,
    @SerialName("rank_name") val rankName: String? = null,
)

@Serializable
data class OwnSpiritProfileDto(
    val id: String,
    val name: String,
    val nickname: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("avatar_is_default") val avatarIsDefault: Boolean,
    val stage: String,
    @SerialName("companion_days") val companionDays: Int,
    @SerialName("invite_code") val inviteCode: String,
    @SerialName("help_count") val helpCount: Int,
    val skills: List<OwnSpiritSkillDto> = emptyList(),
)

@Serializable
data class SpiritNicknameRequestDto(
    val nickname: String,
)

@Serializable
data class SpiritAvatarUploadRequestDto(
    @SerialName("content_base64") val contentBase64: String,
)

object OwnSpiritMapper {
    private val tolerantJson: Json = Json {
        ignoreUnknownKeys = true
        isLenient = false
        explicitNulls = true
        coerceInputValues = false
    }

    fun decodeProfile(payload: JsonObject): OwnSpiritDetailProfile {
        val dto = try {
            tolerantJson.decodeFromJsonElement(OwnSpiritProfileDto.serializer(), payload)
        } catch (_: SerializationException) {
            throw ApiRequestException(AppError.Decoding)
        }
        return toDomain(dto)
    }

    fun toDomain(dto: OwnSpiritProfileDto): OwnSpiritDetailProfile {
        val uuid = try {
            UUID.fromString(dto.id)
        } catch (_: IllegalArgumentException) {
            throw ApiRequestException(AppError.Decoding)
        }
        return OwnSpiritDetailProfile(
            id = uuid,
            name = dto.name,
            nickname = dto.nickname,
            avatarUrl = dto.avatarUrl,
            avatarIsDefault = dto.avatarIsDefault,
            stage = dto.stage,
            companionDays = dto.companionDays,
            inviteCode = dto.inviteCode,
            helpCount = dto.helpCount,
            skills = dto.skills.map { OwnSpiritSkill(title = it.title, rankName = it.rankName) },
        )
    }

    fun encodeNicknameRequest(nickname: String): String =
        KelinJson.api.encodeToString(
            SpiritNicknameRequestDto.serializer(),
            SpiritNicknameRequestDto(nickname = nickname),
        )

    fun encodeAvatarUploadRequest(jpegBytes: ByteArray): String {
        val base64 = Base64.getEncoder().encodeToString(jpegBytes)
        return KelinJson.api.encodeToString(
            SpiritAvatarUploadRequestDto.serializer(),
            SpiritAvatarUploadRequestDto(contentBase64 = base64),
        )
    }
}

interface OwnSpiritService {
    suspend fun fetchMine(): OwnSpiritDetailProfile
    suspend fun updateNickname(nickname: String): OwnSpiritDetailProfile
    suspend fun uploadAvatar(jpegBytes: ByteArray): OwnSpiritDetailProfile
    suspend fun restoreDefaultAvatar(): OwnSpiritDetailProfile
}

/**
 * Live transport for OwnSpirit read & write endpoints matching iOS `APIOwnSpiritService`:
 * - `GET /api/v1/spirits/me`
 * - `PUT /api/v1/spirits/me/nickname`
 * - `POST /api/v1/spirits/me/avatar`
 * - `POST /api/v1/spirits/me/avatar/default`
 */
internal class HttpOwnSpiritService(
    private val api: KelinApiClient,
    private val isCurrentSession: () -> Boolean = { true },
) : OwnSpiritService {

    override suspend fun fetchMine(): OwnSpiritDetailProfile = call {
        val payload = api.get(
            path = OwnSpiritPaths.MINE,
            serializer = JsonObject.serializer(),
            timeoutSeconds = DEFAULT_TIMEOUT_SECONDS,
        )
        OwnSpiritMapper.decodeProfile(payload)
    }

    override suspend fun updateNickname(nickname: String): OwnSpiritDetailProfile = call {
        val payload = api.put(
            path = OwnSpiritPaths.NICKNAME,
            jsonBody = OwnSpiritMapper.encodeNicknameRequest(nickname),
            serializer = JsonObject.serializer(),
            timeoutSeconds = DEFAULT_TIMEOUT_SECONDS,
        )
        OwnSpiritMapper.decodeProfile(payload)
    }

    override suspend fun uploadAvatar(jpegBytes: ByteArray): OwnSpiritDetailProfile = call {
        val payload = api.post(
            path = OwnSpiritPaths.AVATAR,
            jsonBody = OwnSpiritMapper.encodeAvatarUploadRequest(jpegBytes),
            serializer = JsonObject.serializer(),
            timeoutSeconds = UPLOAD_TIMEOUT_SECONDS,
        )
        OwnSpiritMapper.decodeProfile(payload)
    }

    override suspend fun restoreDefaultAvatar(): OwnSpiritDetailProfile = call {
        val payload = api.post(
            path = OwnSpiritPaths.AVATAR_DEFAULT,
            jsonBody = null,
            serializer = JsonObject.serializer(),
            timeoutSeconds = DEFAULT_TIMEOUT_SECONDS,
        )
        OwnSpiritMapper.decodeProfile(payload)
    }

    private suspend fun <T> call(request: suspend () -> T): T {
        currentCoroutineContext().ensureActive()
        if (!isCurrentSession()) throw ApiRequestException(AppError.Unauthenticated)
        return try {
            request()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } finally {
            currentCoroutineContext().ensureActive()
            if (!isCurrentSession()) throw CancellationException("OwnSpirit session changed")
        }
    }

    private companion object {
        const val DEFAULT_TIMEOUT_SECONDS: Long = 15L
        const val UPLOAD_TIMEOUT_SECONDS: Long = 30L
    }
}
