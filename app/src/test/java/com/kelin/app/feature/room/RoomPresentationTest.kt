package com.kelin.app.feature.room

import com.kelin.app.R
import com.kelin.app.core.error.RoomErrorCopy
import com.kelin.app.domain.model.PresenceStatus
import com.kelin.app.domain.model.RoomDockAction
import com.kelin.app.domain.model.RoomFourPiece
import com.kelin.app.domain.model.RoomHostUiState
import com.kelin.app.domain.model.RoomSceneModel
import com.kelin.app.domain.model.SpiritStatus
import com.kelin.app.domain.model.StageImageKey
import com.kelin.app.domain.rules.RoomPresenceRules
import com.kelin.app.domain.rules.RoomSceneRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomPresentationTest {
    @Test
    fun usesDistinctBundledArtAndFallsBackForUnknownOrUnavailableResource() {
        assertEquals(R.drawable.room_spirit_whelp, roomStageDrawable("whelp_image"))
        assertEquals(R.drawable.room_spirit_formed, roomStageDrawable("formed_image"))
        assertEquals(R.drawable.room_spirit_awake, roomStageDrawable("awake_image"))
        assertEquals(R.drawable.room_spirit_whelp, roomStageDrawable(""))
        assertEquals(R.drawable.room_spirit_whelp, roomStageDrawable("future_stage"))
        assertEquals(R.drawable.room_spirit_whelp, roomStageDrawable("formed_image") { it == R.drawable.room_spirit_whelp })
        assertNull(roomStageDrawable("formed_image") { false })
    }

    @Test
    fun authoritativeRoomStageIsIndependentOfTheEmotionLabel() {
        val scene = scene(SpiritStatus.HOME)
        val piece = piece(StageImageKey.AWAKE_IMAGE)
        assertEquals("awake_image", roomStageName(scene, piece))
        assertEquals(roomStageName(scene, piece), roomStageName(scene, piece.copy(emotionLabel = "好奇")))
        assertEquals("formed_image", roomStageName(scene, null))
    }

    @Test
    fun serverTextWinsAndRawPresenceTokensFallBackToLocalizedCopy() {
        val away = scene(SpiritStatus.AWAY, " away ")
        assertEquals("它去了朋友家", roomStatusLine(away, null))
        assertEquals("它有点累", roomStatusLine(away, piece(text = "它有点累")))
        assertEquals("它去了朋友家", roomStatusLine(away, piece(text = "AWAY")))
        assertEquals("房间里还留着一点温度", roomStatusLine(scene(SpiritStatus.LOST, ""), null))
    }

    @Test
    fun letterTitlesNeverExposeUnrecognizedKeysAndBlankKeysDoNotShowACard() {
        assertEquals("之前的约定到期了", RoomSceneRules.primaryLetter("promise_due")?.displayTitle)
        assertEquals("共学回讲", RoomSceneRules.primaryLetter("study_pact")?.displayTitle)
        assertEquals("有客来过", RoomSceneRules.primaryLetter("away_visit")?.displayTitle)
        assertEquals("我想起那盏坏掉的灯。", RoomSceneRules.primaryLetter("lost_recall")?.displayTitle)
        assertEquals("有一张新字条", RoomSceneRules.primaryLetter("future_letter")?.displayTitle)
        assertNull(RoomSceneRules.primaryLetter("   "))
    }

    @Test
    fun dockFollowsFourDestinationsButOfflineAndRefreshingOnlyOfferHistory() {
        val expected = mapOf(
            SpiritStatus.HOME to RoomDockAction.CHAT,
            SpiritStatus.STUDY to RoomDockAction.CHAT,
            SpiritStatus.AWAY to RoomDockAction.SOCIAL,
            SpiritStatus.LOST to RoomDockAction.RECALL,
        )
        expected.forEach { (status, action) ->
            val scene = scene(status)
            assertEquals(action, roomPrimaryAction(RoomHostUiState.Ready(scene, null)))
            assertEquals(status == SpiritStatus.HOME, scene.spiritVisible)
            val offline = RoomHostUiState.Offline(scene, null, RoomErrorCopy.offline)
            assertEquals(status, offline.scene.primaryState)
            assertEquals(RoomDockAction.HISTORY, roomPrimaryAction(offline))
            assertEquals(RoomDockAction.HISTORY, roomPrimaryAction(RoomHostUiState.Ready(scene, null, isRefreshing = true)))
        }
        assertNull(roomPrimaryAction(RoomHostUiState.Loading))
        assertNull(roomPrimaryAction(RoomHostUiState.Error(RoomErrorCopy.bootstrapFailed)))
        assertEquals(RoomDockAction.HISTORY, roomPrimaryAction(
            RoomHostUiState.Error(RoomErrorCopy.bootstrapFailed, scene(SpiritStatus.HOME)),
        ))
    }

    @Test
    fun onlyInstalledDockActionsAreInteractive() {
        RoomDockAction.entries.forEach { assertFalse(roomDockActionAvailable(it, hasChat = false)) }
        assertTrue(roomDockActionAvailable(RoomDockAction.CHAT, hasChat = true))
        assertTrue(roomDockActionAvailable(RoomDockAction.HISTORY, hasChat = true))
        assertFalse(roomDockActionAvailable(RoomDockAction.SOCIAL, hasChat = true))
        assertFalse(roomDockActionAvailable(RoomDockAction.RECALL, hasChat = true))
    }

    private fun piece(stage: StageImageKey = StageImageKey.WHELP_IMAGE, text: String = "") = RoomFourPiece(
        snapshotVersion = 1,
        stageImageKey = stage,
        emotionLabel = null,
        letter = null,
        textStatus = text,
        status = PresenceStatus.HOME,
    )

    private fun scene(status: SpiritStatus, text: String = "在家") = RoomSceneModel(
        primaryState = status,
        isOffline = false,
        title = RoomPresenceRules.title(status, "小刻"),
        statusText = text,
        offlineBannerText = null,
        letter = null,
        spiritVisible = RoomPresenceRules.spiritVisible(status),
        primaryDockAction = RoomPresenceRules.primaryDockAction(status, isOffline = false),
        stageImageName = "formed_image",
    )
}
