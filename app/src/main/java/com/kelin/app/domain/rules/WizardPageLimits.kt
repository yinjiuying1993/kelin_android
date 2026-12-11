package com.kelin.app.domain.rules

/**
 * What the wizard pages do not do (A5X-T14).
 * The phone does not chart, cast, or draw. Those results stay on the server.
 */
object WizardPageLimits {
    const val phoneCharts: Boolean = false
    const val phoneCasts: Boolean = false
    const val phoneDraws: Boolean = false
}
