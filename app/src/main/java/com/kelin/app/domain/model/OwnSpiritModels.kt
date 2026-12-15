package com.kelin.app.domain.model

import java.util.UUID

data class OwnSpiritSkill(
    val title: String,
    val rankName: String?,
)

data class OwnSpiritDetailProfile(
    val id: UUID,
    val name: String,
    val nickname: String?,
    val avatarUrl: String?,
    val avatarIsDefault: Boolean,
    val stage: String,
    val companionDays: Int,
    val inviteCode: String,
    val helpCount: Int,
    val skills: List<OwnSpiritSkill>,
) {
    val displayName: String
        get() {
            val trimmed = nickname?.trim().orEmpty()
            return trimmed.ifEmpty { name }
        }
}
