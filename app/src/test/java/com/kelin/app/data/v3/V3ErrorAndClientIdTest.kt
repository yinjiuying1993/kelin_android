package com.kelin.app.data.v3

import com.kelin.app.core.error.AppError
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.data.network.mapper.ApiErrorMapper
import com.kelin.app.domain.rules.V3WriteRules
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class V3ErrorAndClientIdTest {
    private val requestId = "synthetic-request-id"
    private val account = UUID.fromString("00000000-0000-4000-8000-0000000000a1")
    private val otherAccount = UUID.fromString("00000000-0000-4000-8000-0000000000a2")

    @Test
    fun craftInvalidFieldBecomesChineseHintWithoutTheWireName() {
        val error = ApiErrorMapper.map(
            "INVALID_INPUT",
            buildJsonObject { put("field", "detail") },
            requestId,
        )
        val copy = ErrorCopy.app(error)
        assertEquals("正文需要再改一改。", copy.message)
        assertFalse(copy.message.contains("detail"))
        assertFalse(copy.message.contains("request failed"))
        assertEquals(
            "标题需要再改一改。",
            ErrorCopy.app(AppError.InvalidInput("title")).message,
        )
        assertEquals(
            "关键词需要再改一改。",
            ErrorCopy.app(AppError.InvalidInput("keywords")).message,
        )
        assertEquals(
            "参考链接需要再改一改。",
            ErrorCopy.app(AppError.InvalidInput("reference_links")).message,
        )
        assertEquals("检查后再试一次。", ErrorCopy.app(AppError.InvalidInput("description")).message)
        assertEquals("检查后再试一次。", ErrorCopy.app(AppError.InvalidInput(null)).message)
    }

    @Test
    fun askClosedAndModerationStayOnTheExistingCopy() {
        val closed = ApiErrorMapper.map("ASK_CLOSED", details = null, requestId = requestId)
        assertEquals(AppError.AskClosed, closed)
        assertEquals("已经评过分，不能再追问。", ErrorCopy.app(closed).message)
        val rejected = ApiErrorMapper.map("MODERATION_REJECTED", details = null, requestId = requestId)
        assertEquals(AppError.ModerationRejected, rejected)
        assertEquals("这件它收不下", ErrorCopy.app(rejected).message)
        assertFalse(ErrorCopy.app(rejected).message.contains(requestId))
    }

    @Test
    fun inProgressRetriesOnlyWhenTheServerSaysRetryable() {
        val inProgress = ApiErrorMapper.map(
            "IDEMPOTENCY_IN_PROGRESS",
            details = null,
            requestId = requestId,
        )
        assertTrue(V3WriteRules.shouldRetryWithSameClientId(inProgress, retryable = true))
        assertFalse(V3WriteRules.shouldRetryWithSameClientId(inProgress, retryable = false))
        assertTrue(V3WriteRules.keepsClientId(AppError.NetworkUnavailable))
        assertTrue(V3WriteRules.keepsClientId(AppError.TimedOut))
        assertTrue(V3WriteRules.keepsClientId(AppError.RateLimited))
        assertFalse(V3WriteRules.keepsClientId(AppError.InvalidInput("title")))
    }

    @Test
    fun clientIdStaysOnTheSameKeyUntilForgotten() {
        val store = V3ClientIdStore()
        val craftId = UUID.fromString("40000000-0000-4000-8000-0000000000c1")
        val first = store.clientId(V3ClientIdStore.CRAFT_CREATE, account)
        assertEquals(first, store.clientId(V3ClientIdStore.CRAFT_CREATE, account))
        val patch = store.clientId(V3ClientIdStore.craftPatch(craftId), account)
        assertTrue(patch != first)
        assertTrue(store.clientId(V3ClientIdStore.ASK_MATCH, account) != first)
        assertTrue(store.clientId(V3ClientIdStore.CRAFT_CREATE, otherAccount) != first)

        store.forget(V3ClientIdStore.CRAFT_CREATE, account)
        assertNull(store.peek(V3ClientIdStore.CRAFT_CREATE, account))
        val next = store.clientId(V3ClientIdStore.CRAFT_CREATE, account)
        assertTrue(next != first)
        assertEquals(patch, store.peek(V3ClientIdStore.craftPatch(craftId), account))
    }
}
