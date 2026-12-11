package com.kelin.app.domain.model

/**
 * Navigation / UI intents from room Dock and more menu.
 * Never carries vitality deltas (bond / hunger / mood / status).
 */
sealed class RoomUserIntent {
    data object OpenChat : RoomUserIntent()
    data object OpenRecallGuide : RoomUserIntent()
    data object OpenSocial : RoomUserIntent()
    data object OpenHistory : RoomUserIntent()
    data object OpenCraft : RoomUserIntent()
    data object OpenAsk : RoomUserIntent()
    data object OpenWizard : RoomUserIntent()
    data object OpenMoreMenu : RoomUserIntent()
    data object DismissMoreMenu : RoomUserIntent()
    data object OpenMemory : RoomUserIntent()
    data object OpenMessages : RoomUserIntent()
    data object OpenSettings : RoomUserIntent()
}
