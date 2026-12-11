package com.kelin.app.data.ask

import com.kelin.app.data.network.dto.AskRateRequestDto
import com.kelin.app.data.network.dto.AskSubmitRequestDto
import com.kelin.app.data.network.dto.AskTurnRequestDto
import com.kelin.app.domain.model.AskFollowReply
import com.kelin.app.domain.model.AskHistoryFilter
import com.kelin.app.domain.model.AskPublicProfile
import com.kelin.app.domain.model.AskQuestion
import com.kelin.app.domain.model.AskQuestionPage
import com.kelin.app.domain.model.AskQuestionSummary
import com.kelin.app.domain.model.AskRatingResult
import com.kelin.app.domain.model.AskSubmitResult
import java.util.UUID

/** Ask submit, history, detail, follow-up, rating, and public profile. */
interface AskService {
    suspend fun submitQuestion(body: AskSubmitRequestDto): AskSubmitResult

    /** GET `/ask/questions/recent`. No cursor. */
    suspend fun recentQuestions(): List<AskQuestionSummary>

    suspend fun listQuestions(filter: AskHistoryFilter, cursor: String?): AskQuestionPage

    suspend fun fetchQuestion(questionId: UUID): AskQuestion

    /** POST client_id and text only. History is not in the body. */
    suspend fun sendFollowUp(questionId: UUID, body: AskTurnRequestDto): AskFollowReply

    /** POST client_id and rating. A repeat returns the first rating. */
    suspend fun submitRating(questionId: UUID, body: AskRateRequestDto): AskRatingResult

    suspend fun fetchPublicProfile(spiritId: UUID): AskPublicProfile
}
