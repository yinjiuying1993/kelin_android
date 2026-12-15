package com.kelin.app.feature.craft

import com.kelin.app.core.error.ApiRequestException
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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
    private val changes = MutableStateFlow(0)
    val updates: StateFlow<Int> = changes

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

    var isStarting: Boolean = false
        private set

    var isSending: Boolean = false
        private set

    val canSend: Boolean
        get() = !isStarting && !isSending && !inputDisabled && !isOffline && ticket != null

    suspend fun begin() {
        if (!V3SpiritGateRules.hasSpirit(session.snapshot)) {
            statusMessage = V3SpiritGateCopy.craftBlocked.title
            inputDisabled = true
            notifyChanged()
            return
        }
        val id = craftId
        if (id == null) {
            statusMessage = CraftSelfTestRules.NEED_SKILL
            inputDisabled = true
            notifyChanged()
            return
        }
        if (isOffline) {
            statusMessage = ErrorCopy.app(AppError.NetworkUnavailable).message
            inputDisabled = true
            notifyChanged()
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
            notifyChanged()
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
            notifyChanged()
            return
        }
        statusMessage = null
        lines = lines + CraftSelfTestLine.User(text)
        isSending = true
        notifyChanged()
        try {
            val reply = requireService().sendSelfTestTurn(CraftMapper.selfTestTurn(current, text))
            lines = lines + CraftSelfTestLine.Reply(reply)
        } catch (error: CraftRequestException) {
            handleTurnFailure(error.error)
        } catch (error: ApiRequestException) {
            handleTurnFailure(error.error)
        } finally {
            isSending = false
            notifyChanged()
        }
    }

    suspend fun restart() {
        lines = emptyList()
        statusMessage = null
        inputDisabled = false
        ticket = null
        expiresAt = null
        notifyChanged()
        begin()
    }

    private suspend fun start(craftId: UUID) {
        isStarting = true
        notifyChanged()
        try {
            val opened = requireService().startSelfTest(craftId)
            ticket = opened.ticket
            expiresAt = opened.expiresAt
            inputDisabled = false
            statusMessage = null
        } catch (error: CraftRequestException) {
            handleStartFailure(error.error)
        } catch (error: ApiRequestException) {
            handleStartFailure(error.error)
        } finally {
            isStarting = false
            notifyChanged()
        }
    }

    private fun handleStartFailure(error: AppError) {
        if (error is AppError.NotFound) {
            markTicketExpired()
        } else {
            statusMessage = ErrorCopy.app(error).message
            inputDisabled = true
        }
    }

    private fun handleTurnFailure(error: AppError) {
        if (error is AppError.NotFound) {
            markTicketExpired()
        } else {
            statusMessage = ErrorCopy.app(error).message
        }
    }

    private fun markTicketExpired() {
        ticket = null
        expiresAt = null
        statusMessage = CraftSelfTestRules.TICKET_EXPIRED
        inputDisabled = true
    }

    private fun notifyChanged() {
        changes.value += 1
    }

    private fun requireService(): CraftService = requireNotNull(craftService)
}
