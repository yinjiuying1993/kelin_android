package com.kelin.app.domain.rules

import com.kelin.app.domain.model.FeedEmotionKind
import com.kelin.app.domain.model.FeedKind
import com.kelin.app.domain.model.FeedPayload
import com.kelin.app.domain.model.SpiritStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedSubmissionRulesTest {
    @Test
    fun homeStudyAwayAllowFoodKnowledgeEmotionButNotPromise() {
        for (status in listOf(SpiritStatus.HOME, SpiritStatus.STUDY, SpiritStatus.AWAY)) {
            assertTrue(FeedSubmissionRules.allows(FeedKind.FOOD, status))
            assertTrue(FeedSubmissionRules.allows(FeedKind.KNOWLEDGE, status))
            assertTrue(FeedSubmissionRules.allows(FeedKind.EMOTION, status))
            assertFalse(FeedSubmissionRules.allows(FeedKind.PROMISE, status))
        }
    }

    @Test
    fun lostBlocksAllFeedKindsUntilRecallTask() {
        for (kind in FeedKind.entries) {
            assertFalse(FeedSubmissionRules.allows(kind, SpiritStatus.LOST))
        }
        assertFalse(LostPresentationRules.allowsKnowledgeOrEmotionFeed(SpiritStatus.LOST))
        assertTrue(LostPresentationRules.allowsFoodRecallEntry(SpiritStatus.LOST))
    }

    @Test
    fun validatesKnowledgeAndEmotionBounds() {
        assertEquals("笔记", FeedSubmissionRules.validateKnowledgeText(" 笔记 "))
        assertTrue(runCatching { FeedSubmissionRules.validateKnowledgeText("") }.isFailure)
        assertTrue(
            runCatching {
                FeedSubmissionRules.validateKnowledgeText("啊".repeat(10_001))
            }.isFailure,
        )
        assertNull(FeedSubmissionRules.validateEmotionNote("  "))
        assertEquals("面试", FeedSubmissionRules.validateEmotionNote(" 面试 "))
        assertTrue(
            runCatching {
                FeedSubmissionRules.validateEmotionNote("啊".repeat(201))
            }.isFailure,
        )
        val emotion = FeedSubmissionRules.validate(
            FeedPayload.Emotion(FeedEmotionKind.HAPPY, note = "  "),
        ) as FeedPayload.Emotion
        assertNull(emotion.note)
        assertEquals("happy", FeedSubmissionRules.emotionWire(FeedEmotionKind.HAPPY))
    }

    @Test
    fun sightIsNotASubmitKind() {
        assertFalse(FeedSubmissionRules.v1SubmitKinds.any { it.name.equals("SIGHT", true) })
        assertEquals(
            setOf(FeedKind.FOOD, FeedKind.KNOWLEDGE, FeedKind.EMOTION),
            FeedSubmissionRules.v1SubmitKinds,
        )
    }
}
