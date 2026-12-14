package com.kelin.app.data.social

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.KelinApiClient
import com.kelin.app.data.network.dto.VisitCardReadResultDto
import com.kelin.app.data.network.dto.VisitCardReplyRequestDto
import com.kelin.app.data.network.dto.VisitCardReplyResultDto
import com.kelin.app.data.network.dto.VisitCardSealedDto
import com.kelin.app.data.network.dto.VisitCardUploadDto
import com.kelin.app.data.network.dto.VisitCardUploadRequestDto
import com.kelin.app.data.network.dto.VisitFootprintPageDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.domain.model.VisitCardBox
import com.kelin.app.domain.model.VisitCardDetail
import com.kelin.app.domain.model.VisitCardError
import com.kelin.app.domain.model.VisitCardMediaKind
import com.kelin.app.domain.model.VisitCardPage
import com.kelin.app.domain.model.VisitCardReply
import com.kelin.app.domain.model.VisitCardReplyDraft
import com.kelin.app.domain.model.VisitCardUploadTicket
import com.kelin.app.domain.model.VisitCardWrite
import com.kelin.app.domain.rules.VisitCardRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit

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
private data class VisitCardReadRequestDto(
    @SerialName("client_id") val clientId: String,
)

interface OutgoingVisitCardService {
    suspend fun fetchDraft(): VisitCardDraftDto
    suspend fun saveDraft(clientId: UUID, body: String?): VisitCardDraftDto
    suspend fun saveDraftWrite(clientId: UUID, write: VisitCardWrite): VisitCardDraftDto =
        saveDraft(clientId, write.body)
}

interface VisitCardMediaUploadService {
    suspend fun issueUpload(
        kind: VisitCardMediaKind,
        mime: String,
        sizeBytes: Int,
        clientId: UUID,
    ): VisitCardUploadTicket

    suspend fun putUpload(
        ticket: VisitCardUploadTicket,
        data: ByteArray,
        mime: String,
    )

    fun rewriteMediaUrl(rawUrl: String?): String? = rawUrl
}

internal class HttpVisitCardService(
    private val api: KelinApiClient,
    private val isCurrentSession: () -> Boolean = { true },
) : VisitCardService, OutgoingVisitCardService, VisitCardMediaUploadService {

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
        val request = VisitCardReadRequestDto(clientId = UUID.randomUUID().toString().lowercase())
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

    override suspend fun replyWithMedia(
        cardId: UUID,
        write: VisitCardWrite,
        clientId: UUID,
    ): VisitCardReply {
        ensureCurrent()
        val jsonBody = VisitCardPaths.writeJson(clientId, write)
        val dto = call {
            api.post(
                VisitCardPaths.replyPath(cardId),
                jsonBody,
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
            api.get(VisitCardPaths.DRAFT_PATH, VisitCardDraftDto.serializer(), TIMEOUT_SECONDS)
        }
    }

    override suspend fun saveDraft(clientId: UUID, body: String?): VisitCardDraftDto =
        saveDraftWrite(clientId = clientId, write = VisitCardWrite(body = body))

    override suspend fun saveDraftWrite(clientId: UUID, write: VisitCardWrite): VisitCardDraftDto {
        ensureCurrent()
        val jsonBody = VisitCardPaths.writeJson(clientId, write)
        return call {
            api.put(
                VisitCardPaths.DRAFT_PATH,
                jsonBody,
                VisitCardDraftDto.serializer(),
                TIMEOUT_SECONDS,
            )
        }
    }

    override suspend fun issueUpload(
        kind: VisitCardMediaKind,
        mime: String,
        sizeBytes: Int,
        clientId: UUID,
    ): VisitCardUploadTicket {
        ensureCurrent()
        if (!VisitCardRules.isValidMediaSize(sizeBytes)) {
            throw rejectedError(kind)
        }
        val payload = VisitCardPaths.uploadBody(
            clientId = clientId,
            kind = kind,
            mime = mime,
            sizeBytes = sizeBytes,
        )
        val dto = call {
            api.post(
                VisitCardPaths.UPLOAD_PATH,
                KelinJson.api.encodeToString(VisitCardUploadRequestDto.serializer(), payload),
                VisitCardUploadDto.serializer(),
                TIMEOUT_SECONDS,
            )
        }
        ensureCurrent()
        return decode { VisitCardMapper.toDomain(dto) }
    }

    override suspend fun putUpload(
        ticket: VisitCardUploadTicket,
        data: ByteArray,
        mime: String,
    ) {
        ensureCurrent()
        if (!VisitCardRules.isValidMediaSize(data.size)) {
            throw VisitCardError.OfflineBlocked
        }
        val targetUrl = VisitCardMapper.rewrittenUrl(ticket.putUrl, api.apiBaseUri)
            ?: throw VisitCardError.OfflineBlocked
        val putClient = api.httpClient.newBuilder()
            .callTimeout(UPLOAD_PUT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(UPLOAD_PUT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(UPLOAD_PUT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .followRedirects(false)
            .retryOnConnectionFailure(false)
            .build()
        val request = Request.Builder()
            .url(targetUrl)
            .put(data.toRequestBody(mime.toMediaType()))
            .header("Content-Type", mime)
            .build()
        try {
            withContext(Dispatchers.IO) {
                putClient.newCall(request).execute().use { response ->
                    if (response.code !in 200..299) {
                        throw VisitCardError.OfflineBlocked
                    }
                }
            }
        } catch (error: VisitCardError) {
            throw error
        } catch (_: IOException) {
            throw VisitCardError.OfflineBlocked
        } catch (_: IllegalArgumentException) {
            throw VisitCardError.OfflineBlocked
        }
    }

    override fun rewriteMediaUrl(rawUrl: String?): String? =
        VisitCardMapper.rewrittenUrl(rawUrl, api.apiBaseUri)

    private fun rejectedError(kind: VisitCardMediaKind): VisitCardError = when (kind) {
        VisitCardMediaKind.VOICE -> VisitCardError.Service(AppError.CardVoiceRejected)
        VisitCardMediaKind.IMAGE -> VisitCardError.Service(AppError.CardImageRejected)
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
            AppError.VisitCardClosed -> VisitCardError.Closed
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
        const val UPLOAD_PUT_TIMEOUT_SECONDS = 60L
    }
}
