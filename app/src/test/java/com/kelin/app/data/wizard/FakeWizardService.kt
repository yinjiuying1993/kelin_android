package com.kelin.app.data.wizard

import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.dto.WizardBirthRequestDto
import com.kelin.app.data.network.dto.WizardDivinationDto
import com.kelin.app.data.network.dto.WizardDivinationRequestDto
import com.kelin.app.data.network.dto.WizardPeachDto
import com.kelin.app.data.network.dto.WizardReadingKindDto
import com.kelin.app.data.network.dto.WizardReadingPageDto
import com.kelin.app.data.network.dto.WizardTarotDto
import com.kelin.app.data.network.dto.WizardTarotRequestDto
import com.kelin.app.data.network.dto.WizardZiweiDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.domain.model.WizardDivinationReading
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.model.WizardPeachReading
import com.kelin.app.domain.model.WizardReadingPage
import com.kelin.app.domain.model.WizardRequestException
import com.kelin.app.domain.model.WizardTarotReading
import com.kelin.app.domain.model.WizardZiweiReading
import java.util.UUID

class FakeWizardService : WizardService {
    var spiritMissing: Boolean = false

    var failNext: AppError? = null

    var nextPeach: WizardPeachDto? = null

    var nextZiwei: WizardZiweiDto? = null

    var nextDivination: WizardDivinationDto? = null

    var nextTarot: WizardTarotDto? = null

    val paths: MutableList<String> = mutableListOf()

    val birthClientIds: MutableList<String> = mutableListOf()

    val birthLeapMonths: MutableList<Boolean> = mutableListOf()

    val tarotQuestions: MutableList<String> = mutableListOf()

    val tarotClientIds: MutableList<String> = mutableListOf()

    val divinationClientIds: MutableList<String> = mutableListOf()

    /** Same question text stays rejected and is not stored. */
    val rejectedQuestions: MutableSet<String> = mutableSetOf()

    val pages: MutableMap<WizardReadingKindDto, WizardReadingPageDto> = mutableMapOf()

    val cursorPages: MutableMap<String, WizardReadingPageDto> = mutableMapOf()

    /** When set, a non-empty cursor fails before a page is returned. */
    var rejectCursor: Boolean = false

    /** Stays set, so a reload of the first page fails the same way. */
    var listFailure: AppError? = null

    /** Applied when a stored reading has no timestamp of its own. */
    var detailCreatedAt: String? = null

    val openedDetails: MutableList<Pair<WizardKind, UUID>> = mutableListOf()

    private val claims = mutableMapOf<String, Claim>()

    private val peaches = mutableMapOf<UUID, WizardPeachReading>()

    private val ziweis = mutableMapOf<UUID, WizardZiweiReading>()

    private val divinations = mutableMapOf<UUID, WizardDivinationReading>()

    private val tarots = mutableMapOf<UUID, WizardTarotReading>()

    override suspend fun submitPeach(body: WizardBirthRequestDto): WizardPeachReading {
        birthClientIds += body.clientId
        birthLeapMonths += body.leapMonth
        val reading = claim("peach", body.clientId, encode(body)) {
            val dto = nextPeach ?: throw WizardRequestException(AppError.Unknown(""))
            WizardDecode.peach(dto)
            WizardMapper.peach(dto)
        } as WizardPeachReading
        peaches[reading.id] = reading
        paths += WizardPaths.PEACH
        return reading
    }

    override suspend fun submitZiwei(body: WizardBirthRequestDto): WizardZiweiReading {
        val reading = claim("ziwei", body.clientId, encode(body)) {
            val dto = nextZiwei ?: throw WizardRequestException(AppError.Unknown(""))
            WizardDecode.ziwei(dto)
            WizardMapper.ziwei(dto)
        } as WizardZiweiReading
        ziweis[reading.id] = reading
        paths += WizardPaths.ZIWEI
        return reading
    }

    override suspend fun submitDivination(body: WizardDivinationRequestDto): WizardDivinationReading {
        divinationClientIds += body.clientId
        if (body.question in rejectedQuestions) {
            throw WizardRequestException(AppError.ModerationRejected)
        }
        val reading = claim("divination", body.clientId, encode(body)) {
            val dto = nextDivination ?: throw WizardRequestException(AppError.Unknown(""))
            WizardMapper.divination(dto)
        } as WizardDivinationReading
        divinations[reading.id] = reading
        paths += WizardPaths.DIVINATION
        return reading
    }

    override suspend fun submitTarot(body: WizardTarotRequestDto): WizardTarotReading {
        tarotQuestions += body.question
        tarotClientIds += body.clientId
        if (body.question in rejectedQuestions) {
            throw WizardRequestException(AppError.ModerationRejected)
        }
        val reading = claim("tarot", body.clientId, encode(body)) {
            val dto = nextTarot ?: throw WizardRequestException(AppError.Unknown(""))
            WizardDecode.tarotCards(dto.cards)
            WizardMapper.tarot(dto)
        } as WizardTarotReading
        tarots[reading.id] = reading
        paths += WizardPaths.TAROT
        return reading
    }

    override suspend fun list(
        kind: WizardReadingKindDto,
        cursor: String?,
        limit: Int,
    ): WizardReadingPage {
        paths += WizardPaths.readings(kind, cursor, limit)
        listFailure?.let { throw WizardRequestException(it) }
        if (rejectCursor && !cursor.isNullOrEmpty()) {
            throw WizardRequestException(AppError.InvalidCursor)
        }
        val page = when {
            cursor != null && cursorPages.containsKey(cursor) -> cursorPages.getValue(cursor)
            else -> pages[kind] ?: WizardReadingPageDto(emptyList(), null, false)
        }
        return WizardMapper.page(page, kind)
    }

    override suspend fun peachDetail(id: UUID): WizardPeachReading {
        openedDetails += WizardKind.PEACH to id
        paths += WizardPaths.reading(id)
        val reading = peaches[id] ?: throw WizardRequestException(AppError.NotFound)
        return reading.copy(createdAt = reading.createdAt ?: detailCreatedAt)
    }

    override suspend fun ziweiDetail(id: UUID): WizardZiweiReading {
        openedDetails += WizardKind.ZIWEI to id
        paths += WizardPaths.reading(id)
        val reading = ziweis[id] ?: throw WizardRequestException(AppError.NotFound)
        return reading.copy(createdAt = reading.createdAt ?: detailCreatedAt)
    }

    override suspend fun divinationDetail(id: UUID): WizardDivinationReading {
        openedDetails += WizardKind.DIVINATION to id
        paths += WizardPaths.reading(id)
        val reading = divinations[id] ?: throw WizardRequestException(AppError.NotFound)
        return reading.copy(createdAt = reading.createdAt ?: detailCreatedAt)
    }

    override suspend fun tarotDetail(id: UUID): WizardTarotReading {
        openedDetails += WizardKind.TAROT to id
        paths += WizardPaths.reading(id)
        val reading = tarots[id] ?: throw WizardRequestException(AppError.NotFound)
        return reading.copy(createdAt = reading.createdAt ?: detailCreatedAt)
    }

    private fun claim(kind: String, clientId: String, encoded: String, produce: () -> Any): Any {
        if (spiritMissing) throw WizardRequestException(AppError.NotFound)
        failNext?.let { error ->
            failNext = null
            throw WizardRequestException(error)
        }
        val existing = claims[clientId]
        if (existing != null) {
            if (existing.kind != kind || existing.encoded != encoded) {
                throw WizardRequestException(AppError.IdempotencyConflict)
            }
            return existing.reading
        }
        val reading = produce()
        claims[clientId] = Claim(kind, encoded, reading)
        return reading
    }

    private fun encode(body: WizardBirthRequestDto): String =
        KelinJson.api.encodeToString(WizardBirthRequestDto.serializer(), body)

    private fun encode(body: WizardDivinationRequestDto): String =
        KelinJson.api.encodeToString(WizardDivinationRequestDto.serializer(), body)

    private fun encode(body: WizardTarotRequestDto): String =
        KelinJson.api.encodeToString(WizardTarotRequestDto.serializer(), body)

    private data class Claim(val kind: String, val encoded: String, val reading: Any)
}
