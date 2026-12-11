package com.kelin.app.data.wizard

import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.WizardDivinationRequestDto
import com.kelin.app.data.network.dto.WizardPeachDto
import com.kelin.app.data.network.dto.WizardPillarsDto
import com.kelin.app.data.network.dto.WizardTarotCardDto
import com.kelin.app.data.network.dto.WizardTarotDto
import com.kelin.app.data.network.dto.WizardTarotPositionDto
import com.kelin.app.data.network.dto.WizardZiweiDto
import com.kelin.app.data.network.json.KelinJson
import kotlinx.serialization.SerializationException

object WizardDecode {
    fun pillarsFilled(pillars: WizardPillarsDto) {
        if (pillars.year.isEmpty() || pillars.month.isEmpty() || pillars.day.isEmpty() || pillars.hour.isEmpty()) {
            throw SerializationException("empty pillar")
        }
    }

    fun peach(data: WizardPeachDto) {
        pillarsFilled(data.pillars)
    }

    fun ziwei(data: WizardZiweiDto) {
        pillarsFilled(data.pillars)
    }

    fun divinationRequest(clientId: String, numbers: List<Int>, question: String): WizardDivinationRequestDto {
        if (numbers.size != 2) throw SerializationException("numbers")
        return WizardDivinationRequestDto(clientId, numbers, question)
    }

    fun tarotCards(cards: List<WizardTarotCardDto>) {
        val expected = listOf(
            WizardTarotPositionDto.PAST,
            WizardTarotPositionDto.PRESENT,
            WizardTarotPositionDto.FUTURE,
        )
        if (cards.map { it.position } != expected || cards.any { it.name.isEmpty() }) {
            throw SerializationException("tarot cards")
        }
    }

    fun tarot(envelope: ApiEnvelopeDto<WizardTarotDto>): ApiEnvelopeDto<WizardTarotDto> {
        envelope.data?.let { tarotCards(it.cards) }
        return envelope
    }

    fun decodeTarot(raw: String): ApiEnvelopeDto<WizardTarotDto> {
        val envelope = KelinJson.api.decodeFromString(
            ApiEnvelopeDto.serializer(WizardTarotDto.serializer()),
            raw,
        )
        return tarot(envelope)
    }
}
