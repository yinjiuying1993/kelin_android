package com.kelin.app.domain.rules

import com.kelin.app.domain.model.PresenceStatus
import com.kelin.app.domain.model.PublicSpiritProfile
import com.kelin.app.domain.model.SpiritStage

/**
 * A8-T01 friends. Invite codes lose spaces and become uppercase.
 * Detail is the public face only — no chat, photo, place, or private memory.
 */
object FriendRules {
    const val NO_FRIENDS_COPY: String = "它仍会遇到雾里的那只。"
    private val codePattern = Regex("^[A-HJ-NP-Z2-9]{8}$")

    val forbiddenDetailFields: Set<String> = setOf(
        "user_id",
        "email",
        "avatar",
        "photo",
        "image",
        "latitude",
        "longitude",
        "location",
        "memory",
        "memories",
        "conversation",
        "content",
        "bond",
        "hunger",
    )

    fun normalizeInviteCode(raw: String): String =
        raw.replace(" ", "").trim().uppercase()

    fun validateInviteCode(
        raw: String,
        selfCode: String,
    ): String {
        val normalized = normalizeInviteCode(raw)
        require(normalized.isNotEmpty()) { "invite code empty" }
        require(codePattern.matches(normalized)) { "invite code shape" }
        val own = normalizeInviteCode(selfCode)
        require(normalized != own) { "self invite code" }
        return normalized
    }

    fun isSelfCode(
        raw: String,
        selfCode: String,
    ): Boolean {
        val normalized = normalizeInviteCode(raw)
        return normalized.isNotEmpty() && normalized == normalizeInviteCode(selfCode)
    }

    fun stageLine(stage: SpiritStage): String = when (stage) {
        SpiritStage.WHELP -> "幼年"
        SpiritStage.FORMED -> "成形"
        SpiritStage.AWAKE -> "觉醒"
    }

    fun statusLine(status: PresenceStatus): String = when (status) {
        PresenceStatus.HOME -> "在家"
        PresenceStatus.AWAY -> "串门"
    }

    fun profileLine(profile: PublicSpiritProfile): String =
        "${stageLine(profile.stage)} · ${statusLine(profile.status)}"

    fun detailShowsOnlyPublicFace(profile: PublicSpiritProfile): Boolean {
        val shown = listOf(profile.title, profile.stage.name, profile.status.name) + profile.publicMarks
        return shown.none { line ->
            forbiddenDetailFields.any { field -> line.contains(field, ignoreCase = true) }
        }
    }
}

object FriendSettlementBan {
    fun pullPrivateMemories(): Nothing =
        error("client must not pull a friend's private memories")

    fun showPreciseLocation(): Nothing =
        error("client must not show a friend's precise location")

    fun addSelf(): Nothing =
        error("client must not add the signed-in spirit as its own friend")
}
