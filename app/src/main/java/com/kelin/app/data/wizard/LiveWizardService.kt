package com.kelin.app.data.wizard

import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.KelinApiClient
import com.kelin.app.data.network.dto.WizardBirthRequestDto
import com.kelin.app.data.network.dto.WizardDivinationDto
import com.kelin.app.data.network.dto.WizardDivinationRequestDto
import com.kelin.app.data.network.dto.WizardPeachDetailDto
import com.kelin.app.data.network.dto.WizardPeachDto
import com.kelin.app.data.network.dto.WizardReadingKindDto
import com.kelin.app.data.network.dto.WizardReadingPageDto
import com.kelin.app.data.network.dto.WizardTarotDto
import com.kelin.app.data.network.dto.WizardTarotRequestDto
import com.kelin.app.data.network.dto.WizardZiweiDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.domain.model.WizardDivinationReading
import com.kelin.app.domain.model.WizardPeachReading
import com.kelin.app.domain.model.WizardReadingPage
import com.kelin.app.domain.model.WizardRequestException
import com.kelin.app.domain.model.WizardTarotReading
import com.kelin.app.domain.model.WizardZiweiReading
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.util.UUID

/**
 * Live wizard calls (A5X-T35), aligned with iOS APIWizardService.
 * Write paths use the 120s budget. List and detail use the short read budget.
 */
class LiveWizardService(
    private val client: KelinApiClient,
    private val isCurrentSession: () -> Boolean = { true },
) : WizardService {
    override suspend fun submitPeach(body: WizardBirthRequestDto): WizardPeachReading = submitPeach(encode(body))

    internal suspend fun submitPeach(body: String): WizardPeachReading = scoped {
        val dto = client.post(
            path = WizardPaths.PEACH,
            jsonBody = body,
            serializer = WizardPeachDto.serializer(),
            timeoutSeconds = WizardTimeouts.WRITE_SECONDS,
        )
        WizardDecode.peach(dto)
        WizardMapper.peach(dto, dto.createdAt)
    }

    override suspend fun submitZiwei(body: WizardBirthRequestDto): WizardZiweiReading = submitZiwei(encode(body))

    internal suspend fun submitZiwei(body: String): WizardZiweiReading = scoped {
        val dto = client.post(
            path = WizardPaths.ZIWEI,
            jsonBody = body,
            serializer = WizardZiweiDto.serializer(),
            timeoutSeconds = WizardTimeouts.WRITE_SECONDS,
        )
        WizardDecode.ziwei(dto)
        WizardMapper.ziwei(dto, dto.createdAt)
    }

    override suspend fun submitDivination(body: WizardDivinationRequestDto): WizardDivinationReading = submitDivination(encode(body))

    internal suspend fun submitDivination(body: String): WizardDivinationReading = scoped {
        val dto = client.post(
            path = WizardPaths.DIVINATION,
            jsonBody = body,
            serializer = WizardDivinationDto.serializer(),
            timeoutSeconds = WizardTimeouts.WRITE_SECONDS,
        )
        WizardMapper.divination(dto, dto.createdAt)
    }

    override suspend fun submitTarot(body: WizardTarotRequestDto): WizardTarotReading = submitTarot(encode(body))

    internal suspend fun submitTarot(body: String): WizardTarotReading = scoped {
        val dto = client.post(
            path = WizardPaths.TAROT,
            jsonBody = body,
            serializer = WizardTarotDto.serializer(),
            timeoutSeconds = WizardTimeouts.WRITE_SECONDS,
        )
        WizardDecode.tarotCards(dto.cards)
        WizardMapper.tarot(dto, dto.createdAt)
    }

    override suspend fun list(
        kind: WizardReadingKindDto,
        cursor: String?,
        limit: Int,
    ): WizardReadingPage = scoped {
        val path = WizardPaths.readings(kind, cursor, WizardPaths.pageLimit(limit))
        val dto = client.get(
            path = path,
            serializer = WizardReadingPageDto.serializer(),
            timeoutSeconds = WizardTimeouts.READ_SECONDS,
        )
        WizardMapper.page(dto, kind)
    }

    override suspend fun peachDetail(id: UUID): WizardPeachReading = scoped {
        val dto = client.get(
            path = WizardPaths.reading(id),
            serializer = WizardPeachDetailDto.serializer(),
            timeoutSeconds = WizardTimeouts.READ_SECONDS,
        )
        WizardDecode.pillarsFilled(dto.pillars)
        WizardMapper.peach(dto).also { require(it.id == id) }
    }

    override suspend fun ziweiDetail(id: UUID): WizardZiweiReading = scoped {
        val dto = client.get(
            path = WizardPaths.reading(id),
            serializer = WizardZiweiDto.serializer(),
            timeoutSeconds = WizardTimeouts.READ_SECONDS,
        )
        WizardDecode.ziwei(dto)
        WizardMapper.ziwei(dto, dto.createdAt).also { require(it.id == id) }
    }

    override suspend fun divinationDetail(id: UUID): WizardDivinationReading = scoped {
        val dto = client.get(
            path = WizardPaths.reading(id),
            serializer = WizardDivinationDto.serializer(),
            timeoutSeconds = WizardTimeouts.READ_SECONDS,
        )
        WizardMapper.divination(dto, dto.createdAt).also { require(it.id == id) }
    }

    override suspend fun tarotDetail(id: UUID): WizardTarotReading = scoped {
        val dto = client.get(
            path = WizardPaths.reading(id),
            serializer = WizardTarotDto.serializer(),
            timeoutSeconds = WizardTimeouts.READ_SECONDS,
        )
        WizardDecode.tarotCards(dto.cards)
        WizardMapper.tarot(dto, dto.createdAt).also { require(it.id == id) }
    }

    private suspend inline fun <T> scoped(request: () -> T): T {
        currentCoroutineContext().ensureActive()
        if (!isCurrentSession()) throw WizardRequestException(AppError.NotFound)
        try {
            return request()
        } catch (_: IllegalArgumentException) {
            throw WizardRequestException(AppError.Decoding)
        } finally {
            currentCoroutineContext().ensureActive()
            if (!isCurrentSession()) throw CancellationException("Wizard room changed")
        }
    }

    private fun encode(body: WizardBirthRequestDto): String =
        KelinJson.api.encodeToString(WizardBirthRequestDto.serializer(), body)

    private fun encode(body: WizardDivinationRequestDto): String =
        KelinJson.api.encodeToString(WizardDivinationRequestDto.serializer(), body)

    private fun encode(body: WizardTarotRequestDto): String =
        KelinJson.api.encodeToString(WizardTarotRequestDto.serializer(), body)
}
