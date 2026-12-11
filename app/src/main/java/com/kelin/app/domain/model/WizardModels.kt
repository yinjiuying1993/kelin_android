package com.kelin.app.domain.model

import com.kelin.app.core.error.ApiRequestException
import java.util.UUID

/** Local wizard kinds. Request paths live next to the service. */
enum class WizardKind {
    PEACH,
    ZIWEI,
    DIVINATION,
    TAROT,
}

enum class WizardPhase {
    FORM,
    WAITING,
    FAILED,
    RESULT,
}

typealias WizardRequestException = ApiRequestException

fun interface WizardSubmitter {
    suspend fun submit(kind: WizardKind, clientId: UUID): UUID
}
