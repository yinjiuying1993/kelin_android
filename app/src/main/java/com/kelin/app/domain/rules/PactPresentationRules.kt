package com.kelin.app.domain.rules

import com.kelin.app.domain.model.PactPhase
import com.kelin.app.domain.model.PactPublic
import com.kelin.app.domain.model.PactSessionResource
import com.kelin.app.domain.model.PactTheme
import com.kelin.app.domain.model.SpiritStatus

object PactPresentationRules {
    const val title: String = "共学"
    const val createLabel: String = "开始共学"
    const val sessionLabel: String = "今日三题"
    const val answerLabel: String = "提交回答"
    const val skipLabel: String = "今天不学了"
    const val skipConfirmTitle: String = "今天不学了？"
    const val skipConfirmMessage: String = "完整度会下降，但不会伤害关系。"

    fun themeTitle(theme: PactTheme): String = when (theme) {
        PactTheme.INTERVIEW -> "面试"
        PactTheme.NOTES -> "笔记"
    }

    fun phaseTitle(phase: PactPhase): String = when (phase) {
        PactPhase.UNSIGNED -> "未开始"
        PactPhase.ACTIVE -> "进行中"
        PactPhase.TODAY_COMPLETED -> "今日已完成"
        PactPhase.COMPLETED -> "本周已完成"
    }

    fun canCreate(
        status: SpiritStatus?,
        pact: PactPublic?,
        isOffline: Boolean,
        isMutating: Boolean,
    ): Boolean {
        if (isOffline || isMutating || status == null) return false
        if (!PactSubmissionRules.allowsPactActions(status)) return false
        val phase = PactSubmissionRules.phase(pact, todaySession = null)
        return phase == PactPhase.UNSIGNED || phase == PactPhase.COMPLETED
    }

    fun canOpenSession(
        status: SpiritStatus?,
        pact: PactPublic?,
        todaySession: PactSessionResource?,
        isOffline: Boolean,
        isMutating: Boolean,
    ): Boolean {
        if (isOffline || isMutating || status == null || pact == null) return false
        if (!PactSubmissionRules.allowsPactActions(status)) return false
        return PactSubmissionRules.phase(pact, todaySession) == PactPhase.ACTIVE &&
            todaySession == null
    }

    fun canAnswer(
        status: SpiritStatus?,
        pact: PactPublic?,
        todaySession: PactSessionResource?,
        answeredCount: Int,
        isOffline: Boolean,
        isMutating: Boolean,
    ): Boolean {
        if (isOffline || isMutating || status == null || pact == null || todaySession == null) {
            return false
        }
        if (!PactSubmissionRules.allowsPactActions(status)) return false
        if (PactSubmissionRules.phase(pact, todaySession) != PactPhase.ACTIVE) return false
        return PactSubmissionRules.questionAt(todaySession, answeredCount) != null
    }

    fun canSkip(
        status: SpiritStatus?,
        pact: PactPublic?,
        todaySession: PactSessionResource?,
        isOffline: Boolean,
        isMutating: Boolean,
    ): Boolean {
        if (isOffline || isMutating || status == null || pact == null) return false
        if (!PactSubmissionRules.allowsPactActions(status)) return false
        return PactSubmissionRules.phase(pact, todaySession) == PactPhase.ACTIVE
    }
}
