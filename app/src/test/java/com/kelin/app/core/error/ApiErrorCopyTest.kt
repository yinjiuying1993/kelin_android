package com.kelin.app.core.error

import com.kelin.app.data.network.mapper.ApiErrorMapper
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

/**
 * A9-T02. Every server error code maps to AppError, then to Chinese copy.
 * English wire text and request ids stay out of the copy.
 */
class ApiErrorCopyTest {
    private val requestId = "synthetic-request-id"

    private val knownCodes = listOf(
        "DOMAIN_INVALID",
        "UNAUTHENTICATED",
        "FORBIDDEN",
        "NOT_FOUND",
        "CONFLICT",
        "UPLOAD_EXPIRED",
        "INVALID_INPUT",
        "RATE_LIMITED",
        "INTERNAL_ERROR",
        "NOT_IMPLEMENTED",
        "DEPENDENCY_UNAVAILABLE",
        "PROVIDER_TIMEOUT",
        "IDEMPOTENCY_IN_PROGRESS",
        "IDEMPOTENCY_CONFLICT",
        "PACT_ALREADY_ACTIVE",
        "QUOTA_EXCEEDED",
        "MODEL_UNAVAILABLE",
        "ONBOARDING_INCOMPLETE",
        "ONBOARDING_ALREADY_COMPLETED",
        "MODERATION_REJECTED",
        "UPLOAD_NOT_READY",
        "INVALID_CURSOR",
        "MEMORY_NOT_ACTIVE",
        "SPIRIT_NOT_LOST",
        "SPIRIT_NOT_AWAY",
        "SPIRIT_NOT_HOME",
        "RECALL_SOURCE_INVALID",
        "PACT_DAY_CLOSED",
        "PACT_SESSION_ALREADY_SUBMITTED",
        "FRIEND_NOT_ALLOWED",
        "SELF_FRIEND_NOT_ALLOWED",
        "REPORT_NOT_ELIGIBLE",
        "REPORT_LINE_UNAVAILABLE",
        "ACCOUNT_DELETE_PENDING",
        "PACT_QUESTION_ALREADY_ANSWERED",
        "PACT_QUESTION_NOT_FOUND",
        "PROMISE_NOT_ACTIVE",
        "ASR_EMPTY_RESULT",
        "CARD_EMPTY",
        "CARD_TEXT_REJECTED",
        "CARD_VOICE_REJECTED",
        "CARD_IMAGE_REJECTED",
        "VISIT_CARD_CLOSED",
        "NOT_VISIT_HOST",
        "ASK_CLOSED",
        "SPIRIT_UNAVAILABLE",
        "CHART_FAILED",
        "CAST_FAILED",
        "DRAW_FAILED",
    )

    private val englishMessages = listOf(
        "unauthenticated",
        "invalid input",
        "invalid cursor",
        "not found",
        "internal error",
        "forbidden",
        "conflict",
        "dependency unavailable",
        "model unavailable",
        "provider timeout",
        "quota exceeded",
        "rate limited",
        "empty transcription",
        "request failed",
    )

    @Test
    fun everyKnownCodeBecomesChineseCopyWithoutWireText() {
        knownCodes.forEach { code ->
            val error = ApiErrorMapper.map(code, details = null, requestId = requestId)
            val copy = ErrorCopy.app(error)
            val shown = copy.title + copy.message
            assertFalse(shown.contains(requestId))
            assertFalse(shown.contains(code))
            englishMessages.forEach { english ->
                assertFalse("$code leaked $english", shown.contains(english))
            }
            assertTrue(copy.message.isNotBlank())
        }
    }

    @Test
    fun namedCodesUseTheFixedTable() {
        assertEquals(AppError.Unauthenticated, map("UNAUTHENTICATED"))
        assertEquals(AppError.InvalidInput("detail"), map("INVALID_INPUT", field = "detail"))
        assertEquals(AppError.InvalidInput(null), map("DOMAIN_INVALID"))
        assertEquals("正文需要再改一改。", ErrorCopy.app(AppError.InvalidInput("detail")).message)
        assertEquals("检查后再试一次。", ErrorCopy.app(AppError.InvalidInput(null)).message)
        assertEquals(AppError.NotFound, map("NOT_FOUND"))
        assertEquals(AppError.NotFound, map("NOT_VISIT_HOST"))
        assertEquals(AppError.Conflict, map("MEMORY_NOT_ACTIVE"))
        assertEquals(AppError.Conflict, map("PROMISE_NOT_ACTIVE"))
        assertEquals(AppError.TimedOut, map("UPLOAD_EXPIRED"))
        assertEquals(AppError.TimedOut, map("PROVIDER_TIMEOUT"))
        assertEquals(AppError.NetworkUnavailable, map("DEPENDENCY_UNAVAILABLE"))
        assertEquals(AppError.ModelUnavailable, map("MODEL_UNAVAILABLE"))
        assertEquals("它这会儿说不出话", ErrorCopy.app(map("MODEL_UNAVAILABLE")).message)
        assertEquals(ErrorCopy.ASR_EMPTY_RESULT, ErrorCopy.app(map("ASR_EMPTY_RESULT")).message)
        assertEquals("邀请码不对，或不能填自己的", ErrorCopy.app(map("SELF_FRIEND_NOT_ALLOWED")).message)
        assertEquals(AppError.Unknown(requestId), map("FORBIDDEN"))
        assertEquals(AppError.Unknown(requestId), map("REPORT_NOT_ELIGIBLE"))
        assertEquals(AppError.Unknown(requestId), map("SPIRIT_NOT_HOME"))
        assertEquals(AppError.Unknown(requestId), map("NOT_A_REAL_CODE"))
        assertEquals("请稍后再试。", ErrorCopy.app(AppError.Unknown(requestId)).message)
        assertEquals("连不上，房间还在", ErrorCopy.app(AppError.NetworkUnavailable).message)
        assertEquals("说得太短了", ErrorCopy.RECORDING_TOO_SHORT)
        assertEquals(ErrorCopy.TTS_QUOTA_EXCEEDED, "今天先看字吧")
        assertEquals(ErrorCopy.UNRELIABLE_SOURCE, "这件事我还不知道")
        assertEquals(ErrorCopy.SIGHT_REJECTED, ErrorCopy.app(AppError.ModerationRejected).message)
    }

    @Test
    fun quotaUsesKindAndHidesMissingKind() {
        val chat = ApiErrorMapper.map(
            "QUOTA_EXCEEDED",
            buildJsonObject {
                put("quota", "chat")
                put("reset_at", "2026-09-12T16:00:00Z")
            },
            requestId,
        ) as AppError.QuotaExceeded
        assertEquals(QuotaKind.CHAT, chat.kind)
        val chatCopy = ErrorCopy.app(chat, ZoneId.of("Asia/Shanghai"))
        assertEquals("今天先到这里吧", chatCopy.title)
        assertTrue(chatCopy.message.contains("今天的使用次数已经用完。"))
        assertTrue(chatCopy.message.contains("下次重置时间："))

        val asr = ApiErrorMapper.map(
            "QUOTA_EXCEEDED",
            buildJsonObject { put("quota", "asr") },
            requestId,
        )
        assertEquals(ErrorCopy.TTS_QUOTA_EXCEEDED, ErrorCopy.app(asr).message)
        assertEquals(AppError.Unknown(requestId), map("QUOTA_EXCEEDED"))
    }

    private fun map(code: String, field: String? = null): AppError {
        val details = field?.let { buildJsonObject { put("field", it) } }
        return ApiErrorMapper.map(code, details, requestId)
    }
}
