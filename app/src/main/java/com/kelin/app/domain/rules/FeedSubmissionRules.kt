package com.kelin.app.domain.rules

import com.kelin.app.domain.model.FeedEmotionKind
import com.kelin.app.domain.model.FeedKind
import com.kelin.app.domain.model.FeedPayload
import com.kelin.app.domain.model.SpiritStatus

/**
 * A7-T01: food / knowledge / emotion create facts only.
 * Promise → A7-T02; recall food when lost → A7-T04; sight never.
 */
object FeedSubmissionRules {
    const val KNOWLEDGE_MIN: Int = 1
    const val KNOWLEDGE_MAX: Int = 10_000
    const val EMOTION_NOTE_MAX: Int = 200

    /** Kinds this task may submit. */
    val v1SubmitKinds: Set<FeedKind> = setOf(
        FeedKind.FOOD,
        FeedKind.KNOWLEDGE,
        FeedKind.EMOTION,
    )

    fun allows(
        kind: FeedKind,
        status: SpiritStatus,
    ): Boolean {
        if (kind !in v1SubmitKinds) return false
        if (status == SpiritStatus.LOST) return false
        return when (kind) {
            FeedKind.FOOD -> true
            FeedKind.KNOWLEDGE, FeedKind.EMOTION -> true
            FeedKind.PROMISE -> false
        }
    }

    fun validate(payload: FeedPayload): FeedPayload = when (payload) {
        FeedPayload.Food -> payload
        is FeedPayload.Knowledge -> FeedPayload.Knowledge(validateKnowledgeText(payload.text))
        is FeedPayload.Emotion -> FeedPayload.Emotion(
            kind = payload.kind,
            note = validateEmotionNote(payload.note),
        )
        is FeedPayload.Promise -> error("use PromiseSubmissionRules for promise create")
    }

    fun validateKnowledgeText(raw: String): String {
        val text = raw.trim()
        require(text.length in KNOWLEDGE_MIN..KNOWLEDGE_MAX) {
            "knowledge text must be $KNOWLEDGE_MIN–$KNOWLEDGE_MAX chars"
        }
        return text
    }

    fun validateEmotionNote(raw: String?): String? {
        if (raw == null) return null
        val note = raw.trim()
        if (note.isEmpty()) return null
        require(note.length <= EMOTION_NOTE_MAX) {
            "emotion note must be ≤ $EMOTION_NOTE_MAX chars"
        }
        return note
    }

    fun kindOf(payload: FeedPayload): FeedKind = when (payload) {
        FeedPayload.Food -> FeedKind.FOOD
        is FeedPayload.Knowledge -> FeedKind.KNOWLEDGE
        is FeedPayload.Emotion -> FeedKind.EMOTION
        is FeedPayload.Promise -> FeedKind.PROMISE
    }

    fun emotionWire(kind: FeedEmotionKind): String = when (kind) {
        FeedEmotionKind.CALM -> "calm"
        FeedEmotionKind.HAPPY -> "happy"
        FeedEmotionKind.TIRED -> "tired"
        FeedEmotionKind.ANXIOUS -> "anxious"
        FeedEmotionKind.ANGRY -> "angry"
    }

    fun emotionTitle(kind: FeedEmotionKind): String = when (kind) {
        FeedEmotionKind.CALM -> "平静"
        FeedEmotionKind.HAPPY -> "开心"
        FeedEmotionKind.TIRED -> "疲惫"
        FeedEmotionKind.ANXIOUS -> "焦虑"
        FeedEmotionKind.ANGRY -> "生气"
    }
}
