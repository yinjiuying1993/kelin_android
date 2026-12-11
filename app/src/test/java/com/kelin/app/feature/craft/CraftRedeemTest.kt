package com.kelin.app.feature.craft

import com.kelin.app.core.error.AppError
import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asReader
import com.kelin.app.data.craft.CraftMapper
import com.kelin.app.data.craft.CraftPaths
import com.kelin.app.data.craft.FakeCraftService
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.CraftRedeemEligibilityDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.domain.model.BootstrapSnapshot
import com.kelin.app.domain.model.CraftRedeemStatus
import com.kelin.app.domain.rules.CraftPresentationRules
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CraftRedeemTest {
    private val json = KelinJson.api
    private val envelopeSerializer =
        ApiEnvelopeDto.serializer(CraftRedeemEligibilityDto.serializer())

    @Test
    fun redeemGetHasNoBodyAndStoresTheServerFlag() {
        val decoded = json.decodeFromString(
            envelopeSerializer,
            """
            {
              "ok": true,
              "data": {"eligible": true, "total_points": 1200, "redeemed": false},
              "request_id": "req-craft-redeem",
              "server_time": "2026-11-04T00:00:00Z"
            }
            """.trimIndent(),
        )
        val status = CraftMapper.toDomain(requireNotNull(decoded.data))
        assertTrue(status.eligible)
        assertEquals(1200, status.totalPoints)
        assertFalse(status.redeemed)
        assertEquals(0, CraftPresentationRules.treasury(status.totalPoints).redeemGap)
        assertEquals("/craft/redeem", CraftPaths.REDEEM)

        val extra = """
            {"eligible": true, "total_points": 1200, "redeemed": false, "paid": true}
        """.trimIndent()
        assertTrue(
            runCatching { json.decodeFromString(CraftRedeemEligibilityDto.serializer(), extra) }
                .exceptionOrNull() is SerializationException,
        )
    }

    @Test
    fun highPointsDoNotUnlockContactWhenTheServerSaysNo() = runTest {
        val service = FakeCraftService()
        val session = store("fixtures/bootstrap/just_created.json")
        val model = CraftRedeemModel(session.asReader(), service)
        service.redeemStatus = CraftRedeemStatus(eligible = false, totalPoints = 1200, redeemed = false)
        model.load()
        assertEquals(CraftPaths.REDEEM, service.lastRedeemPath)
        assertFalse(service.redeemHadBody)
        assertEquals(1200, model.treasury.points)
        assertEquals(0, model.treasury.redeemGap)
        assertFalse(model.isEligibleForContact)
        assertEquals("未解锁", model.statusLabel)
        assertEquals("联系客服兑付 (需满 1000 分)", model.contactTitle)
        assertEquals(1, session.snapshotVersion)

        service.redeemStatus = CraftRedeemStatus(eligible = true, totalPoints = 1050, redeemed = false)
        model.load()
        assertTrue(model.isEligibleForContact)
        assertFalse(model.hasCompletedRedeem)
        assertEquals("联系客服兑付", model.contactTitle)
        assertEquals("已解锁", model.statusLabel)
        assertEquals(0, model.treasury.redeemGap)
    }

    @Test
    fun redeemedStaysClosedEvenWhenPointsStayHigh() = runTest {
        val service = FakeCraftService()
        service.redeemStatus = CraftRedeemStatus(eligible = false, totalPoints = 1500, redeemed = true)
        val model = CraftRedeemModel(
            store("fixtures/bootstrap/just_created.json").asReader(),
            service,
        )
        model.load()
        assertFalse(model.isEligibleForContact)
        assertTrue(model.hasCompletedRedeem)
        assertEquals(1500, model.treasury.points)
        assertEquals("已完成玩偶兑付", model.contactTitle)
        assertEquals("已兑付", model.statusLabel)
    }

    @Test
    fun missingSpiritAndOfflineDoNotCallRedeem() = runTest {
        val service = FakeCraftService()
        val blocked = CraftRedeemModel(
            store("fixtures/bootstrap/no_spirit.json").asReader(),
            service,
        )
        blocked.load()
        assertEquals("还传不了艺", blocked.statusMessage)
        assertNull(service.lastRedeemPath)
        assertFalse(blocked.isEligibleForContact)

        val offline = CraftRedeemModel(
            store("fixtures/bootstrap/just_created.json").asReader(),
            service,
        )
        offline.isOffline = true
        offline.load()
        assertEquals(AppError.NetworkUnavailable, offline.loadError)
        assertNull(service.lastRedeemPath)
        assertFalse(offline.isEligibleForContact)
    }

    private fun store(path: String): SessionStore = SessionStore().also { it.replace(load(path)) }

    private fun load(path: String): BootstrapSnapshot {
        val json = KelinJson.api
        val envelope = ApiEnvelopeDto.serializer(com.kelin.app.data.network.dto.BootstrapSnapshotDto.serializer())
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        val raw = stream.bufferedReader().use { it.readText() }
        return BootstrapMapper.toDomain(json.decodeFromString(envelope, raw))
    }
}
