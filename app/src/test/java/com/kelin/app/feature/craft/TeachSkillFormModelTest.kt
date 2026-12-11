package com.kelin.app.feature.craft

import com.kelin.app.core.error.AppError
import com.kelin.app.core.error.CraftWriteInvalidField
import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asReader
import com.kelin.app.data.craft.FakeCraftService
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.data.v3.V3ClientIdStore
import com.kelin.app.domain.model.BootstrapSnapshot
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class TeachSkillFormModelTest {
    private val json = KelinJson.api
    private val envelopeSerializer =
        ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())
    private val account = UUID.fromString("10000000-0000-4000-8000-000000000001")

    @Test
    fun titleIsClampedAndRequiredFieldsSurfaceHints() = runTest {
        val form = TeachSkillFormModel(feature())
        form.updateTitle("一二三四五六七八九十一二三四五六七八九十超出")
        assertEquals(TeachSkillPresentation.TITLE_LIMIT, form.draft.title.length)
        assertEquals("24/24", TeachSkillPresentation.titleCounter(form.draft.title))

        assertNull(form.submit())
        assertEquals(CraftWriteInvalidField.DETAIL, form.highlightedField)
        assertEquals(TeachSkillImpartPhase.IDLE, form.impartPhase)
        assertTrue(form.submitErrorMessage!!.isNotBlank())
    }

    @Test
    fun successfulCreateReachesCompletedThenReturnsIdleAndDoesNotRewriteLocalScores() = runTest {
        val service = FakeCraftService()
        val feature = feature(service)
        val form = TeachSkillFormModel(feature)
        form.updateTitle("泡茶")
        form.updateKeywords("水温\n出汤")
        form.updateDescription("先烧水。")
        val created = requireNotNull(form.submit())
        assertEquals(TeachSkillImpartPhase.IDLE, form.impartPhase)
        assertEquals(0, feature.totalPoints)
        assertTrue(feature.skills.isEmpty())
        assertEquals("泡茶", created.skill.title)
    }

    @Test
    fun offlineCreateStaysIdleWithNetworkCopy() = runTest {
        val feature = feature(FakeCraftService()).also { it.isOffline = true }
        val form = TeachSkillFormModel(feature)
        form.updateTitle("泡茶")
        form.updateKeywords("水温")
        form.updateDescription("先烧水。")
        assertNull(form.submit())
        assertEquals(TeachSkillImpartPhase.IDLE, form.impartPhase)
        assertEquals(AppError.NetworkUnavailable, feature.submitError)
    }

    private fun feature(service: FakeCraftService = FakeCraftService()): CraftFeatureModel {
        val store = SessionStore().also { it.replace(load("fixtures/bootstrap/just_created.json")) }
        return CraftFeatureModel(
            session = store.asReader(),
            craftService = service,
            clientIds = V3ClientIdStore(),
            accountUserId = account,
        )
    }

    private fun load(path: String): BootstrapSnapshot {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        val raw = stream.bufferedReader().use { it.readText() }
        return BootstrapMapper.toDomain(json.decodeFromString(envelopeSerializer, raw))
    }
}
