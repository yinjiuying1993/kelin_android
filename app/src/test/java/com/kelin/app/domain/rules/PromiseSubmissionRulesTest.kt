package com.kelin.app.domain.rules

import com.kelin.app.domain.model.FeedKind
import com.kelin.app.domain.model.FeedResource
import com.kelin.app.domain.model.FeedResourceStatus
import com.kelin.app.domain.model.PromiseStatus
import com.kelin.app.domain.model.SpiritStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class PromiseSubmissionRulesTest {
    @Test
    fun createOnlyAtHomeAndLifecycleBlockedWhenLost() {
        assertTrue(PromiseSubmissionRules.allowsCreate(SpiritStatus.HOME))
        assertFalse(PromiseSubmissionRules.allowsCreate(SpiritStatus.LOST))
        assertFalse(PromiseSubmissionRules.allowsCreate(SpiritStatus.STUDY))
        assertTrue(PromiseSubmissionRules.allowsLifecycle(SpiritStatus.HOME))
        assertFalse(PromiseSubmissionRules.allowsLifecycle(SpiritStatus.LOST))
        assertTrue(LostPresentationRules.allowsPromiseCreate(SpiritStatus.HOME))
    }

    @Test
    fun validatesCreateAndPatchBounds() {
        val created = PromiseSubmissionRules.validateCreate(
            text = " 一起早起 ",
            remindAt = "2026-09-12T04:00:00Z",
        )
        assertEquals("一起早起", created.text)
        assertEquals("2026-09-12T04:00:00Z", created.remindAt)
        assertTrue(runCatching { PromiseSubmissionRules.validateCreate("", "2026-09-12T04:00:00Z") }.isFailure)
        assertTrue(
            runCatching {
                PromiseSubmissionRules.validateCreate("啊".repeat(501), "2026-09-12T04:00:00Z")
            }.isFailure,
        )
        assertEquals("改一下", PromiseSubmissionRules.validatePatchText(" 改一下 "))
        assertTrue(
            runCatching {
                PromiseSubmissionRules.validatePatchText("啊".repeat(201))
            }.isFailure,
        )
    }

    @Test
    fun activeGateAndPresentation() {
        val active = FeedResource(
            id = UUID.fromString("00000000-0000-4000-8000-000000000070"),
            version = 1,
            kind = FeedKind.PROMISE,
            status = FeedResourceStatus.ACCEPTED,
            promiseStatus = PromiseStatus.ACTIVE,
        )
        assertTrue(PromiseSubmissionRules.isActive(active))
        assertFalse(
            PromisePresentationRules.canCreate(
                status = SpiritStatus.HOME,
                active = active,
                isOffline = false,
                isMutating = false,
            ),
        )
        assertTrue(
            PromisePresentationRules.canCompleteOrCancel(
                status = SpiritStatus.HOME,
                active = active,
                isOffline = false,
                isMutating = false,
            ),
        )
        assertEquals("进行中", PromisePresentationRules.statusTitle(PromiseStatus.ACTIVE))
        assertTrue(runCatching { PromiseSettlementBan.increaseBondOnComplete(0) }.isFailure)
        assertTrue(runCatching { PromiseSettlementBan.markCompletedLocally() }.isFailure)
    }
}
