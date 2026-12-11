package com.kelin.app.domain.model

import java.util.UUID

enum class AskTurnRole {
    USER,
    SPIRIT,
}

data class AskTurn(
    val role: AskTurnRole,
    val text: String,
)

/** List and recent rows. They have no turns. */
data class AskQuestionSummary(
    val id: UUID,
    val question: String,
    val spiritName: String,
    val spiritId: UUID?,
    val official: Boolean,
    val rankName: String?,
    val skillTitle: String?,
    val rated: Boolean,
    val rating: String?,
)

data class AskQuestionPage(
    val items: List<AskQuestionSummary>,
    val nextCursor: String?,
    val hasMore: Boolean,
)

enum class AskHistoryFilter {
    ALL,
    RATED,
    UNRATED,
}

data class AskQuestion(
    val id: UUID,
    val question: String,
    val spiritName: String,
    val spiritId: UUID?,
    val official: Boolean,
    /** Server rank name. Not filled in when the wire value is null. */
    val rankName: String?,
    val skillTitle: String?,
    val rated: Boolean,
    val rating: String?,
    val turns: List<AskTurn>,
) {
    val spiritReplies: List<String>
        get() = turns.filter { it.role == AskTurnRole.SPIRIT }.map { it.text }
}

data class AskFollowReply(
    val questionId: UUID,
    val reply: String,
)

/** Public face. No description, points, or invite code. */
data class AskPublicSkill(
    val title: String,
    val rankName: String?,
)

data class AskPublicProfile(
    val id: UUID,
    val name: String,
    val helpCount: Int,
    val avatarUrl: String,
    val skills: List<AskPublicSkill>,
)

/** Returned rating text. Points stay on the server. */
data class AskRatingResult(
    val questionId: UUID,
    val rating: String,
)

data class AskSubmitResult(
    val matched: Boolean,
    val question: AskQuestion?,
)

sealed class AskMatchOutcome {
    data class Matched(val question: AskQuestion) : AskMatchOutcome()
    data class Unmatched(val questionText: String) : AskMatchOutcome()
}
