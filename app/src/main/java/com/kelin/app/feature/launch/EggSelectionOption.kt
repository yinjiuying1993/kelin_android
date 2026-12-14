package com.kelin.app.feature.launch

import androidx.compose.ui.graphics.Color
import com.kelin.app.domain.model.EggType

/** Mirrors iOS `EggSelectionOption.swift`. */
internal enum class EggSelectionOption(
    val eggType: EggType,
    val title: String,
    val subtitle: String,
    val hint: String,
    val accentHex: Long,
    val glowAlpha: Float,
) {
    WARM(
        eggType = EggType.WARM,
        title = "暖",
        subtitle = "更愿意靠近",
        hint = "它将以柔和包容的姿态靠近你",
        accentHex = 0xFFF2B86B,
        glowAlpha = 0.20f,
    ),
    COLD(
        eggType = EggType.COLD,
        title = "冷",
        subtitle = "更容易带刺",
        hint = "它习惯保持距离，需要更耐心的回应",
        accentHex = 0xFF73B8D4,
        glowAlpha = 0.20f,
    ),
    VARIABLE(
        eggType = EggType.WILD,
        title = "不定",
        subtitle = "不可预知",
        hint = "随最初的交谈流转，不可预知",
        accentHex = 0xFF8C7CFF,
        glowAlpha = 0.25f,
    ),
    ;

    val accentColor: Color get() = Color(accentHex)

    companion object {
        val DEFAULT: EggSelectionOption = VARIABLE

        fun fromEggType(egg: EggType): EggSelectionOption = when (egg) {
            EggType.WARM -> WARM
            EggType.COLD -> COLD
            EggType.WILD -> VARIABLE
        }
    }
}
