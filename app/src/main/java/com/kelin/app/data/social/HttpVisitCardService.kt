package com.kelin.app.data.social

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.KelinApiClient
import com.kelin.app.data.network.dto.VisitCardReadResultDto
import com.kelin.app.data.network.dto.VisitCardReplyRequestDto
import com.kelin.app.data.network.dto.VisitCardReplyResultDto
import com.kelin.app.data.network.dto.VisitCardSealedDto
import com.kelin.app.data.network.dto.VisitFootprintPageDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.domain.model.VisitCardBox
import com.kelin.app.domain.model.VisitCardDetail
import com.kelin.app.domain.model.VisitCardError
import com.kelin.app.domain.model.VisitCardPage
import com.kelin.app.domain.model.VisitCardReply
import com.kelin.app.domain.model.VisitCardReplyDraft
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
data class VisitCardDraftDto(
    val status: String = "empty",
    val body: String? = null,
    @SerialName("voice_key") val voiceKey: String? = null,
    @SerialName("voice_seconds") val voiceSeconds: Int? = null,
    @SerialName("voice_title") val voiceTitle: String? = null,
    @SerialName("voice_url") val voiceUrl: String? = null,
    @SerialName("image_key") val imageKey: String? = null,
    @SerialName("image_title") val imageTitle: String? = null,
    @SerialName("image_caption") val imageCaption: String? = null,
    @SerialName("image_url") val imageUrl: String? = null,
)

@Serializable
private data class VisitCardDraftWriteDto(
    @SerialName("client_id") val clientId: String,
    val body: String? = null,
)

@Serializable
private data class VisitCardReadRequestDto(
    @SerialName("client_id") val clientId: String,
)

interface OutgoingVisitCardService {
    suspend fun fetchDraft(): VisitCardDraftDto
    suspend fun saveDraft(clientId: UUID, body: String?): VisitCardDraftDto
}

internal class HttpVisitCardService(
    private val api: KelinApiClient,
    private val isCurrentSession: () -> Boolean = { true },
) : VisitCardService, OutgoingVisitCardService {

    override suspend fun list(
        box: VisitCardBox,
        cursor: String?,
        limit: Int,
    ): VisitCardPage {
        ensureCurrent()
        val dto = call {
            api.get(VisitCardPaths.listPath(box, limit, cursor), VisitFootprintPageDto.serializer(), TIMEOUT_SECONDS)
        }
        ensureCurrent()
        return decode { VisitCardMapper.toDomain(dto) }
    }

    override suspend fun detail(cardId: UUID): VisitCardDetail {
        ensureCurrent()
        val dto = call {
            api.get(VisitCardPaths.detailPath(cardId), VisitCardSealedDto.serializer(), TIMEOUT_SECONDS)
        }
        ensureCurrent()
        return decode { VisitCardMapper.toDomain(dto) }
    }

    override suspend fun markRead(cardId: UUID): UUID {
        ensureCurrent()
        val request = VisitCardReadRequestDto(clientId = UUID.randomUUID().toString())
        val dto = call {
            api.post(
                VisitCardPaths.readPath(cardId),
                KelinJson.api.encodeToString(VisitCardReadRequestDto.serializer(), request),
                VisitCardReadResultDto.serializer(),
                TIMEOUT_SECONDS,
            )
        }
        ensureCurrent()
        decode { VisitCardMapper.isRead(dto) }
        return cardId
    }

    override suspend fun reply(
        cardId: UUID,
        draft: VisitCardReplyDraft,
        clientId: UUID,
    ): VisitCardReply {
        ensureCurrent()
        val body = VisitCardPaths.replyBody(clientId, draft)
        val dto = call {
            api.post(
                VisitCardPaths.replyPath(cardId),
                KelinJson.api.encodeToString(VisitCardReplyRequestDto.serializer(), body),
                VisitCardReplyResultDto.serializer(),
                TIMEOUT_SECONDS,
            )
        }
        ensureCurrent()
        return decode { VisitCardMapper.toDomain(dto) }
    }

    override suspend fun fetchDraft(): VisitCardDraftDto {
        ensureCurrent()
        return call {
            api.get("/visit-card", VisitCardDraftDto.serializer(), TIMEOUT_SECONDS)
        }
    }

    override suspend fun saveDraft(clientId: UUID, body: String?): VisitCardDraftDto {
        ensureCurrent()
        val payload = VisitCardDraftWriteDto(clientId = clientId.toString(), body = body)
        return call {
            api.put(
                "/visit-card",
                KelinJson.api.encodeToString(VisitCardDraftWriteDto.serializer(), payload),
                VisitCardDraftDto.serializer(),
                TIMEOUT_SECONDS,
            )
        }
    }

    private fun ensureCurrent() {
        if (!isCurrentSession()) throw VisitCardError.NotAllowed
    }

    private suspend fun <T> call(request: suspend () -> T): T = try {
        request()
    } catch (failure: ApiRequestException) {
        throw when (failure.error) {
            AppError.NetworkUnavailable, AppError.TimedOut -> VisitCardError.OfflineBlocked
            is AppError.InvalidInput -> VisitCardError.InvalidInput
            else -> VisitCardError.Service(failure.error)
        }
    }

    private fun <T> decode(map: () -> T): T = try {
        map()
    } catch (_: IllegalArgumentException) {
        throw VisitCardError.Service(AppError.Decoding)
    } catch (_: IllegalStateException) {
        throw VisitCardError.Service(AppError.Decoding)
    }

    private companion object {
        const val TIMEOUT_SECONDS = 15L
    }
}
