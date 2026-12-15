package com.kelin.app.data.hatch

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.KelinApiClient
import com.kelin.app.data.network.dto.MutationResultDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.RoomSpiritMapper
import com.kelin.app.domain.model.EggType
import com.kelin.app.feature.launch.HatchRequest
import com.kelin.app.feature.launch.HatchService
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.UUID

internal object HatchPaths {
    const val CREATE_SPIRIT = "/spirits"
}

@Serializable
internal data class ConsentAcceptanceDto(
    @SerialName("document_version") val documentVersion: String,
    @SerialName("explicitly_accepted") val explicitlyAccepted: Boolean,
)

@Serializable
internal data class ConsentDisplayedDto(
    @SerialName("document_version") val documentVersion: String,
    val displayed: Boolean,
)

@Serializable
internal data class CreateSpiritConsentsDto(
    @SerialName("ai_disclosure") val aiDisclosure: ConsentAcceptanceDto,
    @SerialName("data_notice") val dataNotice: ConsentDisplayedDto,
    @SerialName("user_terms") val userTerms: ConsentDisplayedDto,
)

@Serializable
internal data class CreateSpiritRequestDto(
    @SerialName("client_id") val clientId: String,
    val egg: String,
    val name: String,
    val consents: CreateSpiritConsentsDto,
)

/**
 * Live `POST /api/v1/spirits` transport matching iOS `APIHatchService`.
 * Validates the mutation response envelope and spirit payload without projecting directly into the room.
 */
internal class HttpHatchService(
    private val api: KelinApiClient,
) : HatchService {
    override suspend fun create(accountId: UUID, request: HatchRequest) {
        val dto = request.toWireDto()
        val body = KelinJson.api.encodeToString(CreateSpiritRequestDto.serializer(), dto)
        val result = api.post(
            path = HatchPaths.CREATE_SPIRIT,
            jsonBody = body,
            serializer = MutationResultDto.serializer(),
            timeoutSeconds = CREATE_SPIRIT_TIMEOUT_SECONDS,
        )
        validateCreateSpiritResult(result)
    }

    internal companion object {
        const val CREATE_SPIRIT_TIMEOUT_SECONDS = 20L

        internal fun HatchRequest.toWireDto(): CreateSpiritRequestDto = CreateSpiritRequestDto(
            clientId = clientId,
            egg = egg.toWireValue(),
            name = name,
            consents = CreateSpiritConsentsDto(
                aiDisclosure = ConsentAcceptanceDto(
                    documentVersion = consents.aiDisclosureVersion,
                    explicitlyAccepted = true,
                ),
                dataNotice = ConsentDisplayedDto(
                    documentVersion = consents.dataNoticeVersion,
                    displayed = true,
                ),
                userTerms = ConsentDisplayedDto(
                    documentVersion = consents.userTermsVersion,
                    displayed = true,
                ),
            ),
        )

        internal fun EggType.toWireValue(): String = when (this) {
            EggType.WARM -> "warm"
            EggType.COLD -> "cold"
            EggType.WILD -> "wild"
        }

        internal fun validateCreateSpiritResult(result: MutationResultDto) {
            if (result.resource.type != "spirit") {
                throw ApiRequestException(AppError.Decoding)
            }
            val spiritDto = result.patch.spirit ?: throw ApiRequestException(AppError.Decoding)
            try {
                RoomSpiritMapper.toDomain(spiritDto)
            } catch (_: IllegalArgumentException) {
                throw ApiRequestException(AppError.Decoding)
            }
        }
    }
}
