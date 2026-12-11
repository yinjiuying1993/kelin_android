package com.kelin.app.feature.craft

import com.kelin.app.core.error.AppError
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asReader
import com.kelin.app.data.craft.CraftMapper
import com.kelin.app.data.craft.CraftPaths
import com.kelin.app.data.craft.FakeCraftService
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.dto.CraftSelfTestTurnRequestDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.domain.model.BootstrapSnapshot
import com.kelin.app.domain.model.CraftRequestException
import com.kelin.app.domain.model.CraftSelfTestLine
import com.kelin.app.domain.rules.CraftSelfTestRules
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class CraftSelfTestTest {
    private val json = KelinJson.api
    private val envelopeSerializer =
        ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())
    private val craftId = UUID.fromString("40000000-0000-4000-8000-0000000000c1")
    private val ticket = UUID.fromString("40000000-0000-4000-8000-000000000099")

    @Test
    fun turnTextIsOneToFiveHundredCharactersAndTheBodyHasNoHistory() {
        val blank = assertThrows(CraftRequestException::class.java) {
            CraftSelfTestRules.normalizedTurnText("   ")
        }
        assertEquals(AppError.InvalidInput(null), blank.error)
        val fiveHundred = "字".repeat(500)
        assertEquals(fiveHundred, CraftSelfTestRules.normalizedTurnText("  $fiveHundred  "))
        assertThrows(CraftRequestException::class.java) {
            CraftSelfTestRules.normalizedTurnText("a".repeat(501))
        }

        val body = CraftMapper.selfTestTurn(ticket, "你好")
        val encoded = json.encodeToJsonElement(CraftSelfTestTurnRequestDto.serializer(), body).jsonObject
        assertEquals(setOf("ticket", "text"), encoded.keys)
        assertFalse(encoded.containsKey("history"))
        assertEquals(CraftPaths.selfTest(craftId), "/craft/skills/$craftId/self-test")
        assertEquals(CraftPaths.SELF_TEST_TURNS, "/craft/self-test/turns")
    }

    @Test
    fun repliesAreShownAsReturnedAndTheNextTurnDoesNotSendThem() = runTest {
        val service = FakeCraftService()
        service.selfTestTicket = ticket
        service.turnReplies += "自测回复"
        service.turnReplies += "水温可以再等等。"
        val model = model(service, craftId)
        model.begin()
        assertEquals(ticket, model.ticket)
        assertEquals("2026-11-04T01:00:00Z", model.expiresAt)
        assertEquals(CraftPaths.selfTest(craftId), service.lastStartPath)
        assertTrue(service.turnBodies.isEmpty())

        model.send("  今天水温多少合适？  ")
        model.send("再问一句")
        assertEquals(
            listOf(
                CraftSelfTestLine.User("今天水温多少合适？"),
                CraftSelfTestLine.Reply("自测回复"),
                CraftSelfTestLine.User("再问一句"),
                CraftSelfTestLine.Reply("水温可以再等等。"),
            ),
            model.lines,
        )
        assertEquals(listOf("今天水温多少合适？", "再问一句"), service.turnBodies.map { it.text })
        assertTrue(service.turnBodies.all { it.ticket == ticket.toString() })
        assertEquals(setOf("ticket", "text"), json.encodeToJsonElement(
            CraftSelfTestTurnRequestDto.serializer(),
            service.turnBodies.last(),
        ).jsonObject.keys)
    }

    @Test
    fun anExpiredTicketAsksForANewSelfTest() = runTest {
        val service = FakeCraftService()
        val model = model(service, craftId)
        model.begin()
        service.turnFailure = AppError.NotFound
        model.send("还在吗")
        assertNull(model.ticket)
        assertEquals(CraftSelfTestRules.TICKET_EXPIRED, model.statusMessage)
        assertTrue(model.inputDisabled)
        assertTrue(model.lines.none { it is CraftSelfTestLine.Reply })

        service.turnFailure = null
        service.selfTestTicket = UUID.fromString("40000000-0000-4000-8000-000000000098")
        model.restart()
        assertEquals(service.selfTestTicket, model.ticket)
        assertFalse(model.inputDisabled)
        assertTrue(model.lines.isEmpty())
    }

    @Test
    fun blankTextAndAMissingSkillDoNotSend() = runTest {
        val service = FakeCraftService()
        val ready = model(service, craftId)
        ready.begin()
        ready.send("   ")
        assertEquals("检查后再试一次。", ready.statusMessage)
        assertTrue(service.turnBodies.isEmpty())
        assertEquals(
            "检查后再试一次。",
            ErrorCopy.app(AppError.InvalidInput(null)).message,
        )

        val blockedService = FakeCraftService()
        val blocked = model(blockedService, craftId = null)
        blocked.begin()
        assertEquals(CraftSelfTestRules.NEED_SKILL, blocked.statusMessage)
        assertTrue(blocked.inputDisabled)
        assertNull(blockedService.lastStartPath)

        val noSpiritService = FakeCraftService()
        val noSpirit = CraftSelfTestModel(
            craftId = craftId,
            session = store("fixtures/bootstrap/no_spirit.json").asReader(),
            craftService = noSpiritService,
        )
        noSpirit.begin()
        assertEquals("还传不了艺", noSpirit.statusMessage)
        assertNull(noSpiritService.lastStartPath)
    }

    private fun model(service: FakeCraftService, craftId: UUID?) = CraftSelfTestModel(
        craftId = craftId,
        session = store("fixtures/bootstrap/just_created.json").asReader(),
        craftService = service,
    )

    private fun store(path: String): SessionStore = SessionStore().also { it.replace(load(path)) }

    private fun load(path: String): BootstrapSnapshot {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        val raw = stream.bufferedReader().use { it.readText() }
        return BootstrapMapper.toDomain(json.decodeFromString(envelopeSerializer, raw))
    }
}
