package com.kelin.app.debug

import com.kelin.app.data.memory.FakeMemoryService
import com.kelin.app.data.memory.MemoryService
import com.kelin.app.domain.model.MemoryFilter
import com.kelin.app.domain.model.MemoryMutationError
import com.kelin.app.domain.model.MemoryPage
import com.kelin.app.domain.model.MemoryPublic
import com.kelin.app.domain.model.MemoryStatus
import com.kelin.app.domain.model.MemoryType
import java.util.UUID

internal fun memoryMockService(account: Int): MemoryService {
    val server = FakeMemoryService(initialItems = MemoryType.entries.mapIndexed { index, type ->
        MemoryPublic(
            id = UUID(account.toLong() + 1, index.toLong() + 1),
            type = type,
            summary = listOf("Mock：喜欢被叫阿年", "Mock：想学习摄影", "Mock：雨天更放松", "Mock：和朋友一起散步")[index],
            tags = emptyList(),
            salience = 70,
            confidence = 0.9,
            status = MemoryStatus.ACTIVE,
            version = 1,
            createdAt = MockTime,
        )
    })
    return object : MemoryService by server {
        private var firstCorrection = true

        override suspend fun list(filter: MemoryFilter, cursor: String?, limit: Int): MemoryPage {
            val secondPage = "mock:${filter.name}:next"
            val offset = when (cursor) {
                null -> 0
                secondPage -> 2
                else -> throw MemoryMutationError.InvalidCursor
            }
            val page = server.list(filter = MemoryFilter.ALL)
            val matches = page.items.filter { filter == MemoryFilter.ALL || it.type.name == filter.name }
            val hasMore = matches.size > offset + 2
            return page.copy(
                items = matches.drop(offset).take(2),
                nextCursor = secondPage.takeIf { hasMore },
                hasMore = hasMore,
            )
        }

        override suspend fun correct(id: UUID, expectedVersion: Int, summary: String, clientId: UUID) =
            if (firstCorrection) {
                firstCorrection = false
                throw MemoryMutationError.NetworkUnavailable
            } else {
                server.correct(id, expectedVersion, summary, clientId)
            }
    }
}
