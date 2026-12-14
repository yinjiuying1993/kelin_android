package com.kelin.app.feature.settings

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.core.session.SessionSnapshotReader
import com.kelin.app.data.settings.SettingsService
import com.kelin.app.data.social.FriendService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

internal object SettingsPresentationRules {
    const val TITLE = "设置"
    const val FEEDBACK_TITLE = "意见箱"
    const val OFFLINE_BANNER = "连不上，房间还在"
    const val FOOTER_COPY = "相处，会在身上留下痕迹"
    const val FEEDBACK_PLACEHOLDER = "想说的写在这里"
    const val FEEDBACK_SUCCESS = "收到了"
    const val FEEDBACK_MAX_SCALARS = 1000

    fun unicodeScalarLength(text: String): Int {
        val trimmed = text.trim()
        return trimmed.codePointCount(0, trimmed.length)
    }

    fun canSubmitFeedback(text: String, isSubmitting: Boolean): Boolean {
        if (isSubmitting) return false
        val len = unicodeScalarLength(text)
        return len in 1..FEEDBACK_MAX_SCALARS
    }

    fun feedbackErrorCopy(error: AppError): Pair<String, Boolean> = when (error) {
        AppError.ModerationRejected -> "这句话不能发" to true
        is AppError.InvalidInput -> "字数需要在 1 到 1000 之间" to false
        AppError.RateLimited, AppError.IdempotencyInProgress -> "稍后再试一次" to false
        AppError.Unauthenticated -> "需要重新连接" to false
        AppError.IdempotencyConflict -> "没送出，再试一次" to false
        else -> "连不上，再试一次" to false
    }
}

internal data class SettingsUiState(
    val visitOn: Boolean = true,
    val friendCount: Int = 0,
    val isUpdatingVisitOn: Boolean = false,
    val isClearingMemories: Boolean = false,
    val isDeletingAccount: Boolean = false,
    val bannerMessage: String? = null,
    val feedbackSubmitting: Boolean = false,
    val feedbackNotice: String? = null,
    val feedbackNoticeIsDanger: Boolean = false,
)

internal class SettingsController(
    private val session: SessionSnapshotReader,
    private val settingsService: SettingsService,
    private val friendService: FriendService,
    private val onBootstrapRefresh: () -> Unit,
) {
    private val _state = MutableStateFlow(
        SettingsUiState(
            visitOn = session.snapshot?.preferences?.visitOn ?: true,
        ),
    )
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    private var feedbackClientId: UUID = UUID.randomUUID()

    suspend fun refreshFriendCount(isOffline: Boolean) {
        if (isOffline) return
        try {
            var cursor: String? = null
            var total = 0
            while (total < 500) {
                val page = friendService.list(cursor = cursor, limit = 30)
                total += page.items.size
                if (!page.hasMore || page.nextCursor.isNullOrBlank()) break
                cursor = page.nextCursor
            }
            _state.update { it.copy(friendCount = total) }
        } catch (_: Throwable) {
            // Keep last known friend count silently.
        }
    }

    suspend fun toggleVisitOn(enabled: Boolean, isOffline: Boolean) {
        if (isOffline) {
            _state.update { it.copy(bannerMessage = SettingsPresentationRules.OFFLINE_BANNER) }
            return
        }
        val previous = _state.value.visitOn
        val expectedVersion = session.snapshotVersion
        _state.update { it.copy(visitOn = enabled, isUpdatingVisitOn = true, bannerMessage = null) }
        try {
            settingsService.updateVisitOn(
                clientId = UUID.randomUUID(),
                expectedVersion = expectedVersion,
                visitOn = enabled,
            )
            _state.update { it.copy(isUpdatingVisitOn = false) }
            onBootstrapRefresh()
        } catch (error: ApiRequestException) {
            _state.update {
                it.copy(
                    visitOn = previous,
                    isUpdatingVisitOn = false,
                    bannerMessage = ErrorCopy.app(error.error).message,
                )
            }
        } catch (_: Throwable) {
            _state.update {
                it.copy(
                    visitOn = previous,
                    isUpdatingVisitOn = false,
                    bannerMessage = SettingsPresentationRules.OFFLINE_BANNER,
                )
            }
        }
    }

    suspend fun clearAllMemories(isOffline: Boolean) {
        if (isOffline) {
            _state.update { it.copy(bannerMessage = SettingsPresentationRules.OFFLINE_BANNER) }
            return
        }
        _state.update { it.copy(isClearingMemories = true, bannerMessage = null) }
        try {
            settingsService.clearAllMemories(clientId = UUID.randomUUID())
            _state.update { it.copy(isClearingMemories = false, bannerMessage = "已清除全部记忆") }
            onBootstrapRefresh()
        } catch (error: ApiRequestException) {
            _state.update {
                it.copy(isClearingMemories = false, bannerMessage = ErrorCopy.app(error.error).message)
            }
        } catch (_: Throwable) {
            _state.update {
                it.copy(isClearingMemories = false, bannerMessage = SettingsPresentationRules.OFFLINE_BANNER)
            }
        }
    }

    suspend fun deleteAccount(isOffline: Boolean) {
        if (isOffline) {
            _state.update { it.copy(bannerMessage = SettingsPresentationRules.OFFLINE_BANNER) }
            return
        }
        _state.update { it.copy(isDeletingAccount = true, bannerMessage = null) }
        try {
            settingsService.deleteAccount(clientId = UUID.randomUUID())
            _state.update { it.copy(isDeletingAccount = false, bannerMessage = "注销请求已提交") }
            onBootstrapRefresh()
        } catch (error: ApiRequestException) {
            _state.update {
                it.copy(isDeletingAccount = false, bannerMessage = ErrorCopy.app(error.error).message)
            }
        } catch (_: Throwable) {
            _state.update {
                it.copy(isDeletingAccount = false, bannerMessage = SettingsPresentationRules.OFFLINE_BANNER)
            }
        }
    }

    fun clearFeedbackNotice() {
        _state.update { it.copy(feedbackNotice = null, feedbackNoticeIsDanger = false) }
    }

    suspend fun submitFeedback(rawText: String, isOffline: Boolean): Boolean {
        val trimmed = rawText.trim()
        val len = SettingsPresentationRules.unicodeScalarLength(trimmed)
        if (len !in 1..SettingsPresentationRules.FEEDBACK_MAX_SCALARS) {
            _state.update {
                it.copy(feedbackNotice = "字数需要在 1 到 1000 之间", feedbackNoticeIsDanger = false)
            }
            return false
        }
        if (isOffline) {
            _state.update {
                it.copy(feedbackNotice = "连不上，再试一次", feedbackNoticeIsDanger = false)
            }
            return false
        }
        _state.update { it.copy(feedbackSubmitting = true, feedbackNotice = null) }
        return try {
            settingsService.submitFeedback(clientId = feedbackClientId, text = trimmed)
            feedbackClientId = UUID.randomUUID()
            _state.update {
                it.copy(
                    feedbackSubmitting = false,
                    feedbackNotice = SettingsPresentationRules.FEEDBACK_SUCCESS,
                    feedbackNoticeIsDanger = false,
                )
            }
            true
        } catch (error: ApiRequestException) {
            if (error.error == AppError.IdempotencyConflict) {
                feedbackClientId = UUID.randomUUID()
            }
            val (msg, isDanger) = SettingsPresentationRules.feedbackErrorCopy(error.error)
            _state.update {
                it.copy(
                    feedbackSubmitting = false,
                    feedbackNotice = msg,
                    feedbackNoticeIsDanger = isDanger,
                )
            }
            false
        } catch (_: Throwable) {
            _state.update {
                it.copy(
                    feedbackSubmitting = false,
                    feedbackNotice = "连不上，再试一次",
                    feedbackNoticeIsDanger = false,
                )
            }
            false
        }
    }
}
