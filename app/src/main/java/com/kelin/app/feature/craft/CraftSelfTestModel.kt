package com.kelin.app.feature.craft

import com.kelin.app.core.error.AppError
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.core.session.SessionSnapshotReader
import com.kelin.app.data.craft.CraftMapper
import com.kelin.app.data.craft.CraftService
import com.kelin.app.domain.model.CraftRequestException
import com.kelin.app.domain.model.CraftSelfTestLine
import com.kelin.app.domain.rules.CraftSelfTestRules
import com.kelin.app.domain.rules.V3SpiritGateCopy
import com.kelin.app.domain.rules.V3SpiritGateRules
import java.util.UUID

/**
 * Start a self-test ticket, then send one sentence at a time (A3X-T07).
 * The turn body is ticket + text. Replies are shown as the server returned them.
 */
class CraftSelfTestModel(
    private val craftId: UUID?,
    private val session: SessionSnapshotReader,
    private val craftService: CraftService? = null,
    var isOffline: Boolean = false,
) {
    var lines: List<CraftSelfTestLine> = emptyList()
        private set

    var statusMessage: String? = null
        private set

    var inputDisabled: Boolean = false
        private set

    var ticket: UUID? = null
        private set

    var expiresAt: String? = null
        private set

    private var isSending: Boolean = false

    suspend fun begin() {
        if (!V3SpiritGateRules.hasSpirit(session.snapshot)) {
            statusMessage = V3SpiritGateCopy.craftBlocked.title
            inputDisabled = true
            return
        }
        val id = craftId
        if (id == null) {
            statusMessage = CraftSelfTestRules.NEED_SKILL
            inputDisabled = true
            return
        }
        if (isOffline) {
            statusMessage = ErrorCopy.app(AppError.NetworkUnavailable).message
            inputDisabled = true
            return
        }
        start(id)
    }

    suspend fun send(rawText: String) {
        if (isSending || inputDisabled) return
        val text = try {
            CraftSelfTestRules.normalizedTurnText(rawText)
        } catch (error: CraftRequestException) {
            statusMessage = ErrorCopy.app(error.error).message
            return
        }
        val current = ticket
        if (current == null) {
            statusMessage = if (craftId == null) {
                CraftSelfTestRules.NEED_SKILL
            } else {
                CraftSelfTestRules.TICKET_MISSING
            }
            inputDisabled = true
            return
        }
        statusMessage = null
        lines = lines + CraftSelfTestLine.User(text)
        isSending = true
        try {
            val reply = requireService().sendSelfTestTurn(CraftMapper.selfTestTurn(current, text))
            lines = lines + CraftSelfTestLine.Reply(reply)
        } catch (error: CraftRequestException) {
            if (error.error is AppError.NotFound) {
                markTicketExpired()
            } else {
                statusMessage = ErrorCopy.app(error.error).message
            }
        } finally {
            isSending = false
        }
    }

    suspend fun restart() {
        lines = emptyList()
        statusMessage = null
        inputDisabled = false
        ticket = null
        expiresAt = null
        begin()
    }

    private suspend fun start(craftId: UUID) {
        try {
            val opened = requireService().startSelfTest(craftId)
            ticket = opened.ticket
            expiresAt = opened.expiresAt
            inputDisabled = false
            statusMessage = null
        } catch (error: CraftRequestException) {
            if (error.error is AppError.NotFound) {
                markTicketExpired()
            } else {
                statusMessage = ErrorCopy.app(error.error).message
                inputDisabled = true
            }
        }
    }

    private fun markTicketExpired() {
        ticket = null
        expiresAt = null
        statusMessage = CraftSelfTestRules.TICKET_EXPIRED
        inputDisabled = true
    }

    private fun requireService(): CraftService = requireNotNull(craftService)
}
