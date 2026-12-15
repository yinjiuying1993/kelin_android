package com.kelin.app.feature.craft

import com.kelin.app.domain.model.CraftCreateDraft
import com.kelin.app.domain.model.CraftSkillDetail
import com.kelin.app.domain.model.CraftSkillSummary
import com.kelin.app.domain.rules.CraftPresentationRules
import java.net.URI
import java.util.UUID

object CraftDetailPresentation {
    const val PAGE_TITLE: String = "技能详情"
    const val BACK_TITLE: String = "传艺"
    const val SAVE: String = "保存修改"
    const val SAVED: String = "已同步至灵体"
    const val DELETE: String = "删除"
    const val DELETE_TITLE: String = "删除这门本事？"
    const val DELETE_MESSAGE: String = "删掉后，新的问题不再找到它。已经帮过的次数还留着。"
    const val CANCEL: String = "取消"
    const val MAKE_PUBLIC: String = "放归公域"
    const val MAKE_PRIVATE: String = "收回秘传"
    const val SELF_TEST: String = "自测效果"
    const val BACK: String = "返回"
    const val LOADING: String = "正在加载…"
    const val OFFLINE_BLOCK: String = "连不上时不能改本事。"
    const val RESONANCE_QUOTE: String = "这门本事已写入，可在问艺里被找到。"
    const val OWNER_SCOPE_TITLE: String = "只给主人看 · 传艺秘卷"
    const val OWNER_SCOPE_TRAILING: String = "私密心流"
    const val KEYWORDS_HINT: String = "当灵体听到相似情境提问时，将触发此心法："
    const val ADD_KEYWORD: String = "添加关键词"
    const val ADD_KEYWORD_PLACEHOLDER: String = "如：路面积水"
    const val TEACHING_TITLE: String = "传艺心诀"
    const val TEACHING_SUBTITLE: String = "可自由增删细节"
    const val TEACHING_PLACEHOLDER: String = "在此输入灵体感知此法时的核心思路..."
    const val REFERENCE_TITLE: String = "参考来源"
    const val REFERENCE_SUBTITLE: String = "灵修底本"
    const val REFERENCE_LINK_LABEL: String = "参考链接"

    fun skillCode(id: UUID): String = id.toString().lowercase().take(8)

    fun nextRankTitle(skill: CraftSkillSummary): String =
        if (skill.atMaxRank) {
            skill.rankName?.takeIf { it.isNotBlank() } ?: "已满阶"
        } else {
            "下一阶"
        }

    fun nextRankPoints(skill: CraftSkillSummary): Int =
        skill.points + (skill.pointsToNext ?: 0)

    fun rankProgress(skill: CraftSkillSummary): Float {
        if (skill.atMaxRank) return 1f
        val target = nextRankPoints(skill)
        if (target <= 0) return 0f
        return (skill.points.toFloat() / target.toFloat()).coerceIn(0f, 1f)
    }

    fun nextRankBadge(skill: CraftSkillSummary): String =
        if (skill.atMaxRank) {
            "已满阶"
        } else {
            "下阶段：${nextRankTitle(skill)} (差 ${skill.pointsToNext ?: 0})"
        }

    fun recentTaughtLine(updatedAt: String): String =
        "最近传艺 ${CraftPresentationRules.lastTaughtLabel(updatedAt)}"

    fun referenceHost(url: String?): String? =
        url?.trim()?.takeIf { it.isNotEmpty() }?.let { raw ->
            runCatching { URI(raw).host?.takeIf { it.isNotBlank() } }.getOrNull() ?: raw
        }
}

data class CraftSelfTestContext(
    val craftId: UUID?,
    val skillTitle: String,
    val keywords: List<String>,
    val teachingNotes: String,
    val isPublic: Boolean,
    val spiritName: String,
) {
    val keywordCount: Int get() = keywords.size

    val descriptionCharCount: Int get() = teachingNotes.trim().length

    val visibilityLabel: String get() = if (isPublic) "默认公开" else "暂留私密"

    val quickPrompts: List<String>
        get() = if (keywords.isNotEmpty()) {
            keywords.take(3)
        } else {
            listOf("试着问一句相关的问题", "边界情况怎么接")
        }

    companion object {
        fun fromDetail(detail: CraftSkillDetail, spiritName: String): CraftSelfTestContext =
            CraftSelfTestContext(
                craftId = detail.skill.id,
                skillTitle = detail.skill.title,
                keywords = detail.keywords,
                teachingNotes = detail.description,
                isPublic = detail.skill.isPublic,
                spiritName = spiritName,
            )

        fun fromDraft(draft: CraftCreateDraft, spiritName: String): CraftSelfTestContext {
            val lines = draft.keywords
                .lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toList()
            return CraftSelfTestContext(
                craftId = null,
                skillTitle = draft.title.trim().ifEmpty { "未命名本事" },
                keywords = lines,
                teachingNotes = draft.description,
                isPublic = true,
                spiritName = spiritName,
            )
        }
    }
}

object CraftSelfTestPresentation {
    const val PAGE_TITLE: String = "技能自测"
    const val BACK_TITLE: String = "传授"
    const val FINISH: String = "完成自测"
    const val SANDBOX_TITLE: String = "模拟推演沙盒"
    const val SANDBOX_BADGE: String = "草稿生效中"
    const val SANDBOX_BODY: String =
        "当前仅依你刚才填写的关键词与详细描述作答，不计入正式问答历史与积分。"
    const val GREETING_SUFFIX: String = "· 技能推演中"
    const val GREETING_BODY: String =
        "我已经记下了找我的词。你可以试着问我一句，看看我能不能接住、以及答得准不准。"
    const val QUICK_PROMPTS_TITLE: String = "快速测试预设提问:"
    const val USER_LABEL: String = "你 (模拟提问)"
    const val PLACEHOLDER: String = "输入模拟问题测试匹配效果..."
    const val SEND: String = "发送"
    const val CLEAR: String = "清空重测"
    const val TUNE: String = "微调描述"
    const val BACK: String = "返回"
    const val ENGINE_STARTING: String = "正在准备自测…"
    const val ENGINE_SENDING: String = "推演中…"
    const val ENGINE_READY: String = "推演引擎就绪"
}

object CraftRedeemPresentation {
    const val PAGE_TITLE: String = "积分与兑换"
    const val BACK: String = "返回"
    const val RETRY: String = "重试"
    const val HERO_TITLE: String = "当前累计总积分"
    const val HERO_BADGE: String = "全技艺沉淀"
    const val DOLL_SECTION_TITLE: String = "关于实物玩偶"
    const val DOLL_BADGE: String = "孤本相赠"
    const val DOLL_BANNER_TITLE: String = "手作温存 · 灵息具象"
    const val DOLL_BANNER_SUBTITLE: String = "由手作工坊寄出"
    const val DOLL_BULLET_1: String =
        "兑付寄赠一只随机形态玩偶，由手作工坊逐一缝缀寄出，不可指定具体款式。"
    const val DOLL_BULLET_2: String =
        "兑付完成后积分不减少，羁绊记录与数值永久留存。"
    const val CHANNEL_TITLE: String = "兑付资格通道"
    const val CHANNEL_GUIDE_TITLE: String = "通道指引"
    const val WORKING_HOURS: String = "客服工作时辰：辰时至酉时 (09:00 - 18:00)"
    const val BOUNDARY_NOTE: String =
        "不提供购买积分、转让积分的入口。相处与传艺获得的认可，不可转赠，仅属于你与寄灵。"
    const val DOLL_HINT: String =
        "满 1000 分可联系客服兑付玩偶。资格与是否已兑付只看服务端返回。"

    fun heroFootnote(threshold: Int): String =
        "累积满 $threshold 分后，可获得寄灵玩偶兑付资格。相伴与传艺的每分心意皆在此凝结。"

    fun channelGuideBody(threshold: Int): String =
        "满 $threshold 分后开启联系客服兑付通道。本界面无商城、无支付、无款式选择，仅作一对一工坊交接。"
}
