package com.kelin.app.data.wizard

import com.kelin.app.data.network.dto.WizardBirthRequestDto
import com.kelin.app.data.network.dto.WizardDivinationRequestDto
import com.kelin.app.data.network.dto.WizardReadingKindDto
import com.kelin.app.data.network.dto.WizardTarotRequestDto
import com.kelin.app.domain.model.WizardDivinationReading
import com.kelin.app.domain.model.WizardPeachReading
import com.kelin.app.domain.model.WizardReadingPage
import com.kelin.app.domain.model.WizardTarotReading
import com.kelin.app.domain.model.WizardZiweiReading
import java.util.UUID

/** Wizard writes, lists, and details. Request bodies do not carry a chart, a cast, or cards. */
interface WizardService {
    suspend fun submitPeach(body: WizardBirthRequestDto): WizardPeachReading

    suspend fun submitZiwei(body: WizardBirthRequestDto): WizardZiweiReading

    suspend fun submitDivination(body: WizardDivinationRequestDto): WizardDivinationReading

    suspend fun submitTarot(body: WizardTarotRequestDto): WizardTarotReading

    suspend fun list(
        kind: WizardReadingKindDto,
        cursor: String?,
        limit: Int = WizardPaths.DEFAULT_PAGE_LIMIT,
    ): WizardReadingPage

    suspend fun peachDetail(id: UUID): WizardPeachReading

    suspend fun ziweiDetail(id: UUID): WizardZiweiReading

    suspend fun divinationDetail(id: UUID): WizardDivinationReading

    suspend fun tarotDetail(id: UUID): WizardTarotReading
}
