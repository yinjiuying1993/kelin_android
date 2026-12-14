package com.kelin.app.feature.craft

import com.kelin.app.core.error.CraftWriteInvalidField
import com.kelin.app.domain.model.CraftCreateDraft

enum class TeachSkillImpartPhase {
    IDLE,
    TEACHING,
    RECORDING_KEYWORDS,
    COMPLETED,
}

/**
 * Teach-form copy and local draft helpers (A15-T02).
 * Server still validates content; the client only trims / clamps for UX.
 */
object TeachSkillPresentation {
    const val TITLE_LIMIT: Int = 24
    const val PAGE_TITLE: String = "传艺"
    const val TITLE_LABEL: String = "标题"
    const val TITLE_PLACEHOLDER: String = "这门本事叫什么"
    const val KEYWORDS_LABEL: String = "关键词"
    const val KEYWORDS_PLACEHOLDER: String = "一行写一个，写别人提问里会出现的说法"
    const val KEYWORDS_HINT: String = "问艺匹配时只看标题和这些词，不会读详细描述。写清楚会被怎么问到"
    const val DETAIL_LABEL: String = "详细描述"
    const val DETAIL_PLACEHOLDER: String = "写清怎么做，以及做到什么算对"
    const val LINKS_LABEL: String = "参考链接"
    const val LINKS_HINT: String = "可核对的来源，没有可以不填"
    const val PRIVACY_NOTE: String =
        "未提交的修改留在本页，直到离开本页才丢弃。技能默认公开，问艺时可被提问寻得。"
    const val SELF_TEST: String = "自测效果"
    const val SELF_TEST_HINT: String = "可先发起模拟问答自测匹配与作答效果，以便微调词句"
    const val BACK: String = "返回"

    val emptyDraft: CraftCreateDraft =
        CraftCreateDraft(title = "", keywords = "", description = "", referenceLinks = "")

    fun clampTitle(raw: String): String =
        if (raw.length <= TITLE_LIMIT) raw else raw.take(TITLE_LIMIT)

    fun titleCounter(title: String): String = "${title.length}/$TITLE_LIMIT"

    fun impartButtonTitle(phase: TeachSkillImpartPhase): String = when (phase) {
        TeachSkillImpartPhase.IDLE -> "生成本事"
        TeachSkillImpartPhase.TEACHING -> "正在把它教会..."
        TeachSkillImpartPhase.RECORDING_KEYWORDS -> "正在记下找它的词..."
        TeachSkillImpartPhase.COMPLETED -> "已烙印入灵"
    }

    fun canEdit(phase: TeachSkillImpartPhase): Boolean = phase == TeachSkillImpartPhase.IDLE
}
