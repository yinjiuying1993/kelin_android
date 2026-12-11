package com.kelin.app.feature.ask

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.domain.model.AskHistoryFilter
import com.kelin.app.domain.model.AskQuestion
import com.kelin.app.domain.model.AskQuestionSummary
import com.kelin.app.domain.model.CraftRequestException
import com.kelin.app.domain.rules.AskQuestionRules
import java.util.UUID

internal fun Throwable.toAskAppErrorOrRethrow(): AppError = when (this) {
    is CraftRequestException -> error
    is ApiRequestException -> error
    else -> throw this
}

data class AskFilterOption(
    val filter: AskHistoryFilter,
    val label: String,
)

data class AskQuestionCardPresentation(
    val id: UUID,
    val question: String,
    val spiritName: String,
    val spiritId: UUID?,
    val official: Boolean,
    val spiritMetaLine: String,
    val skillTitle: String?,
    val statusLabel: String,
    val isRated: Boolean,
) {
    val canOpenSpiritProfile: Boolean get() = spiritId != null
}

object AskPresentation {
    const val PAGE_TITLE: String = "问艺"
    const val EMPTY_HOME_TITLE: String = "还没有提问"
    const val EMPTY_HOME_MESSAGE: String = "向其他精灵请教一门手艺，它会尽力为你解答。"
    const val EMPTY_HISTORY_TITLE: String = "还没有相关问答"
    const val UNMATCHED_TITLE: String = "暂时没有找到合适的精灵"
    const val UNMATCHED_MESSAGE: String = "可以换一种问法，或者稍后再来问艺。"
    const val SPIRIT_CHAT_UNAVAILABLE: String = "精灵私聊服务暂未接入。"

    val filterOptions: List<AskFilterOption> = listOf(
        AskFilterOption(AskHistoryFilter.ALL, "全部"),
        AskFilterOption(AskHistoryFilter.RATED, "已评价"),
        AskFilterOption(AskHistoryFilter.UNRATED, "待评价"),
    )

    fun card(summary: AskQuestionSummary): AskQuestionCardPresentation {
        val metaParts = buildList {
            add(summary.spiritName)
            if (summary.official) add("官方")
            summary.rankName?.takeIf { it.isNotBlank() }?.let(::add)
        }
        val status = if (summary.rated && !summary.rating.isNullOrBlank()) {
            summary.rating
        } else {
            "待评价"
        }
        return AskQuestionCardPresentation(
            id = summary.id,
            question = summary.question,
            spiritName = summary.spiritName,
            spiritId = summary.spiritId,
            official = summary.official,
            spiritMetaLine = metaParts.joinToString(" · "),
            skillTitle = summary.skillTitle?.takeIf { it.isNotBlank() },
            statusLabel = status,
            isRated = summary.rated,
        )
    }

    fun spiritMetaLine(spiritName: String, official: Boolean, rankName: String?): String =
        buildList {
            add(spiritName)
            if (official) add("官方")
            rankName?.takeIf { it.isNotBlank() }?.let(::add)
        }.joinToString(" · ")

    fun codePointLength(raw: String): Int = raw.codePointCount(0, raw.length)

    /** Truncates input to [maxCodePoints] Unicode code points without splitting surrogate pairs. */
    fun clampInput(raw: String, maxCodePoints: Int = AskQuestionRules.MAX_TEXT_LENGTH): String {
        if (maxCodePoints <= 0) return ""
        val count = codePointLength(raw)
        if (count <= maxCodePoints) return raw
        val endIndex = raw.offsetByCodePoints(0, maxCodePoints)
        return raw.substring(0, endIndex)
    }

    fun canSubmitText(raw: String): Boolean {
        val trimmed = raw.trim()
        val length = codePointLength(trimmed)
        return length in 1..AskQuestionRules.MAX_TEXT_LENGTH
    }

    fun errorCopy(error: AppError): ErrorCopy = ErrorCopy.app(error)
}

sealed interface AskRoute {
    data object ComposeQuestion : AskRoute
    data class Matching(val questionText: String, val attempt: Int = 0) : AskRoute
    data class Answer(val initialQuestion: AskQuestion) : AskRoute
    data class Unmatched(val questionText: String) : AskRoute
    data object AllQuestions : AskRoute
    data class QuestionDetail(val questionId: UUID) : AskRoute
    data class Review(val questionId: UUID) : AskRoute
    data class SpiritProfile(
        val spiritId: UUID,
        val spiritName: String,
        val official: Boolean,
    ) : AskRoute
}

/**
 * Ask tab internal stack.
 * Returning to root bumps [homeRefreshTick] so recent questions reload.
 * Losing the spirit clears every child route.
 */
data class AskHostNavigation(
    val backStack: List<AskRoute> = emptyList(),
    val homeRefreshTick: Int = 0,
) {
    val current: AskRoute? get() = backStack.lastOrNull()
    val isAtRoot: Boolean get() = backStack.isEmpty()

    fun push(route: AskRoute, hasSpirit: Boolean = true): AskHostNavigation {
        if (!hasSpirit) return clearForMissingSpirit()
        if (current == route) return this
        return copy(backStack = backStack + route)
    }

    /** Replaces ComposeQuestion + Matching with the terminal result so back returns to Ask home. */
    fun completeMatching(resultRoute: AskRoute, hasSpirit: Boolean = true): AskHostNavigation {
        if (!hasSpirit) return clearForMissingSpirit()
        val trimmed = backStack.dropLastWhile {
            it is AskRoute.Matching || it is AskRoute.ComposeQuestion
        }
        return copy(backStack = trimmed + resultRoute)
    }

    fun pop(): AskHostNavigation {
        if (backStack.isEmpty()) return this
        val next = backStack.dropLast(1)
        return copy(
            backStack = next,
            homeRefreshTick = if (next.isEmpty()) homeRefreshTick + 1 else homeRefreshTick,
        )
    }

    fun popToRoot(): AskHostNavigation {
        if (backStack.isEmpty()) return this
        return copy(
            backStack = emptyList(),
            homeRefreshTick = homeRefreshTick + 1,
        )
    }

    fun enforceSpiritGate(hasSpirit: Boolean): AskHostNavigation =
        if (hasSpirit) this else clearForMissingSpirit()

    private fun clearForMissingSpirit(): AskHostNavigation =
        if (backStack.isEmpty()) this else copy(backStack = emptyList())
}
