package com.kelin.app.feature.ask

import com.kelin.app.core.error.AppError
import com.kelin.app.core.session.SessionSnapshotReader
import com.kelin.app.data.ask.AskService
import com.kelin.app.domain.model.AskPublicProfile
import com.kelin.app.domain.model.CraftRequestException
import com.kelin.app.domain.rules.AskPresentationRules
import com.kelin.app.domain.rules.V3SpiritGateRules
import java.util.UUID

/**
 * Public spirit profile (A3X-T15).
 * The page is opened with the spirit UUID from the ask record.
 * The face is the display name, help count, avatar, and skill title plus rank.
 */
class AskSpiritProfileModel(
    private val spiritId: UUID,
    private val session: SessionSnapshotReader,
    private val askService: AskService? = null,
    var isOffline: Boolean = false,
    private val official: Boolean = false,
) {
    var profile: AskPublicProfile? = null
        private set

    var loadError: AppError? = null
        private set

    val showsChatButton: Boolean
        get() = AskPresentationRules.showsSpiritChatButton(
            hasSpirit = V3SpiritGateRules.hasSpirit(session.snapshot),
            viewerSpiritId = session.snapshot?.spirit?.id,
            profileSpiritId = spiritId,
            isOfficial = official,
        )

    /** Target spirit UUID for SpiritChat when the chat button is permitted. */
    fun chatTargetSpiritId(): UUID? = spiritId.takeIf { showsChatButton }

    suspend fun load() {
        if (isOffline) {
            loadError = AppError.NetworkUnavailable
            profile = null
            return
        }
        try {
            val loaded = requireService().fetchPublicProfile(spiritId)
            if (loaded.id != spiritId) {
                profile = null
                loadError = AppError.Decoding
                return
            }
            profile = loaded
            loadError = null
        } catch (error: CraftRequestException) {
            profile = null
            loadError = error.error
        }
    }

    private fun requireService(): AskService = requireNotNull(askService)
}
