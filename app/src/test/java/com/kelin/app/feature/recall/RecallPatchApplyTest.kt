package com.kelin.app.feature.recall

import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asPatchApplier
import com.kelin.app.core.session.asReader
import com.kelin.app.data.feed.FakeFeedService
import com.kelin.app.data.feed.FeedClientIdStore
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.dto.MutationResultDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.data.recall.FakeRecallService
import com.kelin.app.data.recall.RecallClientIdStore
import com.kelin.app.data.recall.RecallMutationMapper
import com.kelin.app.data.recall.RecallPaths
import com.kelin.app.domain.model.FeedKind
import com.kelin.app.domain.model.PresenceStatus
import com.kelin.app.domain.model.RecallMutationError
import com.kelin.app.domain.model.RoomSnapshot
import com.kelin.app.domain.model.SessionPatch
import com.kelin.app.domain.rules.RecallSettlementBan
import com.kelin.app.feature.feed.FeedFeatureModel
import com.kelin.app.feature.room.RoomFeatureModel
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class RecallPatchApplyTest {
    private val json = KelinJson.api
    private val bootstrapSerializer =
        ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())
    private val mutationSerializer =
        ApiEnvelopeDto.serializer(MutationResultDto.serializer())
    private val account = UUID.fromString("10000000-0000-4000-8000-000000000001")

    @Test
    fun lostLetterEnablesRecallAndSuccessMergesHomePatch() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        markLostByLetter(store)
        val room = RoomFeatureModel(store.asReader())
        assertTrue(room.isLost)
        assertTrue(room.opensRecallGuide)

        val service = FakeRecallService { clientId ->
            val mutation = loadMutation("fixtures/recall/success.json")
            // Keep resource id aligned with client_id contract note when possible.
            mutation.copy(
                resource = mutation.resource.copy(id = clientId),
            )
        }
        val feature = RecallFeatureModel(
            session = store.asReader(),
            recallService = service,
            patchApplier = store.asPatchApplier(),
            clientIds = RecallClientIdStore(),
            accountUserId = account,
        )
        assertTrue(feature.canSubmit)
        assertEquals("叫它回来", feature.foodButton)

        feature.submitFoodRecall()

        assertEquals(2, store.snapshotVersion)
        assertEquals(PresenceStatus.HOME, store.snapshot?.spirit?.status)
        assertEquals(PresenceStatus.HOME, store.snapshot?.room?.status)
        assertEquals("你离开过", store.snapshot?.latestMemories?.single()?.summary)
        assertTrue(feature.lastMutation!!.patch.events.any { it.type == "recall.returned" })
        assertEquals("/recall", service.lastPath)
        assertNull(feature.mutationError)
        assertFalse(RoomFeatureModel(store.asReader()).isLost)

        val methods = RecallFeatureModel::class.java.methods.map { it.name }
        for (banned in listOf("setStatus", "increaseBond", "inventLeft", "treatFeed")) {
            assertFalse(methods.any { it.contains(banned, ignoreCase = true) })
        }
        assertTrue(runCatching { RecallSettlementBan.setStatusHomeLocally() }.isFailure)
        assertTrue(runCatching { RecallSettlementBan.treatFeedFoodAsRecall() }.isFailure)
    }

    @Test
    fun homeBlocksRecallAndFeedFoodIsNotUsedAsRecall() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val recall = RecallFeatureModel(
            session = store.asReader(),
            recallService = FakeRecallService(FakeRecallService::emptyHomeMutation),
            patchApplier = store.asPatchApplier(),
            clientIds = RecallClientIdStore(),
            accountUserId = account,
        )
        assertFalse(recall.canSubmit)
        recall.submitFoodRecall()
        assertEquals(RecallMutationError.NotLost, recall.mutationError)
        assertEquals(1, store.snapshotVersion)

        val feed = FeedFeatureModel(
            session = store.asReader(),
            feedService = FakeFeedService(),
            patchApplier = store.asPatchApplier(),
            clientIds = FeedClientIdStore(),
            accountUserId = account,
        )
        markLostByLetter(store)
        assertFalse(feed.canSubmit(FeedKind.FOOD))
        feed.submitFood()
        assertNotNull(feed.mutationError)
        assertEquals(RecallPaths.CREATE_PATH, "/recall")
        assertTrue(runCatching { RecallSettlementBan.treatFeedFoodAsRecall() }.isFailure)
    }

    @Test
    fun failureLeavesLostSnapshotUntouched() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        markLostByLetter(store)
        val before = store.snapshotVersion
        val service = FakeRecallService(FakeRecallService::emptyHomeMutation)
        service.failWith = RecallMutationError.NetworkUnavailable
        val feature = RecallFeatureModel(
            session = store.asReader(),
            recallService = service,
            patchApplier = store.asPatchApplier(),
            clientIds = RecallClientIdStore(),
            accountUserId = account,
        )
        feature.submitFoodRecall()
        assertEquals(before, store.snapshotVersion)
        assertTrue(RoomFeatureModel(store.asReader()).isLost)
        assertEquals(RecallMutationError.NetworkUnavailable, feature.mutationError)
    }

    @Test
    fun stableClientIdReusedUntilSuccess() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        markLostByLetter(store)
        val ids = RecallClientIdStore()
        val service = FakeRecallService { loadMutation("fixtures/recall/success.json") }
        service.failWith = RecallMutationError.NetworkUnavailable
        val feature = RecallFeatureModel(
            session = store.asReader(),
            recallService = service,
            patchApplier = store.asPatchApplier(),
            clientIds = ids,
            accountUserId = account,
        )
        feature.submitFoodRecall()
        val first = feature.lastUsedClientId
        assertNotNull(first)
        service.failWith = null
        feature.submitFoodRecall()
        assertEquals(first, feature.lastUsedClientId)
        assertNull(ids.peek(RecallClientIdStore.FOOD_KEY, account))
    }

    private fun markLostByLetter(store: SessionStore) {
        val current = requireNotNull(store.snapshot?.room)
        store.apply(
            SessionPatch(
                snapshotVersion = store.snapshotVersion,
                room = RoomSnapshot(
                    stageImageKey = current.stageImageKey,
                    letterKey = "lost_recall",
                    textStatus = current.textStatus,
                    status = current.status,
                ),
            ),
        )
    }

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
