package com.kelin.app.data.report

import com.kelin.app.domain.model.ReportSnapshot
import java.util.UUID

class ReportRequestError(val code: String) : Exception(code)

interface ReportService {
    suspend fun load(): ReportSnapshot

    suspend fun requestLine(
        clientId: UUID,
        expectedVersion: Int,
    ): ReportSnapshot
}

class FakeReportService(
    private val loadFactory: () -> ReportSnapshot,
    private val lineFactory: (Int) -> ReportSnapshot,
) : ReportService {
    private val seen = mutableMapOf<UUID, Int>()

    var lastPath: String? = null
        private set

    var lastExpectedVersion: Int? = null
        private set

    var failWith: ReportRequestError? = null

    override suspend fun load(): ReportSnapshot {
        lastPath = ReportPaths.READ_PATH
        failWith?.let { throw it }
        return loadFactory()
    }

    override suspend fun requestLine(
        clientId: UUID,
        expectedVersion: Int,
    ): ReportSnapshot {
        lastPath = ReportPaths.LINE_PATH
        lastExpectedVersion = expectedVersion
        val body = ReportPaths.lineBody(clientId, expectedVersion)
        require(body.expectedVersion == expectedVersion)
        seen[clientId]?.let { previous ->
            require(previous == expectedVersion) { "client_id reused with a different version" }
            return lineFactory(expectedVersion)
        }
        failWith?.let { throw it }
        val next = lineFactory(expectedVersion)
        seen[clientId] = expectedVersion
        return next
    }
}
