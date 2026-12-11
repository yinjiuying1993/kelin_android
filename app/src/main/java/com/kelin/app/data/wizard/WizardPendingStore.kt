package com.kelin.app.data.wizard

import com.kelin.app.domain.model.WizardKind
import kotlinx.serialization.Serializable
import java.util.UUID

/** Stored in the existing account-local, non-backed-up storage. */
@Serializable
internal class WizardPendingRequest(
    val spiritId: String,
    val kind: WizardKind,
    val clientId: String,
    val body: String,
    val rejected: Boolean = false,
) {
    fun rejected() = WizardPendingRequest(spiritId, kind, clientId, body, rejected = true)
}

internal interface WizardPendingStore {
    suspend fun load(account: UUID, spirit: UUID, kind: WizardKind): WizardPendingRequest?
    suspend fun save(account: UUID, request: WizardPendingRequest)
    suspend fun remove(account: UUID, request: WizardPendingRequest)
}
