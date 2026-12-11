@file:UseSerializers(LocalUuidSerializer::class)

package com.kelin.app.domain.model

import com.kelin.app.core.serialization.LocalUuidSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers

@Serializable
data class PostcardSummary(
    val id: java.util.UUID,
    val text: String,
    val createdAt: String,
)

@Serializable
data class BootstrapSnapshot(
    val schemaVersion: Int,
    val snapshotVersion: Int,
    val apiVersion: String,
    val spirit: Spirit?,
    val room: RoomSnapshot?,
    val preferences: UserPreferences? = null,
    val latestMemories: List<MemoryPublic>,
    val unreadPostcards: List<PostcardSummary>,
    val quotas: List<QuotaUsage>,
    val featureFlags: FeatureFlags,
    val serverTime: String,
    val requestId: String,
    /**
     * Active pact from mutation patches (A7-T03).
     * Bootstrap wire may still omit active_pact — clients keep the last patch.pact.
     */
    val activePact: PactPublic? = null,
)
