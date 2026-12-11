package com.kelin.app.feature.craft

import com.kelin.app.core.error.AppError
import com.kelin.app.core.error.CraftWriteInvalidField
import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asReader
import com.kelin.app.data.craft.CraftMapper
import com.kelin.app.data.craft.CraftPaths
import com.kelin.app.data.craft.FakeCraftService
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.dto.CraftDeleteRequestDto
import com.kelin.app.data.network.dto.CraftVisibilityRequestDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.data.v3.V3ClientIdStore
import com.kelin.app.domain.model.BootstrapSnapshot
import com.kelin.app.domain.model.CraftCreateDraft
import com.kelin.app.domain.model.CraftCreatePayload
import com.kelin.app.domain.model.CraftRequestException
import com.kelin.app.domain.model.CraftSkillDetail
import com.kelin.app.domain.model.CraftSkillPage
import com.kelin.app.domain.model.CraftSkillSummary
import com.kelin.app.domain.rules.CraftPresentationRules
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class CraftDetailTest {
    private val json = KelinJson.api
    private val envelopeSerializer =
        ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())
    private val account = UUID.fromString("00000000-0000-4000-8000-0000000000a1")
    private val craftId = UUID.fromString("40000000-0000-4000-8000-0000000000c1")
    private val otherId = UUID.fromString("40000000-0000-4000-8000-0000000000c2")
    private val clientId = UUID.fromString("40000000-0000-4000-8000-0000000000d1")

    @Test
    fun craftIdParsesALowercaseUuidAndDeleteBodyIsOnlyClientId() {
        val raw = craftId.toString()
        assertEquals(raw, CraftPresentationRules.parseCraftId(raw)?.toString())
        assertNull(CraftPresentationRules.parseCraftId("rain-light"))

        val body = CraftMapper.deleteRequest(clientId)
        val keys = json.encodeToJsonElement(CraftDeleteRequestDto.serializer(), body).jsonObject.keys
        assertEquals(setOf("client_id"), keys)
        assertEquals("/craft/skills/$raw", CraftPaths.skill(craftId))
        assertEquals("/craft/skills/$raw/visibility", CraftPaths.visibility(craftId))
    }

    @Test
    fun saveKeepsServerPointsAndRetriesTheSamePatchId() = runTest {
        val service = FakeCraftService()
        service.seed(sample())
        val ids = V3ClientIdStore()
        val session = store("fixtures/bootstrap/just_created.json")
        val list = CraftFeatureModel(session.asReader(), service)
        service.enqueue(page(total = 1512, skill = sample().skill))
        list.refresh()

        val detail = detail(session, service, ids)
        detail.load()
        assertEquals("看灯", detail.detail?.skill?.title)
        assertEquals(12, detail.detail?.skill?.points)
        assertEquals(CraftPaths.skill(craftId), service.lastFetchPath)

        assertNull(detail.save(CraftCreateDraft("  ", "灯", "先看暗处。", "")))
        assertEquals(CraftWriteInvalidField.TITLE, detail.highlightedField)
        assertNull(service.lastUpdatePath)

        service.mutationFailures += AppError.IdempotencyInProgress
        service.mutationFailures += AppError.IdempotencyInProgress
        val saved = requireNotNull(
            detail.save(CraftCreateDraft("守夜", "灯", "先看暗处。", "")),
        )
        assertEquals("守夜", saved.skill.title)
        assertEquals(12, saved.skill.points)
        assertEquals("门边学徒", saved.skill.rankName)
        assertEquals(3, service.updateClientIds.size)
        assertEquals(1, service.updateClientIds.toSet().size)
        assertNull(ids.peek(V3ClientIdStore.craftPatch(craftId), account))
        assertNull(ids.peek(V3ClientIdStore.CRAFT_CREATE, account))
        assertEquals(1512, list.totalPoints)
        assertEquals("看灯", list.skills.single().title)
    }

    @Test
    fun samePatchReplaysAndADifferentBodyConflicts() = runTest {
        val service = FakeCraftService()
        service.seed(sample())
        val payload = CraftCreatePayload("守夜", listOf("灯"), "先看暗处。", emptyList())
        val body = CraftMapper.createRequest(clientId, payload)
        val first = service.updateSkill(craftId, body)
        val again = service.updateSkill(craftId, body)
        assertEquals(first.skill.id, again.skill.id)
        assertEquals(12, again.skill.points)
        val changed = CraftMapper.createRequest(
            clientId,
            payload.copy(title = "煎茶"),
        )
        val conflict = try {
            service.updateSkill(craftId, changed)
            null
        } catch (error: CraftRequestException) {
            error
        }
        assertEquals(AppError.IdempotencyConflict, requireNotNull(conflict).error)
    }

    @Test
    fun visibilityKeepsPointsAndDeleteReloadsTheServerTotal() = runTest {
        val service = FakeCraftService()
        service.seed(sample())
        val ids = V3ClientIdStore()
        val session = store("fixtures/bootstrap/just_created.json")
        val list = CraftFeatureModel(session.asReader(), service)
        service.enqueue(page(total = 1512, skill = sample().skill))
        list.refresh()
        val detail = detail(session, service, ids)

        val hidden = requireNotNull(detail.setPublic(false))
        assertFalse(hidden.skill.isPublic)
        assertEquals(12, hidden.skill.points)
        assertEquals(CraftPaths.visibility(craftId), service.lastVisibilityPath)
        val visibilityKeys = json.encodeToJsonElement(
            CraftVisibilityRequestDto.serializer(),
            requireNotNull(service.lastVisibilityBody),
        ).jsonObject.keys
        assertEquals(setOf("client_id", "visibility"), visibilityKeys)
        assertNull(ids.peek(V3ClientIdStore.craftVisibility(craftId), account))

        var totalBeforeReload = -1
        val deleted = detail.delete {
            totalBeforeReload = list.totalPoints
            service.enqueue(page(total = 1490, skill = sample().skill.copy(id = otherId, title = "守夜")))
            list.refresh()
        }
        assertTrue(deleted)
        assertEquals(1512, totalBeforeReload)
        assertEquals(1490, list.totalPoints)
        assertEquals("守夜", list.skills.single().title)
        assertTrue(detail.isDeleted)
        val deleteKeys = json.encodeToJsonElement(
            CraftDeleteRequestDto.serializer(),
            requireNotNull(service.lastDeleteBody),
        ).jsonObject.keys
        assertEquals(setOf("client_id"), deleteKeys)
        assertEquals(CraftPaths.skill(craftId), service.lastDeletePath)
        assertNull(ids.peek(V3ClientIdStore.craftDelete(craftId), account))
        assertEquals(1, session.snapshotVersion)
    }

    @Test
    fun deleteReplayUsesTheSameClientId() = runTest {
        val service = FakeCraftService()
        service.seed(sample())
        val body = CraftMapper.deleteRequest(clientId)
        val first = service.deleteSkill(craftId, body)
        val again = service.deleteSkill(craftId, body)
        assertTrue(first.deleted)
        assertEquals(first.id, again.id)
    }

    @Test
    fun missingSpiritDoesNotFetchOrDelete() = runTest {
        val service = FakeCraftService()
        service.seed(sample())
        val ids = V3ClientIdStore()
        val detail = detail(store("fixtures/bootstrap/no_spirit.json"), service, ids)
        detail.load()
        assertEquals(AppError.NotFound, detail.loadError)
        assertNull(detail.detail)
        assertNull(service.lastFetchPath)
        assertFalse(detail.delete { })
        assertNull(service.lastDeleteBody)
        assertTrue(service.deleteClientIds.isEmpty())
    }

    private fun sample() = CraftSkillDetail(
        skill = CraftSkillSummary(
            id = craftId,
            title = "看灯",
            isPublic = true,
            points = 12,
            rankName = "门边学徒",
            pointsToNext = 88,
            atMaxRank = false,
            updatedAt = "2026-11-04T00:00:00Z",
        ),
        keywords = listOf("灯"),
        description = "先看暗处。",
        referenceLinks = emptyList(),
    )

    private fun page(total: Int, skill: CraftSkillSummary) = CraftSkillPage(
        totalPoints = total,
        skills = listOf(skill),
        nextCursor = null,
        hasMore = false,
    )

    private fun detail(
        session: SessionStore,
        service: FakeCraftService,
        ids: V3ClientIdStore,
    ) = CraftSkillDetailModel(
        craftId = craftId,
        session = session.asReader(),
        craftService = service,
        clientIds = ids,
        accountUserId = account,
    )

    private fun store(path: String): SessionStore = SessionStore().also { it.replace(load(path)) }

    private fun load(path: String): BootstrapSnapshot {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        val raw = stream.bufferedReader().use { it.readText() }
        return BootstrapMapper.toDomain(json.decodeFromString(envelopeSerializer, raw))
    }
}
