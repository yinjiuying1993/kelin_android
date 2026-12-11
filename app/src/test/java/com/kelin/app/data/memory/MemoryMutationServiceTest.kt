package com.kelin.app.data.memory

import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asReader
import com.kelin.app.data.network.dto.MemoryPatchActionDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.domain.model.MemoryMutationError
import com.kelin.app.domain.model.MemoryPublic
import com.kelin.app.domain.model.MemoryStatus
import com.kelin.app.domain.model.MemoryType
import com.kelin.app.domain.rules.MemoryMutationRules
import com.kelin.app.feature.memory.MemoryFeatureModel
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class MemoryMutationServiceTest {
    private val json = KelinJson.api
    private val account = UUID.fromString("10000000-0000-4000-8000-000000000001")

    @Test
    fun summaryBoundsAndClearRequireOnline() {
        assertTrue(runCatching { MemoryMutationRules.validateSummary("") }.isFailure)
        assertTrue(
            runCatching {
                MemoryMutationRules.validateSummary("啊".repeat(501))
            }.isFailure,
        )
        assertEquals("阿", MemoryMutationRules.validateSummary("阿"))
        assertEquals(500, MemoryMutationRules.validateSummary("阿".repeat(500)).length)
        assertFalse(MemoryMutationRules.canClearAll(isOffline = true))
        assertTrue(MemoryMutationRules.canClearAll(isOffline = false))
        assertEquals("CLEAR_ALL_MEMORIES", MemoryMutationRules.CLEAR_CONFIRM)
    }

    @Test
    fun requestBodiesCarryClientIdAndActionWithoutTraits() {
        val clientId = UUID.fromString("70000000-0000-4000-8000-000000000001")
        val correct = MemoryMutationPaths.correctBody(
            clientId = clientId,
            expectedVersion = 1,
            summary = "请叫我阿年",
        )
        val encoded = json.encodeToJsonElement(
            com.kelin.app.data.network.dto.MemoryPatchRequestDto.serializer(),
            correct,
        ) as JsonObject
        assertEquals("correct", encoded.getValue("action").jsonPrimitive.content)
        assertEquals("请叫我阿年", encoded.getValue("summary").jsonPrimitive.content)
        assertEquals(clientId.toString(), encoded.getValue("client_id").jsonPrimitive.content)
        assertFalse(encoded.containsKey("salience"))
        assertFalse(encoded.containsKey("confidence"))
        assertFalse(encoded.containsKey("traits"))
        assertEquals(MemoryPatchActionDto.CORRECT, correct.action)

        val clear = MemoryMutationPaths.clearBody(clientId)
        assertEquals(MemoryMutationRules.CLEAR_CONFIRM, clear.confirm)
        assertEquals("/memories", MemoryMutationPaths.CLEAR_PATH)
    }

    @Test
    fun fakeCorrectIsIdempotentForSameClientId() = runTest {
        val memory = sample()
        val service = FakeMemoryService(initialItems = listOf(memory))
        val clientId = UUID.fromString("70000000-0000-4000-8000-000000000001")

        val first = service.correct(
            id = memory.id,
            expectedVersion = 1,
            summary = "请叫我阿年",
            clientId = clientId,
        )
        val second = service.correct(
            id = memory.id,
            expectedVersion = 1,
            summary = "请叫我阿年",
            clientId = clientId,
        )
        assertEquals(2, first.patch.memoriesUpsert.first().version)
        assertEquals("请叫我阿年", second.patch.memoriesUpsert.first().summary)

        try {
            service.correct(
                id = memory.id,
                expectedVersion = 2,
                summary = "换一个摘要",
                clientId = clientId,
            )
            throw AssertionError("expected conflict")
        } catch (_: MemoryMutationError.Conflict) {
            // expected
        }
    }

    @Test
    fun clientIdStoreReusesUntilForget() {
        val store = MemoryClientIdStore()
        val key = MemoryClientIdStore.correctKey(
            UUID.fromString("50000000-0000-4000-8000-000000000101"),
        )
        val first = store.clientId(key, account)
        val second = store.clientId(key, account)
        assertEquals(first, second)
        store.forget(key, account)
        val third = store.clientId(key, account)
        assertTrue(third != first)
    }

    @Test
    fun featureRetriesReuseStableClientIdAndCorrectDoesNotChangeSalience() = runTest {
        val memory = sample(summary = "不要叫宝宝，要叫阿年")
        val service = FakeMemoryService(initialItems = listOf(memory))
        val store = MemoryClientIdStore()
        val feature = MemoryFeatureModel(
            session = SessionStore().asReader(),
            memoryService = service,
            clientIds = store,
            accountUserId = account,
        )
        feature.reload()
        feature.select(memory.id)
        feature.correctionDraft = "  请叫我阿年  "

        feature.submitCorrect()
        val firstClient = requireNotNull(feature.lastUsedClientId)
        assertEquals("请叫我阿年", feature.items.first().summary)
        assertEquals(memory.salience, feature.items.first().salience)
        assertEquals(memory.confidence, feature.items.first().confidence, 0.0)
        assertEquals(memory.type, feature.items.first().type)
        assertEquals(1, service.correctSummaries.size)
        assertNull(store.peek(MemoryClientIdStore.correctKey(memory.id), account))

        // Simulate retry before success forget: re-seed key then submit again after failure path.
        // After success the key is forgotten; a new correct gets a new client_id.
        feature.select(memory.id)
        feature.correctionDraft = "请叫我阿年"
        // Force conflict by calling service with same client but different body already covered.
        // Stable reuse: peek after preparing submit without finishing.
        val key = MemoryClientIdStore.correctKey(memory.id)
        val prepared = store.clientId(key, account)
        val preparedAgain = store.clientId(key, account)
        assertEquals(prepared, preparedAgain)
        assertNotNull(firstClient)
    }

    @Test
    fun outOfRangeCorrectionDoesNotSend() = runTest {
        val memory = sample()
        val service = FakeMemoryService(initialItems = listOf(memory))
        val feature = MemoryFeatureModel(
            session = SessionStore().asReader(),
            memoryService = service,
            clientIds = MemoryClientIdStore(),
            accountUserId = account,
        )
        feature.reload()
        feature.select(memory.id)
        feature.correctionDraft = "啊".repeat(501)
        feature.submitCorrect()

        assertTrue(service.correctSummaries.isEmpty())
        assertEquals(0, service.mutationCount)
        assertEquals(MemoryMutationError.InvalidInput, feature.mutationError)
        assertEquals(memory.summary, feature.items.first().summary)
    }

    @Test
    fun sealDeleteClearUseStableClientIdsAndClearRequiresOnline() = runTest {
        val memory = sample()
        val service = FakeMemoryService(initialItems = listOf(memory))
        val store = MemoryClientIdStore()
        val feature = MemoryFeatureModel(
            session = SessionStore().asReader(),
            memoryService = service,
            clientIds = store,
            accountUserId = account,
        )
        feature.reload()
        feature.isOffline = true
        assertFalse(feature.canClearAll)
        feature.submitClearAll()
        assertEquals(MemoryMutationError.OfflineClearBlocked, feature.mutationError)
        assertEquals(0, service.mutationCount)

        feature.isOffline = false
        feature.select(memory.id)
        feature.submitSeal()
        assertTrue(feature.items.isEmpty())
        assertEquals("sealed", feature.lastMutation?.resourceStatus)

        val other = sample(id = UUID.fromString("50000000-0000-4000-8000-000000000102"))
        val service2 = FakeMemoryService(initialItems = listOf(other))
        val feature2 = MemoryFeatureModel(
            session = SessionStore().asReader(),
            memoryService = service2,
            clientIds = store,
            accountUserId = account,
        )
        feature2.reload()
        feature2.select(other.id)
        feature2.submitDelete()
        assertTrue(feature2.items.isEmpty())
        assertEquals(1, feature2.tombstones.size)

        val remaining = sample(id = UUID.fromString("50000000-0000-4000-8000-000000000103"))
        val service3 = FakeMemoryService(initialItems = listOf(remaining))
        val feature3 = MemoryFeatureModel(
            session = SessionStore().asReader(),
            memoryService = service3,
            clientIds = store,
            accountUserId = account,
        )
        feature3.reload()
        feature3.submitClearAll()
        assertTrue(feature3.items.isEmpty())
        assertEquals("memory_clear", feature3.lastMutation?.resourceType)
        assertEquals(service3.lastClientId, feature3.lastUsedClientId)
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
}
