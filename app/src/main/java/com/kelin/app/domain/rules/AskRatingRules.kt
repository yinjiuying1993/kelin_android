package com.kelin.app.domain.rules

/** The three rating labels. The client does not turn them into points. */
enum class AskRatingChoice(val wireName: String) {
    UNSATISFIED("不满意"),
    SATISFIED("满意"),
    VERY_SATISFIED("非常满意"),
    ;

    companion object {
        fun fromWire(name: String): AskRatingChoice? = entries.firstOrNull { it.wireName == name }
    }
}
