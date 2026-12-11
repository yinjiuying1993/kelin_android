package com.kelin.app.domain.rules

import com.kelin.app.domain.model.SpiritStatus

/**
 * Chat composer gate from server presence (A7-T05).
 * Home: normal companion composer.
 * Study: short presence line only (求知短回应).
 * Away: destination line only (串门只说明去向).
 * Lost: recall guide (A7-T06).
 */
object ChatPresenceRules {
    fun allowsNormalChat(status: SpiritStatus): Boolean = status == SpiritStatus.HOME

    fun showsPresenceOnlyComposer(status: SpiritStatus): Boolean =
        status == SpiritStatus.STUDY || status == SpiritStatus.AWAY

    fun line(forStatus: SpiritStatus): String? = when (forStatus) {
        SpiritStatus.STUDY -> "它在学。"
        SpiritStatus.AWAY -> "它去了朋友家。"
        SpiritStatus.HOME, SpiritStatus.LOST -> null
    }
}
