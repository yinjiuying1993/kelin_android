package com.kelin.app.data.recall

import com.kelin.app.domain.model.RecallMutation
import java.util.UUID

interface RecallService {
    suspend fun recallFood(clientId: UUID): RecallMutation
}
