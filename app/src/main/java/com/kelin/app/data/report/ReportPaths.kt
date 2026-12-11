package com.kelin.app.data.report

import com.kelin.app.data.network.dto.ReportLineRequestDto
import java.util.UUID

object ReportPaths {
    const val READ_PATH: String = "/report"
    const val LINE_PATH: String = "/report/line"

    fun lineBody(
        clientId: UUID,
        expectedVersion: Int,
    ): ReportLineRequestDto =
        ReportLineRequestDto(
            clientId = clientId.toString(),
            expectedVersion = expectedVersion,
        )
}
