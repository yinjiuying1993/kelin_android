package com.kelin.app.data.report

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** Stable client_id for one pending report line retry (A8-T03). */
class ReportClientIdStore {
    private val byAccount = ConcurrentHashMap<UUID, UUID>()

    fun clientId(accountUserId: UUID): UUID =
        byAccount.getOrPut(accountUserId) { UUID.randomUUID() }

    fun forget(accountUserId: UUID) {
        byAccount.remove(accountUserId)
    }

    fun peek(accountUserId: UUID): UUID? = byAccount[accountUserId]
}
