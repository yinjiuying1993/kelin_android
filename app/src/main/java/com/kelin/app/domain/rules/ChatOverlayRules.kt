package com.kelin.app.domain.rules

import com.kelin.app.domain.model.ChatSessionOverlay

/**
 * A7-T05 session overlay derived from outbound text.
 * Overlay rides the next chat turn locally; never becomes a memory list row.
 */
object ChatOverlayRules {
    private val addressPrefixes = listOf("以后叫我", "叫我", "我叫").sortedByDescending { it.length }
    private val forbiddenPrefixes =
        listOf("别再叫我", "不要叫我", "不准叫我", "别叫我", "别再叫", "不要叫")
            .sortedByDescending { it.length }
    private val addressBlockers = listOf("别再", "不要", "不准", "别")
    private val doNotRememberMarkers =
        listOf("不要保存", "忘掉这个", "不要记", "别保存", "别记").sortedByDescending { it.length }
    private val correctionMarkers = listOf("你记错了", "我没说过", "不是叫")

    fun applying(
        content: String,
        current: ChatSessionOverlay,
    ): ChatSessionOverlay {
        var next = current
        val text = content.trim()
        if (isCorrection(text)) {
            next = next.copy(correction = clip(text))
        }
        doNotRememberTopic(text)?.let { topic ->
            next = next.copy(doNotRemember = topic)
        }
        tokenAfter(forbiddenPrefixes, text)?.let { banned ->
            next = next.copy(
                forbiddenAddress = banned,
                address = if (next.address == banned) null else next.address,
            )
        }
        tokenAfter(addressPrefixes, text, addressBlockers)?.let { name ->
            if (name != next.forbiddenAddress) {
                next = next.copy(address = name)
            }
        }
        return next
    }

    /** Hard lock: overlay must not produce memory list rows. */
    fun memoryRows(from: ChatSessionOverlay): List<String> {
        // Intentionally empty — Session Overlay is not a memory page fact.
        return emptyList()
    }

    private fun isCorrection(text: String): Boolean =
        correctionMarkers.any { text.contains(it) }

    private fun doNotRememberTopic(text: String): String? {
        val matched = doNotRememberMarkers.firstOrNull { text.contains(it) } ?: return null
        tokenAfter(listOf(matched), text)?.let { return it }
        val index = text.indexOf(matched)
        if (index <= 0) return "这个"
        val before = text.substring(0, index).trim()
        val topic = before.takeLast(12)
        return topic.ifEmpty { "这个" }
    }

    private fun tokenAfter(
        prefixes: List<String>,
        text: String,
        blockers: List<String> = emptyList(),
    ): String? {
        for (prefix in prefixes) {
            val index = text.indexOf(prefix)
            if (index < 0) continue
            val before = text.substring(0, index)
            if (blockers.any { before.endsWith(it) }) continue
            val after = text.substring(index + prefix.length).trim()
            val token = after.takeWhile { !it.isWhitespace() && it != '，' && it != '。' && it != ',' && it != '.' }
                .trim()
                .take(12)
            if (token.isNotEmpty()) return token
        }
        return null
    }

    private fun clip(text: String): String = text.take(80)
}
