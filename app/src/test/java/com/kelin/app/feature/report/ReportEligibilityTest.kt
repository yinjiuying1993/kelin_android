package com.kelin.app.feature.report

import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asReader
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.dto.ReportSnapshotDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.data.report.FakeReportService
import com.kelin.app.data.report.ReportClientIdStore
import com.kelin.app.data.report.ReportMapper
import com.kelin.app.data.report.ReportRequestError
import com.kelin.app.domain.model.SpiritStage
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class ReportEligibilityTest {
    private val json = KelinJson.api
    private val bootstrapSerializer = ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())
    private val reportSerializer = ApiEnvelopeDto.serializer(ReportSnapshotDto.serializer())
    private val account = UUID.fromString("10000000-0000-4000-8000-000000000001")

    @Test
    fun lockedRefreshShowsEmptyAndDoesNotChangeSpirit() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val service = FakeReportService(
            loadFactory = { loadReport("fixtures/report/locked.json") },
            lineFactory = { error("locked cannot request a line") },
        )
        val feature = ReportFeatureModel(
            session = store.asReader(),
            reports = service,
            clientIds = ReportClientIdStore(),
            accountUserId = account,
        )
        feature.refresh()
        assertEquals("/report", service.lastPath)
        assertEquals("还要等 2 天，再聊 3 轮。", feature.emptyCopy)
        assertFalse(feature.showsCard)
        assertFalse(feature.canRequestLine)
        assertNull(feature.cardTitle)
        feature.requestLine()
        assertEquals("REPORT_NOT_ELIGIBLE", feature.errorCode)
        assertEquals(1, store.snapshotVersion)
        assertEquals(SpiritStage.FORMED, store.snapshot?.spirit?.stage)
        assertTrue(store.snapshot?.latestMemories.orEmpty().isEmpty())
        val methods = ReportFeatureModel::class.java.methods.map { it.name }
        for (banned in listOf("computeEligible", "recomputeTop", "increaseBond")) {
            assertTrue(methods.none { it.contains(banned, ignoreCase = true) })
        }
    }

    @Test
    fun lineRequestKeepsTheFrozenCard() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val partial = loadReport("fixtures/report/partial.json")
        val ready = loadReport("fixtures/report/line_ready.json")
        val service = FakeReportService(
            loadFactory = { partial },
            lineFactory = { version ->
                assertEquals(3, version)
                ready
            },
        )
        val ids = ReportClientIdStore()
        val feature = ReportFeatureModel(
            session = store.asReader(),
            reports = service,
            clientIds = ids,
            accountUserId = account,
        )
        feature.refresh()
        assertTrue(feature.canRequestLine)
        assertEquals("灯还亮着", feature.snapshot?.card?.topMemories?.first()?.summary)
        feature.requestLine()
        assertNull(feature.errorCode)
        assertEquals("/report/line", service.lastPath)
        assertEquals(3, service.lastExpectedVersion)
        assertEquals("灯还在。", feature.snapshot?.card?.line)
        assertEquals(20, feature.snapshot?.card?.topTraits?.single()?.value)
        assertEquals("这条记忆不在了。", com.kelin.app.domain.rules.ReportRules.memoryLine(
            feature.snapshot!!.card!!.topMemories.last(),
        ))
        assertNull(ids.peek(account))
        assertEquals(SpiritStage.FORMED, store.snapshot?.spirit?.stage)
        assertEquals(1, store.snapshotVersion)
    }

    @Test
    fun lineFailureLeavesPartialCard() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val service = FakeReportService(
            loadFactory = { loadReport("fixtures/report/partial.json") },
            lineFactory = { loadReport("fixtures/report/line_ready.json") },
        )
        val feature = ReportFeatureModel(
            session = store.asReader(),
            reports = service,
        )
        feature.refresh()
        service.failWith = ReportRequestError("REPORT_LINE_UNAVAILABLE")
        feature.requestLine()
        assertEquals("REPORT_LINE_UNAVAILABLE", feature.errorCode)
        assertNull(feature.snapshot?.card?.line)
        assertEquals(3, feature.snapshot?.card?.version)
    }

    private fun loadReport(path: String) =
        ReportMapper.toDomain(
            requireNotNull(json.decodeFromString(reportSerializer, read(path)).data),
        )

    private fun loadBootstrap(path: String) =
        BootstrapMapper.toDomain(json.decodeFromString(bootstrapSerializer, read(path)))

    private fun read(path: String): String {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return stream.bufferedReader().use { it.readText() }
    }
}
