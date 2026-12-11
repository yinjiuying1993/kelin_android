package com.kelin.app.feature.feed

import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asPatchApplier
import com.kelin.app.core.session.asReader
import com.kelin.app.data.feed.FakeFeedService
import com.kelin.app.data.feed.FeedClientIdStore
import com.kelin.app.data.feed.FeedMutationMapper
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.dto.MutationResultDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.domain.model.FeedEmotionKind
import com.kelin.app.domain.model.FeedKind
import com.kelin.app.domain.model.FeedMutationError
import com.kelin.app.domain.model.FeedPayload
import com.kelin.app.domain.model.QuotaUsage
import com.kelin.app.domain.model.SessionPatch
import com.kelin.app.domain.rules.FeedSettlementBan
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class FeedPatchApplyTest {
    private val json = KelinJson.api
    private val bootstrapSerializer =
        ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())
    private val mutationSerializer =
        ApiEnvelopeDto.serializer(MutationResultDto.serializer())
    private val account = UUID.fromString("10000000-0000-4000-8000-000000000001")

    @Test
    fun fixtureMapsFeedResourceAndQuotas() {
        val mutation = loadFeedMutation("fixtures/a1t02/feed_success.json")
        assertEquals(FeedKind.FOOD, mutation.resource.kind)
        assertEquals(1, mutation.patch.quotas?.size)
        assertEquals("food", mutation.patch.quotas?.single()?.capability)
        assertEquals(1, mutation.patch.quotas?.single()?.used)
        assertEquals(2, mutation.patch.snapshotVersion)
    }

    @Test
    fun foodSuccessMergesServerPatchAndQuotasWithoutLocalVitality() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val service = FakeFeedService { _, _ ->
            loadFeedMutation("fixtures/a1t02/feed_success.json")
        }
        val feature = FeedFeatureModel(
            session = store.asReader(),
            feedService = service,
            patchApplier = store.asPatchApplier(),
            clientIds = FeedClientIdStore(),
            accountUserId = account,
        )
        val methodNames = FeedFeatureModel::class.java.methods.map { it.name }
        val serverStage = loadFeedMutation("fixtures/a1t02/feed_success.json").patch.spirit?.stage

        feature.submitFood()

        assertEquals(2, store.snapshotVersion)
        // Stage follows server spirit patch only — Feature must not invent vitality.
        assertEquals(serverStage, store.snapshot?.spirit?.stage)
        assertEquals(1, store.snapshot?.quotas?.single { it.capability == "food" }?.used)
        assertEquals("今日 1/3", feature.foodQuota?.text)
        assertEquals(FeedKind.FOOD, feature.lastMutation?.resource?.kind)
        assertNull(feature.mutationError)
        for (banned in listOf(
            "increaseBond",
            "adjustHunger",
            "adjustEnergy",
            "adjustMood",
            "setStatus",
            "setStage",
            "bumpUsed",
            "decrementQuota",
        )) {
            assertFalse(methodNames.any { it.contains(banned, ignoreCase = true) })
        }
        assertTrue(
            runCatching { FeedSettlementBan.increaseBondFromFeed(0) }.isFailure,
        )
        assertTrue(
            runCatching {
                FeedSettlementBan.bumpUsedLocally(
                    store.snapshot!!.quotas.single { it.capability == "food" },
                )
            }.isFailure,
        )
    }

    @Test
    fun failureLeavesSnapshotAndQuotasUntouched() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/full_user.json"))
        val beforeVersion = store.snapshotVersion
        val beforeQuotas = store.snapshot!!.quotas
        val service = FakeFeedService()
        service.failWith = FeedMutationError.NetworkUnavailable
        val feature = FeedFeatureModel(
            session = store.asReader(),
            feedService = service,
            patchApplier = store.asPatchApplier(),
            clientIds = FeedClientIdStore(),
            accountUserId = account,
        )

        feature.submitFood()

        assertEquals(beforeVersion, store.snapshotVersion)
        assertEquals(beforeQuotas, store.snapshot!!.quotas)
        assertEquals(FeedMutationError.NetworkUnavailable, feature.mutationError)
        assertNull(feature.lastMutation)
    }

    @Test
    fun exhaustedQuotaBlocksSubmitWithoutLocalBump() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        store.apply(
            SessionPatch(
                snapshotVersion = 1,
                quotas = listOf(
                    QuotaUsage("food", used = 3, limit = 3, resetAt = "2026-09-08T16:00:00Z"),
                ),
            ),
        )
        val service = FakeFeedService()
        val feature = FeedFeatureModel(
            session = store.asReader(),
            feedService = service,
            patchApplier = store.asPatchApplier(),
            clientIds = FeedClientIdStore(),
            accountUserId = account,
        )
        assertFalse(feature.canSubmit(FeedKind.FOOD))
        feature.submitFood()
        assertEquals(0, service.callCount)
        assertEquals(FeedMutationError.QuotaExhausted, feature.mutationError)
        assertEquals(3, store.snapshot!!.quotas.single().used)
    }

    @Test
    fun knowledgeAndEmotionClearDraftsAfterSuccess() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val service = FakeFeedService()
        val feature = FeedFeatureModel(
            session = store.asReader(),
            feedService = service,
            patchApplier = store.asPatchApplier(),
            clientIds = FeedClientIdStore(),
            accountUserId = account,
        )
        feature.knowledgeDraft = "今天学了地图"
        feature.submitKnowledge()
        assertEquals("", feature.knowledgeDraft)
        assertNotNull(feature.lastMutation)
        assertEquals(FeedPayload.Knowledge("今天学了地图"), service.lastPayload)

        feature.emotionKind = FeedEmotionKind.ANXIOUS
        feature.emotionNote = "面试"
        feature.submitEmotion()
        assertNull(feature.emotionKind)
        assertEquals("", feature.emotionNote)
        assertTrue(service.lastPayload is FeedPayload.Emotion)
    }

    @Test
    fun stableClientIdReusedUntilSuccess() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val ids = FeedClientIdStore()
        val service = FakeFeedService()
        service.failWith = FeedMutationError.NetworkUnavailable
        val feature = FeedFeatureModel(
            session = store.asReader(),
            feedService = service,
            patchApplier = store.asPatchApplier(),
            clientIds = ids,
            accountUserId = account,
        )
        feature.submitFood()
        val first = feature.lastUsedClientId
        assertNotNull(first)
        assertEquals(first, ids.peek(FeedClientIdStore.keyFor(FeedKind.FOOD), account))

        service.failWith = null
        feature.submitFood()
        assertEquals(first, feature.lastUsedClientId)
        assertNull(ids.peek(FeedClientIdStore.keyFor(FeedKind.FOOD), account))
    }

    private fun loadBootstrap(path: String) =
        BootstrapMapper.toDomain(json.decodeFromString(bootstrapSerializer, readResource(path)))

    private fun loadFeedMutation(path: String) =
        FeedMutationMapper.toDomain(
            requireNotNull(json.decodeFromString(mutationSerializer, readResource(path)).data),
        )

    private fun readResource(path: String): String {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return stream.bufferedReader().use { it.readText() }
    }
}
