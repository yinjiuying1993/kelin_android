package com.kelin.app.feature.report

import com.kelin.app.core.session.SessionSnapshotReader
import com.kelin.app.data.report.ReportClientIdStore
import com.kelin.app.data.report.ReportRequestError
import com.kelin.app.data.report.ReportService
import com.kelin.app.domain.model.ReportSnapshot
import com.kelin.app.domain.rules.ReportRules
import java.util.UUID

/**
 * Seven-day report display (A8-T03).
 * Eligibility and the card are server snapshots. No local day/round/Top3 math.
 */
class ReportFeatureModel(
    private val session: SessionSnapshotReader,
    private val reports: ReportService? = null,
    private val clientIds: ReportClientIdStore? = null,
    private val accountUserId: UUID? = null,
    var isOffline: Boolean = false,
) {
    var snapshot: ReportSnapshot? = null
        private set

    var errorCode: String? = null
        private set

    val snapshotVersion: Int
        get() = session.snapshotVersion

    val showsCard: Boolean
        get() = snapshot?.let(ReportRules::showsCard) ?: false

    val emptyCopy: String?
        get() = snapshot?.let(ReportRules::emptyCopy)

    val canRequestLine: Boolean
        get() = snapshot?.let(ReportRules::canRequestLine) == true && !isOffline

    val cardTitle: String?
        get() = if (showsCard) snapshot?.card?.title else null

    suspend fun refresh() {
        if (isOffline) {
            errorCode = "OFFLINE"
            return
        }
        try {
            snapshot = requireService().load()
            errorCode = null
        } catch (error: ReportRequestError) {
            errorCode = error.code
        }
    }

    suspend fun requestLine() {
        val current = snapshot ?: run {
            errorCode = "REPORT_NOT_ELIGIBLE"
            return
        }
        if (!ReportRules.canRequestLine(current)) {
            errorCode = "REPORT_NOT_ELIGIBLE"
            return
        }
        val card = requireNotNull(current.card)
        if (isOffline) {
            errorCode = "OFFLINE"
            return
        }
        try {
            val next = requireService().requestLine(
                clientId = resolveClientId(),
                expectedVersion = card.version,
            )
            val nextCard = next.card
            if (nextCard != null && !ReportRules.sameFrozenFace(card, nextCard)) {
                errorCode = "REPORT_LINE_UNAVAILABLE"
                return
            }
            snapshot = next
            forgetClientId()
            errorCode = null
        } catch (error: ReportRequestError) {
            errorCode = error.code
        }
    }

    private fun resolveClientId(): UUID {
        val store = clientIds
        val account = accountUserId
        if (store != null && account != null) return store.clientId(account)
        return UUID.randomUUID()
    }

    private fun forgetClientId() {
        val store = clientIds ?: return
        val account = accountUserId ?: return
        store.forget(account)
    }

    private fun requireService(): ReportService =
        reports ?: error("ReportService required")
}
