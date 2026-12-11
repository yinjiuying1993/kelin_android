package com.kelin.app.domain.rules

import com.kelin.app.domain.model.LifeBand
import com.kelin.app.domain.model.VitalityTone

/**
 * A3-T02: read-only hunger / energy / mood (emotion label) copy.
 * Inputs are already-settled server facts (band or label key / text_status).
 * Never decays values by clock; never paints a fake vitality bar from local math.
 */
object VitalityDisplayRules {
    /** Internal band name for hunger (饱食). */
    fun hungerBandName(band: LifeBand): String = when (band) {
        LifeBand.L4, LifeBand.L3 -> "饱足"
        LifeBand.L2 -> "正常"
        LifeBand.L1 -> "有点饿"
        LifeBand.L0 -> "很饿"
    }

    /** Homepage chip for hunger band; null = do not show a body tag alone. */
    fun hungerHomepageLabel(band: LifeBand): String? = when (band) {
        LifeBand.L4, LifeBand.L3, LifeBand.L2 -> null
        LifeBand.L1 -> "有点饿"
        LifeBand.L0 -> "饿了"
    }

    fun energyBandName(band: LifeBand): String = when (band) {
        LifeBand.L4, LifeBand.L3 -> "精神"
        LifeBand.L2 -> "正常"
        LifeBand.L1 -> "有点困"
        LifeBand.L0 -> "很困"
    }

    fun energyHomepageLabel(band: LifeBand): String? = when (band) {
        LifeBand.L4, LifeBand.L3, LifeBand.L2 -> null
        LifeBand.L1 -> "有点困"
        LifeBand.L0 -> "困了"
    }

    /**
     * Mood is shown via the server primary emotion label, not a numeric bar.
     * Keys mirror server `DISPLAY_LABELS` / emotion algorithm.
     */
    fun emotionDisplayLabel(labelKey: String?): String? {
        if (labelKey.isNullOrBlank()) return null
        return EMOTION_LABELS[labelKey] ?: labelKey
    }

    fun toneForEmotion(labelKey: String?): VitalityTone {
        val key = labelKey?.lowercase().orEmpty()
        return when (key) {
            "hungry", "hungry_and_tired", "slightly_hungry", "饿了", "又饿又困", "有点饿" ->
                VitalityTone.WARM
            "tired", "slightly_tired", "困了", "有点困" ->
                VitalityTone.COLD
            "uneasy", "hurt", "irritated", "low", "不安", "委屈", "烦躁", "低落" ->
                VitalityTone.CAUTION
            "happy", "curious", "close", "satisfied", "开心", "好奇", "亲近", "满足" ->
                VitalityTone.POSITIVE
            else -> VitalityTone.NEUTRAL
        }
    }

    fun toneForHungerBand(band: LifeBand): VitalityTone = when (band) {
        LifeBand.L0 -> VitalityTone.CAUTION
        LifeBand.L1 -> VitalityTone.WARM
        LifeBand.L2, LifeBand.L3, LifeBand.L4 -> VitalityTone.NEUTRAL
    }

    fun toneForEnergyBand(band: LifeBand): VitalityTone = when (band) {
        LifeBand.L0 -> VitalityTone.CAUTION
        LifeBand.L1 -> VitalityTone.COLD
        LifeBand.L2, LifeBand.L3, LifeBand.L4 -> VitalityTone.NEUTRAL
    }

    /**
     * Server `text_status` is sometimes a raw status key; those are not user-facing copy.
     */
    fun userFacingTextStatus(text: String): String = when (text.lowercase()) {
        "home", "away", "study", "lost" -> ""
        else -> text
    }

    private val EMOTION_LABELS: Map<String, String> = mapOf(
        "uneasy" to "不安",
        "hurt" to "委屈",
        "hungry_and_tired" to "又饿又困",
        "hungry" to "饿了",
        "tired" to "困了",
        "irritated" to "烦躁",
        "low" to "低落",
        "missing" to "惦记",
        "happy" to "开心",
        "curious" to "好奇",
        "close" to "亲近",
        "satisfied" to "满足",
        "slightly_hungry" to "有点饿",
        "slightly_tired" to "有点困",
        "calm" to "平静",
    )
}
