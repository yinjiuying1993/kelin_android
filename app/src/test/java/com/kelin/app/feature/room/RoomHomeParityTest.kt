package com.kelin.app.feature.room

import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asPatchApplier
import com.kelin.app.core.session.asReader
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.dto.MutationResultDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.data.recall.FakeRecallService
import com.kelin.app.data.recall.RecallClientIdStore
import com.kelin.app.data.recall.RecallMutationMapper
import com.kelin.app.data.room.OwnSpiritProfile
import com.kelin.app.data.room.RoomSpiritProfileService
import com.kelin.app.domain.model.PresenceStatus
import com.kelin.app.domain.model.RecallMutationError
import com.kelin.app.domain.model.RoomDockAction
import com.kelin.app.domain.model.RoomLetter
import com.kelin.app.domain.model.RoomSceneModel
import com.kelin.app.domain.model.SpiritStatus
import com.kelin.app.domain.rules.RoomPresenceRules
import com.kelin.app.domain.rules.V3GateSurface
import com.kelin.app.domain.rules.V3SpiritGateCopy
import com.kelin.app.domain.rules.V3SpiritGateRules
import com.kelin.app.feature.launch.RoomNavigation
import com.kelin.app.feature.launch.RoomNavigationOwner
import com.kelin.app.feature.launch.RoomRoute
import com.kelin.app.feature.launch.RoomTab
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class RoomHomeParityTest {
    private val json = KelinJson.api
    private val bootstrapSerializer = ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())
    private val mutationSerializer = ApiEnvelopeDto.serializer(MutationResultDto.serializer())
    private val accountId = UUID.fromString("10000000-0000-4000-8000-000000000009")

    @Test
    fun dockPrimarySlotTitleAndHighlightMatchIosRules() {
        assertEquals("房间", RoomDockRules.primarySlotTitle(RoomDockAction.CHAT))
        assertEquals("房间", RoomDockRules.primarySlotTitle(RoomDockAction.SOCIAL))
        assertEquals("叫它回来", RoomDockRules.primarySlotTitle(RoomDockAction.RECALL))
        assertEquals("查看历史", RoomDockRules.primarySlotTitle(RoomDockAction.HISTORY))

        assertTrue(RoomDockRules.isPrimarySlotHighlighted(RoomTab.ROOM, RoomDockAction.CHAT))
        assertTrue(RoomDockRules.isPrimarySlotHighlighted(RoomTab.ROOM, RoomDockAction.RECALL))
        assertTrue(RoomDockRules.isPrimarySlotHighlighted(RoomTab.ROOM, RoomDockAction.HISTORY))
        // Away (.social) intentionally leaves the first dock slot unhighlighted.
        assertFalse(RoomDockRules.isPrimarySlotHighlighted(RoomTab.ROOM, RoomDockAction.SOCIAL))
        assertFalse(RoomDockRules.isPrimarySlotHighlighted(RoomTab.CRAFT, RoomDockAction.CHAT))

        assertTrue(roomDockActionAvailable(RoomDockAction.SOCIAL, hasChat = true, hasSocial = true, hasRecall = true))
        assertTrue(roomDockActionAvailable(RoomDockAction.RECALL, hasChat = true, hasSocial = true, hasRecall = true))
    }

    @Test
    fun presenceCopyPaperNoteFilteringAndCrossfadeMatchIosRules() {
        // Presence short copy only renders in STUDY state.
        assertNull(RoomHomeRules.presenceShortCopy(SpiritStatus.HOME))
        assertNull(RoomHomeRules.presenceShortCopy(SpiritStatus.AWAY))
        assertNull(RoomHomeRules.presenceShortCopy(SpiritStatus.LOST))
        assertEquals("它在学。", RoomHomeRules.presenceShortCopy(SpiritStatus.STUDY))

        // Top bar strips raw status tokens.
        val rawAway = sampleScene(SpiritStatus.AWAY, statusText = "AWAY")
        assertEquals("", RoomHomeRules.topBarSubtitle(rawAway, null))
        val localizedAway = sampleScene(SpiritStatus.AWAY, statusText = "去了朋友家")
        assertEquals("去了朋友家", RoomHomeRules.topBarSubtitle(localizedAway, null))

        // Paper note explicitly filters out promise_due / room.letter.promise.
        assertNull(RoomHomeRules.visiblePaperNoteLetter("promise_due"))
        assertNull(RoomHomeRules.visiblePaperNoteLetter("room.letter.promise"))
        assertEquals("我想起那盏坏掉的灯。", RoomHomeRules.visiblePaperNoteLetter("lost_recall")?.displayTitle)
        assertEquals("共学回讲", RoomHomeRules.visiblePaperNoteLetter("study_pact")?.displayTitle)
        assertEquals("有客来过", RoomHomeRules.visiblePaperNoteLetter("away_visit")?.displayTitle)
        assertEquals("它想你了", RoomHomeRules.visiblePaperNoteLetter("care_in_app")?.displayTitle)
        assertEquals("今天的约定", RoomHomeRules.visiblePaperNoteLetter("pact_ready")?.displayTitle)

        // Away note card body & fallback sheet letter.
        assertEquals(
            "“去看看守灯的那只，天亮前回来。”",
            RoomHomeRules.awayCardBodyText(RoomLetter("away_visit", "有客来过")),
        )
        assertEquals(
            "“它想你了”",
            RoomHomeRules.awayCardBodyText(RoomLetter("care_in_app", "它想你了")),
        )
        assertEquals(
            RoomHomeRules.AWAY_FALLBACK_NOTE,
            RoomHomeRules.sheetFallbackLetter(null).displayTitle,
        )

        // Crossfade triggers only on visual identity changes when animated.
        val idHome = RoomSceneVisualIdentity.from(sampleScene(SpiritStatus.HOME))
        val idAway = RoomSceneVisualIdentity.from(sampleScene(SpiritStatus.AWAY))
        assertFalse(RoomRefreshRules.shouldCrossFade(null, idHome, animated = true))
        assertFalse(RoomRefreshRules.shouldCrossFade(idHome, idHome, animated = true))
        assertFalse(RoomRefreshRules.shouldCrossFade(idHome, idAway, animated = false))
        assertTrue(RoomRefreshRules.shouldCrossFade(idHome, idAway, animated = true))
    }

    @Test
    fun recallRetryableErrorsKeepClientIdAndSpiritNotAwayHidesButtonAndRefreshesBootstrap() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val clientIds = RecallClientIdStore()
        var bootstrapRefreshes = 0
        val service = FakeRecallService { loadMutation("fixtures/recall/success.json") }
        val controller = RoomHomeController(
            session = store.asReader(),
            patchApplier = store.asPatchApplier(),
            recallService = service,
            spiritProfileService = null,
            recallClientIds = clientIds,
            accountUserId = accountId,
            onBootstrapRefresh = { bootstrapRefreshes += 1 },
        )

        // Offline blocks without calling the network.
        controller.submitFoodRecall(isOffline = true)
        assertEquals(0, service.callCount)
        assertEquals("连不上，房间还在", controller.state.value.recallMessage)

        // Retryable network error preserves client_id.
        service.failWith = RecallMutationError.NetworkUnavailable
        controller.submitFoodRecall(isOffline = false)
        val retainedId = clientIds.peek(RecallClientIdStore.FOOD_KEY, accountId)
        assertNotNull(retainedId)
        assertEquals("连不上，房间还在", controller.state.value.recallMessage)

        // Retryable rate-limited error reuses the exact same client_id.
        service.failWith = RecallMutationError.RateLimited
        controller.submitFoodRecall(isOffline = false)
        assertEquals(retainedId, service.lastClientId)
        assertEquals(retainedId, clientIds.peek(RecallClientIdStore.FOOD_KEY, accountId))

        // SpiritNotAway forgets client_id, hides recall button, shows copy, and triggers GET /bootstrap.
        service.failWith = RecallMutationError.SpiritNotAway
        controller.submitFoodRecall(isOffline = false)
        assertNull(clientIds.peek(RecallClientIdStore.FOOD_KEY, accountId))
        assertTrue(controller.state.value.recallHidden)
        assertEquals("它已经回来了。", controller.state.value.recallMessage)
        assertEquals(1, bootstrapRefreshes)

        // Returning to HOME resets recallHidden and clears recallMessage.
        controller.syncWithSnapshot(SpiritStatus.HOME)
        assertFalse(controller.state.value.recallHidden)
        assertNull(controller.state.value.recallMessage)

        // Success applies authoritative patch and forgets client_id.
        service.failWith = null
        controller.submitFoodRecall(isOffline = false)
        assertNull(clientIds.peek(RecallClientIdStore.FOOD_KEY, accountId))
        assertEquals(2, store.snapshotVersion)
        assertEquals(PresenceStatus.HOME, store.snapshot?.spirit?.status)
    }

    @Test
    fun directoryChromeSkipsOfflineAndPreventsOutOfOrderOverwrites() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val firstGate = CompletableDeferred<OwnSpiritProfile>()
        val secondGate = CompletableDeferred<OwnSpiritProfile>()
        var calls = 0
        val profileService = object : RoomSpiritProfileService {
            override suspend fun fetchOwnSpiritProfile(): OwnSpiritProfile {
                calls += 1
                return if (calls == 1) firstGate.await() else secondGate.await()
            }
        }
        val controller = RoomHomeController(
            session = store.asReader(),
            patchApplier = store.asPatchApplier(),
            recallService = null,
            spiritProfileService = profileService,
            accountUserId = accountId,
        )

        // Offline skips request completely.
        controller.reloadOwnSpiritChrome(isOffline = true)
        assertEquals(0, calls)

        // Launch two concurrent refreshes; resolve second before first.
        val firstJob = async { controller.reloadOwnSpiritChrome(isOffline = false) }
        val secondJob = async { controller.reloadOwnSpiritChrome(isOffline = false) }
        secondGate.complete(OwnSpiritProfile(displayName = "新昵称", avatarUrl = "https://example.com/new.png"))
        secondJob.await()
        firstGate.complete(OwnSpiritProfile(displayName = "旧昵称", avatarUrl = "https://example.com/old.png"))
        firstJob.await()

        val menu = requireNotNull(controller.moreMenuModel())
        assertEquals("新昵称", menu.spiritName)
        assertEquals("https://example.com/new.png", menu.avatarUrl)
        assertNotEquals("旧昵称", menu.spiritName)
    }

    @Test
    fun spiritLossClearsV3TabStacksAndGatesRemainClosedWithoutSpirit() {
        val owner = RoomNavigationOwner(accountId, UUID(1, 1))
        val nav = RoomNavigation(owner)
            .open(RoomRoute.OwnSpirit)
            .select(RoomTab.CRAFT).open(RoomRoute.ServiceStatus(RoomTab.CRAFT))
            .select(RoomTab.ASK).open(RoomRoute.SpiritChat(UUID(2, 2), "阿雾"))
            .select(RoomTab.WIZARD).open(RoomRoute.ServiceStatus(RoomTab.WIZARD))

        val cleared = nav.clearV3TabsOnSpiritLoss()
        assertNull(cleared.currentFor(RoomTab.CRAFT))
        assertNull(cleared.currentFor(RoomTab.ASK))
        assertNull(cleared.currentFor(RoomTab.WIZARD))
        assertEquals(RoomRoute.OwnSpirit, cleared.currentFor(RoomTab.ROOM))

        // Spirit-required gate rules stay closed when snapshot has no spirit.
        val noSpirit = loadBootstrap("fixtures/bootstrap/no_spirit.json")
        assertFalse(V3SpiritGateRules.hasSpirit(noSpirit))
        assertEquals("还传不了艺", V3SpiritGateCopy.blocked(V3GateSurface.CRAFT).title)
        assertEquals("还问不了艺", V3SpiritGateCopy.blocked(V3GateSurface.ASK).title)
    }

    private fun sampleScene(status: SpiritStatus, statusText: String = "在家") = RoomSceneModel(
        primaryState = status,
        isOffline = false,
        title = RoomPresenceRules.title(status, "雾生"),
        statusText = statusText,
        offlineBannerText = null,
        letter = null,
        spiritVisible = RoomPresenceRules.spiritVisible(status),
        primaryDockAction = RoomPresenceRules.primaryDockAction(status, isOffline = false),
        stageImageName = "whelp_image",
    )

    private fun loadBootstrap(path: String) =
        BootstrapMapper.toDomain(json.decodeFromString(bootstrapSerializer, readResource(path)))

    private fun loadMutation(path: String) =
        RecallMutationMapper.toDomain(
            requireNotNull(json.decodeFromString(mutationSerializer, readResource(path)).data),
        )

    private fun readResource(path: String): String {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return stream.bufferedReader().use { it.readText() }
    }
}
