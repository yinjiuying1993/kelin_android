package com.kelin.app.core.error

import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Fixed Chinese copy for recoverable surfaces.
 * Room offline / retry strings match `0_kelin/3_ui/04_states_and_acceptance.md`.
 * [app] is the single table from [AppError] (A9-T02). Wire English is not shown.
 */
data class ErrorCopy(
    val title: String,
    val message: String,
    val recoveryActionTitle: String? = null,
) {
    companion object {
        const val ASR_EMPTY_RESULT: String = "没听清，再说一次"
        const val RECORDING_TOO_SHORT: String = "说得太短了"
        const val TTS_QUOTA_EXCEEDED: String = "今天先看字吧"
        const val UNRELIABLE_SOURCE: String = "这件事我还不知道"
        const val SIGHT_REJECTED: String = "这件它收不下"

        private val resetFormatter: DateTimeFormatter =
            DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT)
                .withLocale(Locale.CHINA)

        fun app(error: AppError, zoneId: ZoneId = ZoneId.systemDefault()): ErrorCopy =
            when (error) {
                AppError.Unauthenticated -> ErrorCopy(
                    title = "需要重新连接",
                    message = "身份已失效，请重新进入。",
                    recoveryActionTitle = "重新进入",
                )
                AppError.NetworkUnavailable -> RoomErrorCopy.offline
                AppError.TimedOut -> ErrorCopy(
                    title = "等得有点久",
                    message = "这次没有及时回应。",
                    recoveryActionTitle = "再试一次",
                )
                is AppError.InvalidInput -> ErrorCopy(
                    title = "内容不太对",
                    message = error.field?.let(CraftWriteInvalidField::fromApi)?.hint
                        ?: "检查后再试一次。",
                    recoveryActionTitle = null,
                )
                AppError.AskClosed -> ErrorCopy(
                    title = "这场问艺已结束",
                    message = "已经评过分，不能再追问。",
                    recoveryActionTitle = null,
                )
                AppError.InvalidCursor -> ErrorCopy(
                    title = "记录位置失效",
                    message = "从最新一页重新看。",
                    recoveryActionTitle = "重新加载",
                )
                is AppError.PermissionDenied -> ErrorCopy(
                    title = "还没有权限",
                    message = "请在系统设置中允许这项功能。",
                    recoveryActionTitle = "去设置",
                )
                AppError.RateLimited, AppError.IdempotencyInProgress -> ErrorCopy(
                    title = "操作太快了",
                    message = "稍等一会儿再试。",
                    recoveryActionTitle = null,
                )
                is AppError.QuotaExceeded -> ErrorCopy(
                    title = "今天先到这里吧",
                    message = quotaMessage(error, zoneId),
                    recoveryActionTitle = null,
                )
                AppError.AsrEmptyResult -> ErrorCopy(
                    title = "没听清",
                    message = ASR_EMPTY_RESULT,
                    recoveryActionTitle = null,
                )
                AppError.ModelUnavailable -> ErrorCopy(
                    title = "暂时没有回应",
                    message = "它这会儿说不出话",
                    recoveryActionTitle = "再试一次",
                )
                AppError.ModerationRejected -> ErrorCopy(
                    title = "没有收下",
                    message = SIGHT_REJECTED,
                    recoveryActionTitle = null,
                )
                AppError.ChartFailed, AppError.CastFailed -> ErrorCopy(
                    title = "这次没排出来",
                    message = "这次没排出来",
                    recoveryActionTitle = "再试一次",
                )
                AppError.DrawFailed -> ErrorCopy(
                    title = "这次没抽出来",
                    message = "这次没抽出来",
                    recoveryActionTitle = "再试一次",
                )
                AppError.NotFound -> ErrorCopy(
                    title = "没有找到",
                    message = "这项内容可能已经不存在。",
                    recoveryActionTitle = null,
                )
                AppError.Conflict -> ErrorCopy(
                    title = "内容已经变化",
                    message = "刷新后再试一次。",
                    recoveryActionTitle = "刷新",
                )
                AppError.SelfFriendNotAllowed -> ErrorCopy(
                    title = "不能加自己",
                    message = "邀请码不对，或不能填自己的",
                    recoveryActionTitle = null,
                )
                AppError.AccountDeletePending -> ErrorCopy(
                    title = "注销已在进行",
                    message = "账号正在删除，不要换一次再提。",
                    recoveryActionTitle = null,
                )
                AppError.SpiritNotLost -> ErrorCopy(
                    title = "现在不用找回",
                    message = "它还在，不用叫它回来。",
                    recoveryActionTitle = null,
                )
                AppError.SpiritNotAway -> ErrorCopy(
                    title = "它已经在家",
                    message = "它已经回来了。",
                    recoveryActionTitle = null,
                )
                AppError.RecallSourceInvalid -> ErrorCopy(
                    title = "这次带不回来",
                    message = "这次叫不回来。",
                    recoveryActionTitle = null,
                )
                AppError.IdempotencyConflict -> ErrorCopy(
                    title = "这次请求对不上",
                    message = "同一操作换了内容，稍后再试。",
                    recoveryActionTitle = null,
                )
                AppError.CardTextRejected -> ErrorCopy(
                    title = "这句不能带去",
                    message = "这句不能带去",
                    recoveryActionTitle = null,
                )
                AppError.CardVoiceRejected -> ErrorCopy(
                    title = "这段语音不能带去",
                    message = "这段语音不能带去",
                    recoveryActionTitle = null,
                )
                AppError.CardImageRejected -> ErrorCopy(
                    title = "这张图不能带去",
                    message = "这张图不能带去",
                    recoveryActionTitle = null,
                )
                AppError.VisitCardClosed -> ErrorCopy(
                    title = "这张卡不能再改",
                    message = "官方来访不能回，已经回家的行程也不要改。",
                    recoveryActionTitle = null,
                )
                AppError.Decoding -> ErrorCopy(
                    title = "暂时无法显示",
                    message = "收到的内容无法识别。",
                    recoveryActionTitle = "再试一次",
                )
                AppError.Cancelled -> ErrorCopy(
                    title = "已取消",
                    message = "这次操作没有继续。",
                    recoveryActionTitle = null,
                )
                is AppError.Unknown -> ErrorCopy(
                    title = "出了点问题",
                    message = "请稍后再试。",
                    recoveryActionTitle = "再试一次",
                )
            }

        private fun quotaMessage(error: AppError.QuotaExceeded, zoneId: ZoneId): String {
            val base = if (error.kind == QuotaKind.TTS || error.kind == QuotaKind.ASR) {
                TTS_QUOTA_EXCEEDED
            } else {
                "今天的使用次数已经用完。"
            }
            val resetAt = error.resetAt ?: return base
            val formatted = resetFormatter.format(resetAt.atZone(zoneId))
            return "$base 下次重置时间：$formatted"
        }
    }
}

object RoomErrorCopy {
    val offline = ErrorCopy(
        title = "连不上",
        message = "连不上，房间还在",
        recoveryActionTitle = "再试一次",
    )

    val bootstrapFailed = ErrorCopy(
        title = "连不上",
        message = "连不上，再试一次",
        recoveryActionTitle = "再试一次",
    )

    val emptyNoSpirit = ErrorCopy(
        title = "还没有精灵",
        message = "先孵化一枚蛋，房间才会亮起来。",
        recoveryActionTitle = "开始孵化",
    )
}

/**
 * Memory empty / offline / error copy (A5-T05).
 * Strings from `0_kelin/3_ui/04_states_and_acceptance.md` + iOS S07.
 */
object MemoryErrorCopy {
    fun empty(spiritName: String): ErrorCopy {
        val name = spiritName.trim().ifEmpty { "它" }
        return ErrorCopy(
            title = "还没有刻痕",
            message = "与${name}日常对话后，会逐渐在身上留下相处的记忆与痕迹。",
            recoveryActionTitle = "去说一句话",
        )
    }

    val noFilterMatches = ErrorCopy(
        title = "还没有刻痕",
        message = "这个筛选里还没有刻痕",
        recoveryActionTitle = null,
    )

    val offline = RoomErrorCopy.offline

    val offlineClearBlocked = ErrorCopy(
        title = "连不上",
        message = "清空需要联网。",
        recoveryActionTitle = "再试一次",
    )

    val unknown: ErrorCopy = ErrorCopy.app(AppError.Unknown(""))

    fun mutation(error: com.kelin.app.domain.model.MemoryMutationError): ErrorCopy =
        when (error) {
            com.kelin.app.domain.model.MemoryMutationError.InvalidInput ->
                ErrorCopy.app(AppError.InvalidInput(null))
            com.kelin.app.domain.model.MemoryMutationError.OfflineClearBlocked -> offlineClearBlocked
            com.kelin.app.domain.model.MemoryMutationError.Conflict ->
                ErrorCopy.app(AppError.Conflict)
            com.kelin.app.domain.model.MemoryMutationError.NotFound ->
                ErrorCopy.app(AppError.NotFound)
            com.kelin.app.domain.model.MemoryMutationError.NetworkUnavailable ->
                ErrorCopy.app(AppError.NetworkUnavailable)
            com.kelin.app.domain.model.MemoryMutationError.InvalidCursor ->
                ErrorCopy.app(AppError.InvalidCursor)
            com.kelin.app.domain.model.MemoryMutationError.Unknown -> unknown
        }

    fun load(error: com.kelin.app.domain.model.MemoryMutationError): ErrorCopy = mutation(error)
}
