package com.kelin.app.feature.ownspirit

import com.kelin.app.data.ownspirit.OwnSpiritService
import com.kelin.app.domain.model.OwnSpiritDetailProfile
import com.kelin.app.domain.model.Spirit
import com.kelin.app.domain.rules.OwnSpiritRules
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

internal enum class OwnSpiritSkillTint {
    COLD,
    WARM,
    ACCENT,
}

internal data class OwnSpiritSkillItem(
    val id: String,
    val title: String,
    val rankTitle: String,
    val tint: OwnSpiritSkillTint,
    val isEven: Boolean,
)

internal data class OwnSpiritUiState(
    val originalName: String,
    val stageTitle: String,
    val companionDayText: String,
    val inviteCode: String,
    val nickname: String = "",
    val savedNickname: String = "",
    val avatarJpeg: ByteArray? = null,
    val avatarIsDefault: Boolean = true,
    val pendingRestore: Boolean = false,
    val savedAvatarUrl: String? = null,
    val helpText: String = "",
    val skills: List<OwnSpiritSkillItem> = emptyList(),
    val skillCountText: String = OwnSpiritRules.skillCountText(0),
    val isLoadingPublic: Boolean = false,
    val publicFailed: Boolean = false,
    val isSaving: Boolean = false,
    val statusMessage: String? = null,
    val statusIsSuccess: Boolean = false,
) {
    val shownName: String
        get() = OwnSpiritRules.displayName(original = originalName, nickname = nickname)

    val showsRestoreDefault: Boolean
        get() = !pendingRestore && (avatarJpeg != null || !avatarIsDefault)

    val canSave: Boolean
        get() = !isSaving && OwnSpiritRules.canSave(
            nickname = nickname,
            savedNickname = savedNickname,
            avatarJpeg = avatarJpeg ?: if (pendingRestore) ByteArray(0) else null,
            savedAvatarJpeg = null,
        )

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is OwnSpiritUiState) return false
        return originalName == other.originalName &&
            stageTitle == other.stageTitle &&
            companionDayText == other.companionDayText &&
            inviteCode == other.inviteCode &&
            nickname == other.nickname &&
            savedNickname == other.savedNickname &&
            avatarJpeg.contentEqualsNullable(other.avatarJpeg) &&
            avatarIsDefault == other.avatarIsDefault &&
            pendingRestore == other.pendingRestore &&
            savedAvatarUrl == other.savedAvatarUrl &&
            helpText == other.helpText &&
            skills == other.skills &&
            skillCountText == other.skillCountText &&
            isLoadingPublic == other.isLoadingPublic &&
            publicFailed == other.publicFailed &&
            isSaving == other.isSaving &&
            statusMessage == other.statusMessage &&
            statusIsSuccess == other.statusIsSuccess
    }

    override fun hashCode(): Int {
        var result = originalName.hashCode()
        result = 31 * result + stageTitle.hashCode()
        result = 31 * result + companionDayText.hashCode()
        result = 31 * result + inviteCode.hashCode()
        result = 31 * result + nickname.hashCode()
        result = 31 * result + savedNickname.hashCode()
        result = 31 * result + (avatarJpeg?.contentHashCode() ?: 0)
        result = 31 * result + avatarIsDefault.hashCode()
        result = 31 * result + pendingRestore.hashCode()
        result = 31 * result + (savedAvatarUrl?.hashCode() ?: 0)
        result = 31 * result + helpText.hashCode()
        result = 31 * result + skills.hashCode()
        result = 31 * result + skillCountText.hashCode()
        result = 31 * result + isLoadingPublic.hashCode()
        result = 31 * result + publicFailed.hashCode()
        result = 31 * result + isSaving.hashCode()
        result = 31 * result + (statusMessage?.hashCode() ?: 0)
        result = 31 * result + statusIsSuccess.hashCode()
        return result
    }
}

private fun ByteArray?.contentEqualsNullable(other: ByteArray?): Boolean = when {
    this == null && other == null -> true
    this == null || other == null -> false
    else -> this.contentEquals(other)
}

/**
 * State coordinator matching iOS `OwnSpiritViewModel`.
 * Server response is the single source of truth; failed saves revert pending edits.
 */
internal class OwnSpiritController(
    initialSpirit: Spirit,
    private val service: OwnSpiritService?,
    private val imagePrep: (ByteArray) -> ByteArray? = OwnSpiritImagePrep::toJpegBytes,
    private val onProfileSaved: (OwnSpiritDetailProfile) -> Unit = {},
) {
    private val _state = MutableStateFlow(
        OwnSpiritUiState(
            originalName = initialSpirit.name,
            stageTitle = OwnSpiritRules.stageTitle(initialSpirit.stage),
            companionDayText = OwnSpiritRules.companionDayText(createdAt = initialSpirit.createdAt),
            inviteCode = initialSpirit.inviteCode,
        ),
    )
    val state: StateFlow<OwnSpiritUiState> = _state.asStateFlow()

    suspend fun load(isOffline: Boolean) {
        val remote = service ?: return
        if (isOffline) {
            _state.update { it.copy(publicFailed = true) }
            return
        }
        _state.update { it.copy(isLoadingPublic = true, publicFailed = false) }
        try {
            val profile = remote.fetchMine()
            apply(profile)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            _state.update { it.copy(publicFailed = true) }
        } finally {
            _state.update { it.copy(isLoadingPublic = false) }
        }
    }

    fun setNickname(value: String) {
        _state.update {
            it.copy(
                nickname = value,
                statusMessage = null,
                statusIsSuccess = false,
            )
        }
    }

    fun commitDisplayedNickname(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed == _state.value.originalName) {
            setNickname("")
        } else {
            setNickname(trimmed)
        }
    }

    fun applyImageData(rawBytes: ByteArray) {
        val jpeg = imagePrep(rawBytes)
        if (jpeg == null) {
            _state.update {
                it.copy(
                    statusMessage = "这张图片不能用",
                    statusIsSuccess = false,
                )
            }
            return
        }
        _state.update {
            it.copy(
                avatarJpeg = jpeg,
                pendingRestore = false,
                statusMessage = null,
                statusIsSuccess = false,
            )
        }
    }

    fun restoreDefaultAvatar() {
        _state.update {
            it.copy(
                avatarJpeg = null,
                pendingRestore = !it.avatarIsDefault,
                statusMessage = null,
                statusIsSuccess = false,
            )
        }
    }

    suspend fun save() {
        val current = _state.value
        val trimmed = current.nickname.trim()
        if (trimmed.length > OwnSpiritRules.NICKNAME_LIMIT) return
        if (!current.canSave) return

        val remote = service
        if (remote == null) {
            _state.update {
                it.copy(
                    nickname = it.savedNickname,
                    avatarJpeg = null,
                    pendingRestore = false,
                    statusMessage = "这次没有保存",
                    statusIsSuccess = false,
                )
            }
            return
        }

        val nicknameChanged = trimmed != current.savedNickname
        val jpeg = current.avatarJpeg
        val shouldRestore = current.pendingRestore
        _state.update { it.copy(isSaving = true) }
        try {
            var latestProfile: OwnSpiritDetailProfile? = null
            if (nicknameChanged) {
                val profile = remote.updateNickname(trimmed)
                apply(profile)
                latestProfile = profile
            }
            if (jpeg != null) {
                val profile = remote.uploadAvatar(jpeg)
                apply(profile)
                latestProfile = profile
            } else if (shouldRestore) {
                val profile = remote.restoreDefaultAvatar()
                apply(profile)
                latestProfile = profile
            }
            _state.update {
                it.copy(
                    statusMessage = "已保存",
                    statusIsSuccess = true,
                )
            }
            latestProfile?.let(onProfileSaved)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            _state.update {
                it.copy(
                    nickname = it.savedNickname,
                    avatarJpeg = null,
                    pendingRestore = false,
                    statusMessage = "这次没有保存",
                    statusIsSuccess = false,
                )
            }
        } finally {
            _state.update { it.copy(isSaving = false) }
        }
    }

    private fun apply(profile: OwnSpiritDetailProfile) {
        val normalizedNickname = profile.nickname?.trim().orEmpty()
        val mappedSkills = profile.skills.mapIndexed { index, skill ->
            val even = index % 2 == 0
            OwnSpiritSkillItem(
                id = "${index}_${skill.title}",
                title = skill.title,
                rankTitle = skill.rankName.orEmpty(),
                tint = if (even) OwnSpiritSkillTint.COLD else OwnSpiritSkillTint.WARM,
                isEven = even,
            )
        }
        val resolvedStageTitle = OwnSpiritRules.stageFromWire(profile.stage)
            ?.let(OwnSpiritRules::stageTitle)
            ?: _state.value.stageTitle

        _state.update {
            it.copy(
                originalName = profile.name,
                nickname = normalizedNickname,
                savedNickname = normalizedNickname,
                avatarIsDefault = profile.avatarIsDefault,
                savedAvatarUrl = profile.avatarUrl,
                avatarJpeg = null,
                pendingRestore = false,
                stageTitle = resolvedStageTitle,
                companionDayText = OwnSpiritRules.companionDayText(profile.companionDays),
                inviteCode = profile.inviteCode,
                helpText = OwnSpiritRules.helpText(profile.helpCount),
                skills = mappedSkills,
                skillCountText = OwnSpiritRules.skillCountText(mappedSkills.size),
                publicFailed = false,
            )
        }
    }
}
