@file:UseSerializers(LocalUuidSerializer::class)

package com.kelin.app.domain.model

import com.kelin.app.core.serialization.LocalUuidSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.util.UUID

enum class MemoryType {
    PREFERENCE,
    KNOWLEDGE,
    EMOTION,
    RELATIONSHIP,
}

enum class MemoryStatus {
    ACTIVE,
    SEALED,
    DELETED,
}

/** List query filter. No speech/sight. */
enum class MemoryFilter {
    ALL,
    PREFERENCE,
    KNOWLEDGE,
    EMOTION,
    RELATIONSHIP,
}

enum class MemoryPatchAction {
    CORRECT,
    SEAL,
}

@Serializable
data class MemoryPublic(
    val id: UUID,
    val type: MemoryType,
    val summary: String,
    val tags: List<String>,
    val salience: Int,
    val confidence: Double,
    val status: MemoryStatus,
    val version: Int,
    val createdAt: String,
)

data class MemoryTombstone(
    val id: UUID,
    val deletedAt: String,
)

data class MemoryPage(
    val items: List<MemoryPublic>,
    val tombstones: List<MemoryTombstone>,
    val nextCursor: String?,
    val hasMore: Boolean,
    val snapshotAt: String,
)
