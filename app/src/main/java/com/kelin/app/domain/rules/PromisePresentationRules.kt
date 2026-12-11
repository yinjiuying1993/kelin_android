package com.kelin.app.domain.rules

import com.kelin.app.domain.model.FeedResource
import com.kelin.app.domain.model.PromiseStatus
import com.kelin.app.domain.model.SpiritStatus

/** A7-T02 promise surface copy + enablement. */
object PromisePresentationRules {
    const val title: String = "约定"
    const val createLabel: String = "立约定"
    const val completeLabel: String = "完成约定"
    const val cancelLabel: String = "取消约定"
    const val patchLabel: String = "改约定"

    fun statusTitle(status: PromiseStatus?): String = when (status) {
        PromiseStatus.ACTIVE -> "进行中"
        PromiseStatus.COMPLETED -> "已完成"
        PromiseStatus.CANCELLED -> "已取消"
        null -> "无约定"
    }

    fun canCreate(
        status: SpiritStatus?,
        active: FeedResource?,
        isOffline: Boolean,
        isMutating: Boolean,
    ): Boolean {
        if (isOffline || isMutating || status == null) return false
        if (!PromiseSubmissionRules.allowsCreate(status)) return false
        return !PromiseSubmissionRules.isActive(active)
    }

    fun canCompleteOrCancel(
        status: SpiritStatus?,
        active: FeedResource?,
        isOffline: Boolean,
        isMutating: Boolean,
    ): Boolean {
        if (isOffline || isMutating || status == null) return false
        if (!PromiseSubmissionRules.allowsLifecycle(status)) return false
        return PromiseSubmissionRules.isActive(active)
    }

    fun canPatch(
        status: SpiritStatus?,
        active: FeedResource?,
        isOffline: Boolean,
        isMutating: Boolean,
    ): Boolean = canCompleteOrCancel(status, active, isOffline, isMutating)
}
