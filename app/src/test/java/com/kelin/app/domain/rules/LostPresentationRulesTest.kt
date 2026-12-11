package com.kelin.app.domain.rules

import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asPatchApplier
import com.kelin.app.core.session.asReader
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.domain.model.RoomDockAction
import com.kelin.app.domain.model.SpiritStatus
import com.kelin.app.feature.chat.ChatFeatureModel
import com.kelin.app.feature.room.RoomFeatureModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LostPresentationRulesTest {
    private val json = KelinJson.api
    private val bootstrapSerializer =
        ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())

    @Test
    fun lostMapsToRecallDockAndBlocksNormalChat() {
        assertEquals(
            RoomDockAction.RECALL,
            RoomPresenceRules.primaryDockAction(SpiritStatus.LOST, isOffline = false),
        )
        assertEquals("叫它回来", RoomPresenceRules.dockActionTitle(RoomDockAction.RECALL))
        assertTrue(LostPresentationRules.opensRecallGuide(SpiritStatus.LOST))
        assertTrue(LostPresentationRules.allowsFoodRecallEntry(SpiritStatus.LOST))
        assertFalse(LostPresentationRules.allowsNormalChatComposer(SpiritStatus.LOST))
        assertFalse(ChatPresenceRules.allowsNormalChat(SpiritStatus.LOST))
        assertNull(ChatPresenceRules.line(SpiritStatus.LOST))
        assertFalse(LostPresentationRules.allowsKnowledgeOrEmotionFeed(SpiritStatus.LOST))
        assertFalse(LostPresentationRules.allowsPromiseCreate(SpiritStatus.LOST))
    }

    @Test
    fun homeKeepsChatDockAndComposer() {
        assertEquals(
            RoomDockAction.CHAT,
            RoomPresenceRules.primaryDockAction(SpiritStatus.HOME, isOffline = false),
        )
        assertTrue(ChatPresenceRules.allowsNormalChat(SpiritStatus.HOME))
        assertFalse(LostPresentationRules.opensRecallGuide(SpiritStatus.HOME))
        assertFalse(LostPresentationRules.allowsFoodRecallEntry(SpiritStatus.HOME))
        assertTrue(LostPresentationRules.allowsKnowledgeOrEmotionFeed(SpiritStatus.HOME))
    }

    @Test
    fun studyAndAwayDoNotUseCompanionComposer() {
        assertFalse(ChatPresenceRules.allowsNormalChat(SpiritStatus.STUDY))
        assertEquals("它在学。", ChatPresenceRules.line(SpiritStatus.STUDY))
        assertFalse(ChatPresenceRules.line(SpiritStatus.STUDY)!!.contains("陪"))

        assertFalse(ChatPresenceRules.allowsNormalChat(SpiritStatus.AWAY))
        assertEquals("它去了朋友家。", ChatPresenceRules.line(SpiritStatus.AWAY))
        assertEquals(
            RoomDockAction.SOCIAL,
            RoomPresenceRules.primaryDockAction(SpiritStatus.AWAY, isOffline = false),
        )
    }

    @Test
    fun offlineOverlaysHistoryWithoutChangingLostGuideCopy() {
        assertEquals(
            RoomDockAction.HISTORY,
            RoomPresenceRules.primaryDockAction(SpiritStatus.LOST, isOffline = true),
        )
        LostPresentationRules.assertGuideCopySafe()
        assertEquals("叫它回来", LostPresentationRules.guideTitle)
        assertEquals("可以叫它回来。", LostPresentationRules.guideMessage)
        assertEquals("叫它回来", LostPresentationRules.foodButton)
        assertFalse(LostPresentationRules.guideCopyContainsForbidden(LostPresentationRules.guideTitle))
        assertFalse(LostPresentationRules.guideCopyContainsForbidden(LostPresentationRules.guideMessage))
        assertFalse(LostPresentationRules.guideCopyContainsForbidden(LostPresentationRules.foodButton))
        assertTrue(LostPresentationRules.guideCopyContainsForbidden("再不回来记忆就没了"))
        assertTrue(LostPresentationRules.guideCopyContainsForbidden("付费复活倒计时"))
    }

    @Test
    fun lostRulesDoNotExposeLocalElapsedSettlement() {
        val methods = LostPresentationRules::class.java.methods.map { it.name }.toSet()
        for (forbidden in listOf("elapsed", "settle", "countdown", "72", "timer", "decay")) {
            assertTrue(
                "lost rules must not settle by local $forbidden",
                methods.none { it.contains(forbidden, ignoreCase = true) },
            )
        }
    }

    @Test
    fun roomAndChatFeaturesGateLostFromServerPresenceOnly() {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val room = RoomFeatureModel(store.asReader())
        val chat = ChatFeatureModel(store.asReader(), store.asPatchApplier())

        // Wire fixture is home|away only — home keeps chat.
        assertFalse(room.isLost)
        assertFalse(room.opensRecallGuide)
        assertEquals(RoomDockAction.CHAT, room.primaryDockAction)
        assertTrue(chat.allowsNormalChat)
        assertFalse(chat.shouldShowRecallGuideInsteadOfComposer)

        // Display-layer lost gate (rules) still locks recall vs chat independently of wire.
        assertEquals(
            RoomDockAction.RECALL,
            RoomPresenceRules.primaryDockAction(SpiritStatus.LOST, isOffline = false),
        )
        assertTrue(LostPresentationRules.opensRecallGuide(SpiritStatus.LOST))
        assertFalse(ChatPresenceRules.allowsNormalChat(SpiritStatus.LOST))
    }

    private fun loadBootstrap(path: String) =
        BootstrapMapper.toDomain(json.decodeFromString(bootstrapSerializer, readResource(path)))

    private fun readResource(path: String): String {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return stream.bufferedReader().use { it.readText() }
    }
}
