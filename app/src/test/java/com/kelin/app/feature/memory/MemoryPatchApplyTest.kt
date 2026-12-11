package com.kelin.app.feature.memory

import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asPatchApplier
import com.kelin.app.core.session.asReader
import com.kelin.app.data.memory.FakeMemoryService
import com.kelin.app.data.memory.MemoryClientIdStore
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.dto.MutationResultDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.data.network.mapper.SessionPatchMapper
import com.kelin.app.domain.model.MemoryPublic
import com.kelin.app.domain.model.MemoryStatus
import com.kelin.app.domain.model.MemoryType
import com.kelin.app.domain.model.SessionPatch
import com.kelin.app.domain.rules.ClientSettlementBan
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class MemoryPatchApplyTest {
    private val json = KelinJson.api
    private val bootstrapSerializer =
        ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())
    private val mutationSerializer =
        ApiEnvelopeDto.serializer(MutationResultDto.serializer())
    private val account = UUID.fromString("10000000-0000-4000-8000-000000000001")

    @Test
    fun fixtureMapperMarksClearAndCorrectPatchShapes() {
        val correct = loadMutation("fixtures/memories/mutations/patch_correct_success.json")
        assertFalse(correct.clearsAllMemories)
        assertEquals(1, correct.memoriesUpsert.size)
        assertEquals("请叫我阿年", correct.memoriesUpsert.first().summary)
        assertEquals(90, correct.memoriesUpsert.first().salience)
        assertNull(correct.spirit)
        assertTrue(correct.memoryTombstones.isEmpty())

        val deleted = loadMutation("fixtures/memories/mutations/delete_success.json")
        assertEquals(1, deleted.memoryTombstones.size)
        assertTrue(deleted.memoriesUpsert.isEmpty())

        val clear = loadMutation("fixtures/memories/mutations/clear_success.json")
        assertTrue(clear.clearsAllMemories)
        assertEquals("memory_clear", clear.resource?.type)
        assertTrue(clear.memoriesUpsert.isEmpty())
        assertTrue(clear.memoryTombstones.isEmpty())
    }

    @Test
    fun correctSuccessMergesServerPatchIntoStoreWithoutInventingTraits() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val memory = sample(summary = "不要叫宝宝，要叫阿年")
        val service = FakeMemoryService(initialItems = listOf(memory))
        val feature = MemoryFeatureModel(
            session = store.asReader(),
            memoryService = service,
            patchApplier = store.asPatchApplier(),
            clientIds = MemoryClientIdStore(),
            accountUserId = account,
        )
        feature.reload()
        feature.select(memory.id)
        feature.correctionDraft = "请叫我阿年"
        val spiritBefore = store.snapshot?.spirit
        val stageBefore = spiritBefore?.stage
        val nameBefore = spiritBefore?.name

        feature.submitCorrect()

        assertEquals(2, store.snapshotVersion)
        val updated = requireNotNull(store.snapshot?.latestMemories?.firstOrNull { it.id == memory.id })
        assertEquals("请叫我阿年", updated.summary)
        assertEquals(memory.salience, updated.salience)
        assertEquals(memory.confidence, updated.confidence, 0.0)
        assertEquals(memory.type, updated.type)
        assertEquals(stageBefore, store.snapshot?.spirit?.stage)
        assertEquals(nameBefore, store.snapshot?.spirit?.name)
        assertEquals("请叫我阿年", feature.items.first().summary)
        for (field in ClientSettlementBan.forbiddenLocalMutations) {
            assertFalse(
                MemoryFeatureModel::class.java.methods.any {
                    it.name.contains(field, ignoreCase = true)
                },
            )
        }
    }

    @Test
    fun emptyUpsertDoesNotInventLocalSummaryInStore() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val memory = sample(summary = "原始摘要")
        // Pre-seed store via a synthetic patch so latestMemories has the row.
        store.apply(
            SessionPatch(
                snapshotVersion = 1,
                memoriesUpsert = listOf(memory),
            ),
        )
        assertEquals("原始摘要", store.snapshot!!.latestMemories.first().summary)

        val emptyPatch = SessionPatch(
            snapshotVersion = 2,
            memoriesUpsert = emptyList(),
            memoryTombstones = emptyList(),
        )
        store.apply(emptyPatch)
        assertEquals("原始摘要", store.snapshot!!.latestMemories.first().summary)
        assertEquals(2, store.snapshotVersion)
    }

    @Test
    fun sealAndDeleteRemoveFromStoreViaServerPatchOnly() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val memory = sample()
        store.apply(SessionPatch(snapshotVersion = 1, memoriesUpsert = listOf(memory)))
        val service = FakeMemoryService(initialItems = listOf(memory))
        service.nextSnapshotVersion = 2
        val feature = MemoryFeatureModel(
            session = store.asReader(),
            memoryService = service,
            patchApplier = store.asPatchApplier(),
            clientIds = MemoryClientIdStore(),
            accountUserId = account,
        )
        feature.reload()
        feature.select(memory.id)
        feature.submitSeal()

        assertTrue(store.snapshot!!.latestMemories.none { it.id == memory.id })
        assertTrue(feature.items.isEmpty())
        assertEquals("sealed", feature.lastMutation?.resourceStatus)
        assertEquals(
            loadBootstrap("fixtures/bootstrap/just_created.json").spirit?.stage,
            store.snapshot?.spirit?.stage,
        )
    }

    @Test
    fun clearAllEmptiesLatestMemoriesThroughStore() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val a = sample(id = UUID.fromString("50000000-0000-4000-8000-000000000101"))
        val b = sample(
            id = UUID.fromString("50000000-0000-4000-8000-000000000102"),
            type = MemoryType.EMOTION,
            summary = "雨夜",
        )
        store.apply(SessionPatch(snapshotVersion = 1, memoriesUpsert = listOf(a, b)))
        val service = FakeMemoryService(initialItems = listOf(a, b))
        service.nextSnapshotVersion = 2
        val feature = MemoryFeatureModel(
            session = store.asReader(),
            memoryService = service,
            patchApplier = store.asPatchApplier(),
            clientIds = MemoryClientIdStore(),
            accountUserId = account,
        )
        feature.reload()
        feature.submitClearAll()

        assertTrue(feature.lastMutation!!.patch.clearsAllMemories)
        assertTrue(store.snapshot!!.latestMemories.isEmpty())
        assertTrue(feature.items.isEmpty())
        assertEquals(
            loadBootstrap("fixtures/bootstrap/just_created.json").spirit?.stage,
            store.snapshot?.spirit?.stage,
        )
    }

    @Test
    fun stalePatchIsRejectedAndDoesNotRewriteList() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/full_user.json")) // v184
        val memory = sample(
            id = store.snapshot!!.latestMemories.first().id,
            summary = store.snapshot!!.latestMemories.first().summary,
            type = store.snapshot!!.latestMemories.first().type,
        )
        val service = FakeMemoryService(initialItems = listOf(memory))
        service.nextSnapshotVersion = 2 // stale vs 184
        val feature = MemoryFeatureModel(
            session = store.asReader(),
            memoryService = service,
            patchApplier = store.asPatchApplier(),
            clientIds = MemoryClientIdStore(),
            accountUserId = account,
        )
        feature.reload()
        feature.select(memory.id)
        feature.correctionDraft = "请叫我阿年"
        val before = store.snapshot!!.latestMemories.first().summary

        feature.submitCorrect()

        assertEquals(184, store.snapshotVersion)
        assertTrue(store.needsBootstrapRefresh)
        assertEquals(before, store.snapshot!!.latestMemories.first().summary)
        assertEquals(com.kelin.app.domain.model.MemoryMutationError.Conflict, feature.mutationError)
    }

    private fun sample(
        id: UUID = UUID.fromString("50000000-0000-4000-8000-000000000101"),
        type: MemoryType = MemoryType.PREFERENCE,
        summary: String = "希望被叫阿年",
        status: MemoryStatus = MemoryStatus.ACTIVE,
    ): MemoryPublic =
        MemoryPublic(
            id = id,
            type = type,
            summary = summary,
            tags = emptyList(),
            salience = 42,
            confidence = 0.8,
            status = status,
            version = 1,
            createdAt = "2026-09-08T00:00:00Z",
        )

    private fun loadBootstrap(path: String) =
        BootstrapMapper.toDomain(json.decodeFromString(bootstrapSerializer, readResource(path)))

    private fun loadMutation(path: String): SessionPatch {
        val envelope = json.decodeFromString(mutationSerializer, readResource(path))
        return SessionPatchMapper.toDomain(requireNotNull(envelope.data))
    }

    private fun readResource(path: String): String {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return stream.bufferedReader().use { it.readText() }
    }
}
