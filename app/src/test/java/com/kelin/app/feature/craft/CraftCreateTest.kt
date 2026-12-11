package com.kelin.app.feature.craft

import com.kelin.app.core.error.AppError
import com.kelin.app.core.error.CraftWriteInvalidField
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asReader
import com.kelin.app.data.craft.CraftMapper
import com.kelin.app.data.craft.CraftPaths
import com.kelin.app.data.craft.FakeCraftService
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.dto.CraftSkillDetailDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.data.v3.V3ClientIdStore
import com.kelin.app.domain.model.BootstrapSnapshot
import com.kelin.app.domain.model.CraftCreateDraft
import com.kelin.app.domain.model.CraftRequestException
import com.kelin.app.domain.rules.CraftCreateRules
import com.kelin.app.domain.rules.CraftPresentationRules
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class CraftCreateTest {
    private val json = KelinJson.api
    private val envelopeSerializer =
        ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())
    private val account = UUID.fromString("00000000-0000-4000-8000-0000000000a1")
    private val clientId = UUID.fromString("40000000-0000-4000-8000-0000000000d1")

    @Test
    fun normalizeSplitsLinesAndRejectsAnEmptyTitle() {
        val payload = CraftCreateRules.normalize(
            CraftCreateDraft(
                title = "  泡茶  ",
                keywords = "水温\n\n闷泡",
                description = "先烧水。",
                referenceLinks = "https://a.example\nhttps://b.example",
            ),
        )
        assertEquals("泡茶", payload.title)
        assertEquals(listOf("水温", "闷泡"), payload.keywords)
        assertEquals(listOf("https://a.example", "https://b.example"), payload.referenceLinks)
        assertEquals("先烧水。", payload.description)

        val empty = assertThrows(CraftRequestException::class.java) {
            CraftCreateRules.normalize(CraftCreateDraft("  ", "词", "正文", ""))
        }
        assertEquals(AppError.InvalidInput("title"), empty.error)
    }

    @Test
    fun createBodyUsesDescriptionAndKeepsANullRank() {
        val payload = CraftCreateRules.normalize(
            CraftCreateDraft("泡茶", "水温", "先烧水。", ""),
        )
        val request = CraftMapper.createRequest(clientId, payload)
        val keys = json.encodeToJsonElement(
            com.kelin.app.data.network.dto.CraftSkillWriteRequestDto.serializer(),
            request,
        ).jsonObject.keys
        assertEquals(
            setOf("client_id", "title", "keywords", "description", "reference_links"),
            keys,
        )
        assertEquals(CraftPaths.SKILLS, "/craft/skills")

        val detail = json.decodeFromString(
            ApiEnvelopeDto.serializer(CraftSkillDetailDto.serializer()),
            """
            {
              "ok": true,
              "data": {
                "id": "40000000-0000-4000-8000-0000000000c1",
                "title": "泡茶",
                "visibility": "public",
                "points": 0,
                "rank_name": null,
                "points_to_next": 1,
                "at_max_rank": false,
                "updated_at": "2026-11-03T02:00:00Z",
                "keywords": ["水温"],
                "description": "先烧水。",
                "reference_links": []
              },
              "request_id": "req-craft-create",
              "server_time": "2026-11-03T02:00:00Z"
            }
            """.trimIndent(),
        )
        val created = CraftMapper.toDomain(requireNotNull(detail.data))
        assertEquals("泡茶", created.skill.title)
        assertEquals(listOf("水温"), created.keywords)
        assertEquals("先烧水。", created.description)
        assertTrue(created.skill.isPublic)
        assertNull(created.skill.rankName)
        assertEquals(1, created.skill.pointsToNext)
        assertEquals(1000, CraftPresentationRules.treasury(0).redeemGap)
    }

    @Test
    fun sameClientIdReplaysAndADifferentBodyConflicts() = runTest {
        val service = FakeCraftService()
        val first = service.createSkill(clientId, "泡茶", listOf("水温"), "先烧水。", emptyList())
        val again = service.createSkill(clientId, "泡茶", listOf("水温"), "先烧水。", emptyList())
        assertEquals(first.skill.id, again.skill.id)
        val conflict = try {
            service.createSkill(clientId, "煎茶", listOf("水温"), "先烧水。", emptyList())
            null
        } catch (error: CraftRequestException) {
            error
        }
        val rejected = requireNotNull(conflict)
        assertEquals(AppError.IdempotencyConflict, rejected.error)
        assertEquals("同一操作换了内容，稍后再试。", ErrorCopy.app(rejected.error).message)
    }

    @Test
    fun submitKeepsTheClientIdUntilTheServerAcceptsIt() = runTest {
        val service = FakeCraftService()
        val ids = V3ClientIdStore()
        val session = store("fixtures/bootstrap/just_created.json")
        val model = model(session, service, ids)
        service.createFailures += AppError.InvalidInput("keywords")
        val draft = CraftCreateDraft("泡茶", "水温", "先烧水。", "")
        assertNull(model.create(draft))
        assertEquals(CraftWriteInvalidField.KEYWORDS, model.highlightedField)
        assertEquals("关键词需要再改一改。", ErrorCopy.app(requireNotNull(model.submitError)).message)
        val kept = ids.peek(V3ClientIdStore.CRAFT_CREATE, account)
        assertEquals(kept, service.createClientIds.single())

        service.createFailures += AppError.IdempotencyInProgress
        service.createFailures += AppError.IdempotencyInProgress
        val created = requireNotNull(model.create(draft))
        assertEquals(listOf("水温"), service.lastKeywords)
        assertEquals(4, service.createClientIds.size)
        assertEquals(1, service.createClientIds.toSet().size)
        assertNull(ids.peek(V3ClientIdStore.CRAFT_CREATE, account))
        assertEquals(created.skill.id, model.lastCreated?.skill?.id)
        assertTrue(model.skills.isEmpty())
        assertEquals(0, model.totalPoints)
        assertEquals(1, session.snapshotVersion)

        val second = requireNotNull(model.create(draft))
        assertTrue(second.skill.id != created.skill.id)
        assertEquals(CraftPaths.SKILLS, service.lastCreatePath)
    }

    @Test
    fun missingSpiritOfflineAndEmptyTitleDoNotSend() = runTest {
        val service = FakeCraftService()
        val ids = V3ClientIdStore()
        val blocked = model(store("fixtures/bootstrap/no_spirit.json"), service, ids)
        assertNull(blocked.create(CraftCreateDraft("泡茶", "水温", "先烧水。", "")))
        assertEquals(AppError.NotFound, blocked.submitError)
        assertTrue(service.createClientIds.isEmpty())

        val offline = model(store("fixtures/bootstrap/just_created.json"), service, ids)
        offline.isOffline = true
        assertNull(offline.create(CraftCreateDraft("泡茶", "水温", "先烧水。", "")))
        assertEquals(AppError.NetworkUnavailable, offline.submitError)

        val local = model(store("fixtures/bootstrap/just_created.json"), service, ids)
        assertNull(local.create(CraftCreateDraft("  ", "水温", "先烧水。", "")))
        assertEquals(CraftWriteInvalidField.TITLE, local.highlightedField)
        assertTrue(service.createClientIds.isEmpty())
        assertNull(ids.peek(V3ClientIdStore.CRAFT_CREATE, account))
    }

    private fun model(
        session: SessionStore,
        service: FakeCraftService,
        ids: V3ClientIdStore,
    ) = CraftFeatureModel(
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
