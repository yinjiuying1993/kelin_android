package com.kelin.app.feature.ownspirit

import com.kelin.app.data.ownspirit.OwnSpiritService
import com.kelin.app.domain.model.EggType
import com.kelin.app.domain.model.OwnSpiritDetailProfile
import com.kelin.app.domain.model.OwnSpiritSkill
import com.kelin.app.domain.model.PresenceStatus
import com.kelin.app.domain.model.Spirit
import com.kelin.app.domain.model.SpiritStage
import com.kelin.app.domain.rules.OwnSpiritRules
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.ZoneOffset
import java.util.UUID

class OwnSpiritRulesAndControllerTest {

    @Test
    fun emptyNicknameFallsBackToOriginalName() {
        assertEquals("娜美", OwnSpiritRules.displayName(original = "娜美", nickname = "  "))
        assertEquals("雾生", OwnSpiritRules.displayName(original = "娜美", nickname = "雾生"))
    }

    @Test
    fun nicknameStopsAtTwelveCharacters() {
        assertEquals("一二三四五六七八九十甲乙", OwnSpiritRules.limitedNickname("一二三四五六七八九十甲乙"))
        assertEquals("一二三四五六七八九十甲乙", OwnSpiritRules.limitedNickname("一二三四五六七八九十甲乙丙"))
    }

    @Test
    fun saveEnablesOnlyAfterValidChange() {
        assertFalse(
            OwnSpiritRules.canSave(
                nickname = "娜美",
                savedNickname = "娜美",
                avatarJpeg = null,
                savedAvatarJpeg = null,
            ),
        )
        assertTrue(
            OwnSpiritRules.canSave(
                nickname = " ",
                savedNickname = "娜美",
                avatarJpeg = null,
                savedAvatarJpeg = null,
            ),
        )
        assertTrue(
            OwnSpiritRules.canSave(
                nickname = "娜美",
                savedNickname = "娜美",
                avatarJpeg = byteArrayOf(1),
                savedAvatarJpeg = null,
            ),
        )
        assertFalse(
            OwnSpiritRules.canSave(
                nickname = "一二三四五六七八九十甲乙丙",
                savedNickname = "娜美",
                avatarJpeg = null,
                savedAvatarJpeg = null,
            ),
        )
    }

    @Test
    fun companionDayCountsFirstDay() {
        assertEquals(
            "相伴第 4 天",
            OwnSpiritRules.companionDayText(
                createdAt = "2023-11-14T22:13:20Z",
                nowEpochMillis = 1_700_259_200_000L,
                zoneId = ZoneOffset.UTC,
            ),
        )
        assertEquals("还没帮过", OwnSpiritRules.helpText(0))
        assertEquals("帮过 3 次", OwnSpiritRules.helpText(3))
        assertEquals("共 2 项", OwnSpiritRules.skillCountText(2))
    }

    @Test
    fun loadPopulatesServerFactsAndOfflineMarksFailed() = runBlocking {
        val fake = FakeOwnSpiritService(
            profile = sampleProfile(
                nickname = "小雾",
                avatarIsDefault = false,
                helpCount = 5,
                skills = listOf(
                    OwnSpiritSkill("泡茶", "门边学徒"),
                    OwnSpiritSkill("记笔记", null),
                ),
            ),
        )
        val controller = OwnSpiritController(
            initialSpirit = sampleSpirit(),
            service = fake,
            imagePrep = { it.takeIf { bytes -> bytes.isNotEmpty() } },
        )

        controller.load(isOffline = true)
        assertTrue(controller.state.value.publicFailed)
        assertEquals(0, fake.fetchCalls)

        controller.load(isOffline = false)
        val state = controller.state.value
        assertFalse(state.isLoadingPublic)
        assertFalse(state.publicFailed)
        assertEquals(1, fake.fetchCalls)
        assertEquals("小雾", state.shownName)
        assertEquals("成形期", state.stageTitle)
        assertEquals("相伴第 4 天", state.companionDayText)
        assertEquals("帮过 5 次", state.helpText)
        assertEquals("共 2 项", state.skillCountText)
        assertEquals(OwnSpiritSkillTint.COLD, state.skills[0].tint)
        assertEquals(OwnSpiritSkillTint.WARM, state.skills[1].tint)
        assertTrue(state.showsRestoreDefault)
        assertFalse(state.canSave)
    }

    @Test
    fun thirteenCharactersDoesNotCallService() = runBlocking {
        val fake = FakeOwnSpiritService(failWrites = true)
        val controller = OwnSpiritController(
            initialSpirit = sampleSpirit(),
            service = fake,
            imagePrep = { it.takeIf { bytes -> bytes.isNotEmpty() } },
        )

        controller.setNickname("一二三四五六七八九十甲乙丙")
        assertFalse(controller.state.value.canSave)
        controller.save()
        assertEquals(0, fake.nicknameCalls)
        assertFalse(controller.state.value.statusIsSuccess)
    }

    @Test
    fun failedSaveRevertsNicknameAndSetsErrorMessage() = runBlocking {
        val fake = FakeOwnSpiritService(failWrites = true)
        val controller = OwnSpiritController(
            initialSpirit = sampleSpirit(),
            service = fake,
            imagePrep = { it.takeIf { bytes -> bytes.isNotEmpty() } },
        )

        controller.setNickname("小名")
        assertTrue(controller.state.value.canSave)
        controller.save()

        val state = controller.state.value
        assertEquals(1, fake.nicknameCalls)
        assertEquals("雾生", state.shownName)
        assertFalse(state.statusIsSuccess)
        assertEquals("这次没有保存", state.statusMessage)
        assertFalse(state.canSave)
    }

    @Test
    fun invalidImageShowsCopyAndValidSaveCommitsNicknameAvatarAndRestore() = runBlocking {
        val fake = FakeOwnSpiritService(profile = sampleProfile(nickname = null, avatarIsDefault = true))
        val savedCallbacks = mutableListOf<OwnSpiritDetailProfile>()
        val controller = OwnSpiritController(
            initialSpirit = sampleSpirit(),
            service = fake,
            imagePrep = { bytes -> bytes.takeIf { it.isNotEmpty() } },
            onProfileSaved = { savedCallbacks += it },
        )

        controller.load(isOffline = false)
        controller.applyImageData(ByteArray(0))
        assertEquals("这张图片不能用", controller.state.value.statusMessage)
        assertFalse(controller.state.value.statusIsSuccess)

        controller.commitDisplayedNickname("  青岚  ")
        controller.applyImageData(byteArrayOf(1, 2, 3))
        assertTrue(controller.state.value.showsRestoreDefault)
        assertTrue(controller.state.value.canSave)

        controller.save()
        val afterUpload = controller.state.value
        assertEquals(1, fake.nicknameCalls)
        assertEquals("青岚", fake.lastNickname)
        assertEquals(1, fake.avatarCalls)
        assertEquals(0, fake.restoreCalls)
        assertEquals("青岚", afterUpload.shownName)
        assertFalse(afterUpload.avatarIsDefault)
        assertTrue(afterUpload.showsRestoreDefault)
        assertEquals("已保存", afterUpload.statusMessage)
        assertTrue(afterUpload.statusIsSuccess)
        assertFalse(afterUpload.canSave)
        assertEquals(1, savedCallbacks.size)

        controller.restoreDefaultAvatar()
        assertFalse(controller.state.value.showsRestoreDefault)
        assertTrue(controller.state.value.canSave)

        controller.save()
        val afterRestore = controller.state.value
        assertEquals(1, fake.restoreCalls)
        assertTrue(afterRestore.avatarIsDefault)
        assertFalse(afterRestore.showsRestoreDefault)
        assertEquals("已保存", afterRestore.statusMessage)
        assertTrue(afterRestore.statusIsSuccess)
        assertEquals(2, savedCallbacks.size)
    }

    @Test
    fun commitDisplayedNicknameClearsWhenMatchingOriginalName() {
        val controller = OwnSpiritController(
            initialSpirit = sampleSpirit(),
            service = null,
            imagePrep = { it },
        )
        controller.commitDisplayedNickname("雾生")
        assertEquals("", controller.state.value.nickname)
        assertEquals("雾生", controller.state.value.shownName)
        assertNull(controller.state.value.statusMessage)
    }

    private fun sampleSpirit(): Spirit = Spirit(
        id = UUID.fromString("00000000-0000-4000-8000-000000000101"),
        name = "雾生",
        egg = EggType.WARM,
        inviteCode = "ABCD2345",
        stage = SpiritStage.WHELP,
        status = PresenceStatus.HOME,
        version = 4,
        hatchedAt = "2023-11-14T22:13:20Z",
        createdAt = "2023-11-14T22:13:20Z",
    )

    private fun sampleProfile(
        nickname: String? = null,
        avatarIsDefault: Boolean = true,
        helpCount: Int = 0,
        skills: List<OwnSpiritSkill> = emptyList(),
    ): OwnSpiritDetailProfile = OwnSpiritDetailProfile(
        id = UUID.fromString("00000000-0000-4000-8000-000000000101"),
        name = "雾生",
        nickname = nickname,
        avatarUrl = if (avatarIsDefault) "https://kelin.invalid/default.png" else "https://kelin.invalid/custom.jpg",
        avatarIsDefault = avatarIsDefault,
        stage = "formed",
        companionDays = 4,
        inviteCode = "ABCD2345",
        helpCount = helpCount,
        skills = skills,
    )

    private class FakeOwnSpiritService(
        private var profile: OwnSpiritDetailProfile = OwnSpiritDetailProfile(
            id = UUID.fromString("00000000-0000-4000-8000-000000000101"),
            name = "雾生",
            nickname = null,
            avatarUrl = "https://kelin.invalid/default.png",
            avatarIsDefault = true,
            stage = "formed",
            companionDays = 4,
            inviteCode = "ABCD2345",
            helpCount = 0,
            skills = emptyList(),
        ),
        private val failWrites: Boolean = false,
    ) : OwnSpiritService {
        var fetchCalls = 0
        var nicknameCalls = 0
        var avatarCalls = 0
        var restoreCalls = 0
        var lastNickname: String? = null

        override suspend fun fetchMine(): OwnSpiritDetailProfile {
            fetchCalls += 1
            return profile
        }

        override suspend fun updateNickname(nickname: String): OwnSpiritDetailProfile {
            nicknameCalls += 1
            lastNickname = nickname
            if (failWrites) throw IOException("boom")
            profile = profile.copy(nickname = nickname.ifEmpty { null })
            return profile
        }

        override suspend fun uploadAvatar(jpegBytes: ByteArray): OwnSpiritDetailProfile {
            avatarCalls += 1
            if (failWrites) throw IOException("boom")
            profile = profile.copy(
                avatarIsDefault = false,
                avatarUrl = "https://kelin.invalid/custom.jpg",
            )
            return profile
        }

        override suspend fun restoreDefaultAvatar(): OwnSpiritDetailProfile {
            restoreCalls += 1
            if (failWrites) throw IOException("boom")
            profile = profile.copy(
                avatarIsDefault = true,
                avatarUrl = "https://kelin.invalid/default.png",
            )
            return profile
        }
    }
}
