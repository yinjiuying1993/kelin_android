package com.kelin.app.feature.craft

import com.kelin.app.core.error.AppError
import com.kelin.app.core.error.CraftWriteInvalidField
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.domain.model.CraftCreateDraft
import com.kelin.app.domain.model.CraftSkillDetail
import kotlinx.coroutines.delay

/**
 * Teach form state on top of [CraftFeatureModel.create] (A15-T02).
 * Draft stays in memory. Success waits briefly on COMPLETED, then returns.
 * Mock-only keyword recording phase is skipped for the live create path.
 */
class TeachSkillFormModel(
    private val feature: CraftFeatureModel,
) {
    var draft: CraftCreateDraft = TeachSkillPresentation.emptyDraft
        private set

    var impartPhase: TeachSkillImpartPhase = TeachSkillImpartPhase.IDLE
        private set

    var submitErrorMessage: String? = null
        private set

    var highlightedField: CraftWriteInvalidField? = null
        private set

    fun updateTitle(value: String) {
        if (!TeachSkillPresentation.canEdit(impartPhase)) return
        draft = draft.copy(title = TeachSkillPresentation.clampTitle(value))
        clearFieldHighlight(CraftWriteInvalidField.TITLE)
    }

    fun updateKeywords(value: String) {
        if (!TeachSkillPresentation.canEdit(impartPhase)) return
        draft = draft.copy(keywords = value)
        clearFieldHighlight(CraftWriteInvalidField.KEYWORDS)
    }

    fun updateDescription(value: String) {
        if (!TeachSkillPresentation.canEdit(impartPhase)) return
        draft = draft.copy(description = value)
        clearFieldHighlight(CraftWriteInvalidField.DETAIL)
    }

    fun updateReferenceLinks(value: String) {
        if (!TeachSkillPresentation.canEdit(impartPhase)) return
        draft = draft.copy(referenceLinks = value)
        clearFieldHighlight(CraftWriteInvalidField.REFERENCE_LINKS)
    }

    fun resetDraft() {
        draft = TeachSkillPresentation.emptyDraft
        submitErrorMessage = null
        highlightedField = null
        impartPhase = TeachSkillImpartPhase.IDLE
    }

    suspend fun submit(): CraftSkillDetail? {
        if (impartPhase != TeachSkillImpartPhase.IDLE) return null
        submitErrorMessage = null
        highlightedField = null
        impartPhase = TeachSkillImpartPhase.TEACHING
        val created = feature.create(draft)
        if (created == null) {
            impartPhase = TeachSkillImpartPhase.IDLE
            highlightedField = feature.highlightedField
            submitErrorMessage = feature.submitError?.let { ErrorCopy.app(it).message }
            return null
        }
        impartPhase = TeachSkillImpartPhase.COMPLETED
        delay(COMPLETED_HOLD_MS)
        impartPhase = TeachSkillImpartPhase.IDLE
        return created
    }

    private fun clearFieldHighlight(field: CraftWriteInvalidField) {
        if (highlightedField == field) highlightedField = null
        submitErrorMessage = null
    }

    private companion object {
        const val COMPLETED_HOLD_MS: Long = 600
    }
}
