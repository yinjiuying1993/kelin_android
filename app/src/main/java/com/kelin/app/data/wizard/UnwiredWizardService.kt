package com.kelin.app.data.wizard

import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.dto.WizardBirthRequestDto
import com.kelin.app.data.network.dto.WizardCalendarDto
import com.kelin.app.data.network.dto.WizardDivinationRequestDto
import com.kelin.app.data.network.dto.WizardGenderDto
import com.kelin.app.data.network.dto.WizardReadingKindDto
import com.kelin.app.data.network.dto.WizardTarotRequestDto
import com.kelin.app.domain.model.WizardBirthColumns
import com.kelin.app.domain.model.WizardDivinationReading
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.model.WizardPeachReading
import com.kelin.app.domain.model.WizardReadingListItem
import com.kelin.app.domain.model.WizardReadingPage
import com.kelin.app.domain.model.WizardRequestException
import com.kelin.app.domain.model.WizardTarotCardReading
import com.kelin.app.domain.model.WizardTarotReading
import com.kelin.app.domain.model.WizardZiweiReading
import com.kelin.app.domain.rules.WizardCalendar
import com.kelin.app.domain.rules.WizardGender
import kotlinx.coroutines.delay
import java.util.UUID

/**
 * Placeholder until a live client is wired (A5X-T32 / A5X-T33).
 * Writes pause briefly, then return a local sample so the result page can open.
 */
class UnwiredWizardService : WizardService {
    private val peaches = mutableMapOf<UUID, WizardPeachReading>()
    private val ziweis = mutableMapOf<UUID, WizardZiweiReading>()
    private val divinations = mutableMapOf<UUID, WizardDivinationReading>()
    private val tarots = mutableMapOf<UUID, WizardTarotReading>()
    private val summaries = mutableListOf<WizardReadingListItem>()

    override suspend fun submitPeach(body: WizardBirthRequestDto): WizardPeachReading {
        pause()
        val id = UUID.randomUUID()
        val reading = WizardPeachReading(
            id = id,
            columns = sampleColumns(),
            gender = body.gender.toDomain(),
            calendar = body.calendar.toDomain(),
            leapMonth = body.leapMonth,
            pattern = "样例格局",
            dayMaster = "样例日主",
            marriage = "样例姻缘",
            wealth = "",
            career = "样例事业",
            createdAt = CREATED_AT,
        )
        peaches[id] = reading
        remember(id, WizardKind.PEACH, summary = birthSummary(body))
        return reading
    }

    override suspend fun submitZiwei(body: WizardBirthRequestDto): WizardZiweiReading {
        pause()
        val id = UUID.randomUUID()
        val reading = WizardZiweiReading(
            id = id,
            columns = sampleColumns(),
            gender = body.gender.toDomain(),
            calendar = body.calendar.toDomain(),
            leapMonth = body.leapMonth,
            marriage = "样例婚姻",
            career = "样例事业",
            wealth = "",
            createdAt = CREATED_AT,
        )
        ziweis[id] = reading
        remember(id, WizardKind.ZIWEI, summary = birthSummary(body))
        return reading
    }

    override suspend fun submitDivination(body: WizardDivinationRequestDto): WizardDivinationReading {
        pause()
        val id = UUID.randomUUID()
        val reading = WizardDivinationReading(
            id = id,
            upper = 8,
            lower = 8,
            movingLine = 6,
            primaryName = "坤为地",
            changedName = "山地剥",
            question = body.question,
            grade = "中平签",
            verse = "坤厚载物守初心，龙战归真道自生。剥极必复春阳动。",
            answer = "",
            createdAt = CREATED_AT,
        )
        divinations[id] = reading
        remember(id, WizardKind.DIVINATION, summary = body.question)
        return reading
    }

    override suspend fun submitTarot(body: WizardTarotRequestDto): WizardTarotReading {
        pause()
        val id = UUID.randomUUID()
        val reading = WizardTarotReading(
            id = id,
            question = body.question,
            cards = listOf(
                WizardTarotCardReading("过去", "甲牌", false),
                WizardTarotCardReading("现在", "乙牌", true),
                WizardTarotCardReading("未来", "丙牌", false),
            ),
            past = "",
            present = "样例现在",
            future = "",
            createdAt = CREATED_AT,
        )
        tarots[id] = reading
        remember(id, WizardKind.TAROT, summary = body.question)
        return reading
    }

    override suspend fun list(
        kind: WizardReadingKindDto,
        cursor: String?,
        limit: Int,
    ): WizardReadingPage {
        val wanted = when (kind) {
            WizardReadingKindDto.PEACH_BLOSSOM -> WizardKind.PEACH
            WizardReadingKindDto.ZIWEI -> WizardKind.ZIWEI
            WizardReadingKindDto.DIVINATION -> WizardKind.DIVINATION
            WizardReadingKindDto.TAROT -> WizardKind.TAROT
        }
        val items = summaries.filter { it.kind == wanted }.take(WizardPaths.pageLimit(limit))
        return WizardReadingPage(items = items, nextCursor = null, hasMore = false)
    }

    override suspend fun peachDetail(id: UUID): WizardPeachReading =
        peaches[id] ?: throw WizardRequestException(AppError.NotFound)

    override suspend fun ziweiDetail(id: UUID): WizardZiweiReading =
        ziweis[id] ?: throw WizardRequestException(AppError.NotFound)

    override suspend fun divinationDetail(id: UUID): WizardDivinationReading =
        divinations[id] ?: throw WizardRequestException(AppError.NotFound)

    override suspend fun tarotDetail(id: UUID): WizardTarotReading =
        tarots[id] ?: throw WizardRequestException(AppError.NotFound)

    private fun remember(id: UUID, kind: WizardKind, summary: String) {
        summaries.removeAll { it.id == id }
        summaries.add(0, WizardReadingListItem(id, kind, CREATED_AT, summary))
    }

    private fun birthSummary(body: WizardBirthRequestDto): String {
        val calendar = if (body.calendar.toDomain() == WizardCalendar.SOLAR) "阳历" else "阴历"
        val month = body.month.toString().padStart(2, '0')
        val day = body.day.toString().padStart(2, '0')
        return "$calendar ${body.year}-$month-$day ${body.hour}时"
    }

    private fun sampleColumns() = WizardBirthColumns("甲子", "乙丑", "丙寅", "丁卯")

    private fun WizardGenderDto.toDomain(): WizardGender = when (this) {
        WizardGenderDto.MALE -> WizardGender.MALE
        WizardGenderDto.FEMALE -> WizardGender.FEMALE
    }

    private fun WizardCalendarDto.toDomain(): WizardCalendar = when (this) {
        WizardCalendarDto.SOLAR -> WizardCalendar.SOLAR
        WizardCalendarDto.LUNAR -> WizardCalendar.LUNAR
    }

    private suspend fun pause() {
        delay(PAUSE_MS)
    }

    private companion object {
        const val PAUSE_MS: Long = 400
        const val CREATED_AT: String = "2026-11-19T03:00:00Z"
    }
}
