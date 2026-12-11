package com.kelin.app.feature.promise

import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asPatchApplier
import com.kelin.app.core.session.asReader
import com.kelin.app.data.feed.FakePromiseService
import com.kelin.app.data.feed.FeedClientIdStore
import com.kelin.app.data.feed.FeedMutationMapper
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.dto.MutationResultDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.domain.model.FeedMutationError
import com.kelin.app.domain.model.PromiseStatus
import com.kelin.app.domain.rules.PromiseSettlementBan
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class PromisePatchApplyTest {
    private val json = KelinJson.api
    private val bootstrapSerializer =
        ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())
    private val mutationSerializer =
        ApiEnvelopeDto.serializer(MutationResultDto.serializer())
    private val account = UUID.fromString("10000000-0000-4000-8000-000000000001")

    @Test
    fun fixturesMapPromiseStatuses() {
        val created = loadMutation("fixtures/feeds/promise_create_success.json")
        assertEquals(PromiseStatus.ACTIVE, created.resource.promiseStatus)
        val completed = loadMutation("fixtures/feeds/promise_complete_success.json")
        assertEquals(PromiseStatus.COMPLETED, completed.resource.promiseStatus)
        assertTrue(completed.patch.events.any { it.type == "promise.completed" })
        val cancelled = loadMutation("fixtures/feeds/promise_cancel_success.json")
        assertEquals(PromiseStatus.CANCELLED, cancelled.resource.promiseStatus)
        assertTrue(cancelled.patch.events.none { it.type == "promise.completed" })
    }

    @Test
    fun createThenCompleteAppliesServerPatchWithoutLocalBond() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val service = FakePromiseService(
            createFactory = { loadMutation("fixtures/feeds/promise_create_success.json") },
            completeFactory = { loadMutation("fixtures/feeds/promise_complete_success.json") },
        )
        val feature = PromiseFeatureModel(
            session = store.asReader(),
            promiseService = service,
            patchApplier = store.asPatchApplier(),
            clientIds = FeedClientIdStore(),
            accountUserId = account,
        )
        feature.draftText = "一起早起"
        feature.draftRemindAt = "2026-09-12T04:00:00Z"
        feature.submitCreate()

        assertEquals(2, store.snapshotVersion)
        assertEquals(PromiseStatus.ACTIVE, feature.activePromise?.promiseStatus)
        assertEquals("", feature.draftText)
        assertTrue(feature.canCompleteOrCancel)
        assertFalse(feature.canCreate)

        val methods = PromiseFeatureModel::class.java.methods.map { it.name }
        for (banned in listOf("increaseBond", "adjustHunger", "bumpUsed", "markCompletedLocally")) {
            assertFalse(methods.any { it.contains(banned, ignoreCase = true) })
        }

        feature.submitComplete()
        assertEquals(3, store.snapshotVersion)
        assertEquals(PromiseStatus.COMPLETED, feature.activePromise?.promiseStatus)
        assertEquals(3, store.snapshot?.spirit?.version)
        assertTrue(feature.canCreate)
        assertFalse(feature.canCompleteOrCancel)
        assertTrue(runCatching { PromiseSettlementBan.increaseBondOnComplete(0) }.isFailure)
    }

    @Test
    fun cancelDoesNotEmitCompletedEventAndLeavesNoLocalBondApi() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val service = FakePromiseService(
            createFactory = { loadMutation("fixtures/feeds/promise_create_success.json") },
            cancelFactory = { loadMutation("fixtures/feeds/promise_cancel_success.json") },
        )
        val feature = PromiseFeatureModel(
            session = store.asReader(),
            promiseService = service,
            patchApplier = store.asPatchApplier(),
            clientIds = FeedClientIdStore(),
            accountUserId = account,
        )
        feature.draftText = "一起早起"
        feature.draftRemindAt = "2026-09-12T04:00:00Z"
        feature.submitCreate()
        feature.submitCancel()

        assertEquals(PromiseStatus.CANCELLED, feature.activePromise?.promiseStatus)
        assertTrue(feature.lastMutation!!.patch.events.none { it.type == "promise.completed" })
        assertNull(feature.mutationError)
    }

    @Test
    fun completeSendsSpiritExpectedVersion() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val service = FakePromiseService(
            createFactory = { loadMutation("fixtures/feeds/promise_create_success.json") },
            completeFactory = { loadMutation("fixtures/feeds/promise_complete_success.json") },
        )
        val feature = PromiseFeatureModel(
            session = store.asReader(),
            promiseService = service,
            patchApplier = store.asPatchApplier(),
            clientIds = FeedClientIdStore(),
            accountUserId = account,
        )
        feature.draftText = "一起早起"
        feature.draftRemindAt = "2026-09-12T04:00:00Z"
        feature.submitCreate()
        // After create patch, spirit.version becomes 2 from fixture.
        assertEquals(2, feature.spiritVersion)
        feature.submitComplete()
        assertEquals(2, service.lastExpectedVersion)
        assertTrue(service.lastPath!!.endsWith("/complete"))
    }

    @Test
    fun failureLeavesSnapshotUntouched() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val before = store.snapshotVersion
        val service = FakePromiseService()
        service.failWith = FeedMutationError.NetworkUnavailable
        val feature = PromiseFeatureModel(
            session = store.asReader(),
            promiseService = service,
            patchApplier = store.asPatchApplier(),
            clientIds = FeedClientIdStore(),
            accountUserId = account,
        )
        feature.draftText = "一起早起"
        feature.draftRemindAt = "2026-09-12T04:00:00Z"
        feature.submitCreate()
        assertEquals(before, store.snapshotVersion)
        assertEquals(FeedMutationError.NetworkUnavailable, feature.mutationError)
        assertNull(feature.activePromise)
    }

    @Test
    fun stableClientIdReusedUntilSuccess() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val ids = FeedClientIdStore()
        val service = FakePromiseService()
        service.failWith = FeedMutationError.NetworkUnavailable
        val feature = PromiseFeatureModel(
            session = store.asReader(),
            promiseService = service,
            patchApplier = store.asPatchApplier(),
            clientIds = ids,
            accountUserId = account,
        )
        feature.draftText = "一起早起"
        feature.draftRemindAt = "2026-09-12T04:00:00Z"
        feature.submitCreate()
        val first = feature.lastUsedClientId
        assertNotNull(first)
        service.failWith = null
        feature.submitCreate()
        assertEquals(first, feature.lastUsedClientId)
        assertNull(ids.peek(FeedClientIdStore.keyFor(com.kelin.app.domain.model.FeedKind.PROMISE), account))
    }

    private fun loadBootstrap(path: String) =
        BootstrapMapper.toDomain(json.decodeFromString(bootstrapSerializer, readResource(path)))

    private fun loadMutation(path: String) =
        FeedMutationMapper.toDomain(
            requireNotNull(json.decodeFromString(mutationSerializer, readResource(path)).data),
        )

    private fun readResource(path: String): String {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return stream.bufferedReader().use { it.readText() }
    }
}
