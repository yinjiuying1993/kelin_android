package com.kelin.app.feature.ask

import com.kelin.app.core.error.AppError
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asReader
import com.kelin.app.data.ask.AskMapper
import com.kelin.app.data.ask.AskPaths
import com.kelin.app.data.ask.FakeAskService
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.AskQuestionDetailDto
import com.kelin.app.data.network.dto.AskTurnRequestDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.data.v3.V3ClientIdStore
import com.kelin.app.domain.model.AskQuestion
import com.kelin.app.domain.model.AskTurn
import com.kelin.app.domain.model.AskTurnRole
import com.kelin.app.domain.model.BootstrapSnapshot
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class AskQuestionDetailTest {
    private val json = KelinJson.api
    private val account = UUID.fromString("00000000-0000-4000-8000-0000000000a1")
    private val questionId = UUID.fromString("40000000-0000-4000-8000-0000000000b1")
    private val clientId = UUID.fromString("40000000-0000-4000-8000-0000000000d1")

    @Test
    fun detailKeepsTurnOrderAndFollowBodyHasNoHistory() {
        val decoded = json.decodeFromString(
            ApiEnvelopeDto.serializer(AskQuestionDetailDto.serializer()),
            """
            {
              "ok": true,
              "data": {
                "id": "40000000-0000-4000-8000-0000000000b1",
                "question": "追问测试",
                "spirit_name": "雾生",
                "official": false,
                "rank_name": "门边学徒",
                "rated": false,
                "rating": null,
                "turns": [
                  {"role": "user", "text": "追问测试"},
                  {"role": "spirit", "text": "首答"},
                  {"role": "user", "text": "再问一下"},
                  {"role": "spirit", "text": "续答"}
                ]
              },
              "request_id": "req-ask-detail",
              "server_time": "2026-11-04T00:00:00Z"
            }
            """.trimIndent(),
        )
        val detail = AskMapper.toDomain(requireNotNull(decoded.data))
        assertEquals(listOf("追问测试", "首答", "再问一下", "续答"), detail.turns.map { it.text })
        assertFalse(detail.rated)

        val body = AskMapper.followRequest(clientId, "再问一下")
        val keys = json.encodeToJsonElement(AskTurnRequestDto.serializer(), body).jsonObject.keys
        assertEquals(setOf("client_id", "text"), keys)
        assertFalse(keys.contains("turns"))
        assertEquals("/ask/questions/$questionId/turns", AskPaths.turns(questionId))
    }

    @Test
    fun followUpAppendsTheServerReplyThenReloadsTheDetail() = runTest {
        val service = FakeAskService()
        service.seed(sample(rated = false))
        service.followReply = "续答文案"
        val ids = V3ClientIdStore()
        val session = store("fixtures/bootstrap/just_created.json")
        val model = model(session, service, ids)
        model.load()
        assertEquals(2, model.question?.turns?.size)
        model.sendFollowUp("  第二问  ")
        assertEquals(
            listOf("首问", "首答", "第二问", "续答文案"),
            model.question?.turns?.map { it.text },
        )
        assertEquals(listOf("第二问"), service.followBodies.map { it.text })
        assertEquals(AskPaths.turns(questionId), service.lastFollowPath)
        assertEquals(AskPaths.question(questionId), service.lastPath)
        assertNull(ids.peek(V3ClientIdStore.askTurn(questionId), account))
        assertEquals(1, session.snapshotVersion)
    }

    @Test
    fun askClosedRemovesTheDraftTurnAndBlocksAnotherSend() = runTest {
        val service = FakeAskService()
        service.seed(sample(rated = false))
        val ids = V3ClientIdStore()
        val model = model(store("fixtures/bootstrap/just_created.json"), service, ids)
        model.load()
        service.seed(sample(rated = true))
        model.sendFollowUp("已评价后追问")
        assertEquals(AppError.AskClosed, model.followError)
        assertEquals("已经评过分，不能再追问。", ErrorCopy.app(requireNotNull(model.followError)).message)
        assertEquals(listOf("首问", "首答"), model.question?.turns?.map { it.text })
        assertNull(model.question?.rating)
        assertFalse(model.canSendFollowUp)
        model.sendFollowUp("再来一次")
        assertEquals(1, service.followBodies.size)
        assertTrue(ids.peek(V3ClientIdStore.askTurn(questionId), account) != null)
    }

    @Test
    fun aFailedReloadKeepsTheReplyThatJustArrived() = runTest {
        val service = FakeAskService()
        service.seed(sample(rated = false))
        service.followReply = "另一句"
        val model = model(store("fixtures/bootstrap/just_created.json"), service, V3ClientIdStore())
        model.load()
        service.failNextFetch = true
        model.sendFollowUp("再问一下")
        assertEquals("另一句", model.question?.turns?.last()?.text)
        assertEquals(4, model.question?.turns?.size)
    }

    @Test
    fun missingSpiritAndABlankTurnDoNotSend() = runTest {
        val service = FakeAskService()
        service.seed(sample(rated = false))
        val blocked = AskQuestionDetailModel(
            questionId = questionId,
            session = store("fixtures/bootstrap/no_spirit.json").asReader(),
            askService = service,
        )
        blocked.load()
        assertEquals("还问不了艺", blocked.statusMessage)
        assertNull(service.lastPath)

        val model = model(store("fixtures/bootstrap/just_created.json"), service, V3ClientIdStore())
        model.load()
        model.sendFollowUp("   ")
        assertEquals(AppError.InvalidInput(null), model.followError)
        assertTrue(service.followBodies.isEmpty())
    }

    private fun sample(rated: Boolean) = AskQuestion(
        id = questionId,
        question = "首问",
        spiritName = "雾生",
        spiritId = null,
        official = false,
        rankName = "门边学徒",
        skillTitle = null,
        rated = rated,
        rating = if (rated) "满意" else null,
        turns = listOf(
            AskTurn(AskTurnRole.USER, "首问"),
            AskTurn(AskTurnRole.SPIRIT, "首答"),
        ),
    )

    private fun model(session: SessionStore, service: FakeAskService, ids: V3ClientIdStore) =
        AskQuestionDetailModel(
            questionId = questionId,
            session = session.asReader(),
            askService = service,
            clientIds = ids,
            accountUserId = account,
        )

    private fun store(path: String): SessionStore = SessionStore().also { it.replace(load(path)) }

    private fun load(path: String): BootstrapSnapshot {
        val envelope = ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return BootstrapMapper.toDomain(json.decodeFromString(envelope, stream.bufferedReader().use { it.readText() }))
    }
}
