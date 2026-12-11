package com.kelin.app.feature.social

import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asPatchApplier
import com.kelin.app.core.session.asReader
import com.kelin.app.data.network.dto.AddFriendResultDto
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.dto.FriendPageDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.data.social.FakeFriendService
import com.kelin.app.data.social.FriendClientIdStore
import com.kelin.app.data.social.FriendMapper
import com.kelin.app.domain.model.FriendMutationError
import com.kelin.app.domain.rules.FriendRules
import com.kelin.app.domain.rules.FriendSettlementBan
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class FriendPatchApplyTest {
    private val json = KelinJson.api
    private val bootstrapSerializer =
        ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())
    private val pageSerializer = ApiEnvelopeDto.serializer(FriendPageDto.serializer())
    private val addSerializer = ApiEnvelopeDto.serializer(AddFriendResultDto.serializer())
    private val account = UUID.fromString("10000000-0000-4000-8000-000000000001")

    @Test
    fun emptyListThenAddShowsPublicDetail() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val service = FakeFriendService(
            pages = mutableListOf(
                FriendMapper.toDomain(
                    requireNotNull(
                        json.decodeFromString(
                            pageSerializer,
                            readResource("fixtures/friends/page_first.json"),
                        ).data,
                    ),
                ).copy(items = emptyList()),
            ),
            addFactory = { _, _ ->
                val envelope = json.decodeFromString(
                    addSerializer,
                    readResource("fixtures/friends/add_success.json"),
                )
                FriendMapper.toDomain(requireNotNull(envelope.data), envelope.serverTime)
            },
        )
        val ids = FriendClientIdStore()
        val feature = FriendFeatureModel(
            session = store.asReader(),
            friendService = service,
            patchApplier = store.asPatchApplier(),
            clientIds = ids,
            accountUserId = account,
        )
        feature.refresh()
        assertEquals(FriendRules.NO_FRIENDS_COPY, feature.emptyCopy)
        assertEquals("/friends?limit=30", service.lastPath)

        feature.draftInviteCode = "abcd 2345"
        feature.submitInviteCode()
        assertEquals(FriendMutationError.SelfNotAllowed, feature.mutationError)
        assertEquals(1, store.snapshotVersion)

        feature.draftInviteCode = "wxyz 6789"
        feature.submitInviteCode()
        assertNull(feature.mutationError)
        assertEquals(2, store.snapshotVersion)
        assertEquals("/friends", service.lastPath)
        assertEquals("WXYZ6789", service.lastInviteCode)
        assertEquals("阿年", feature.selectedTitle)
        assertEquals("成形 · 在家", feature.selectedProfileLine)
        assertTrue(store.snapshot?.latestMemories.orEmpty().isEmpty())
        assertNull(ids.peek("WXYZ6789", account))

        val methods = FriendFeatureModel::class.java.methods.map { it.name }
        for (banned in listOf("pullMemories", "setLocation", "addSelf")) {
            assertTrue(methods.none { it.contains(banned, ignoreCase = true) })
        }
        assertTrue(runCatching { FriendSettlementBan.pullPrivateMemories() }.isFailure)
    }

    @Test
    fun failureLeavesListAndSnapshotUntouched() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val service = FakeFriendService()
        service.failWith = FriendMutationError.NetworkUnavailable
        val feature = FriendFeatureModel(
            session = store.asReader(),
            friendService = service,
            patchApplier = store.asPatchApplier(),
            clientIds = FriendClientIdStore(),
            accountUserId = account,
        )
        feature.draftInviteCode = "WXYZ6789"
        feature.submitInviteCode()
        assertEquals(FriendMutationError.NetworkUnavailable, feature.mutationError)
        assertTrue(feature.friends.isEmpty())
        assertEquals(1, store.snapshotVersion)
        assertNull(feature.selectedTitle)
    }

    private fun loadBootstrap(path: String) =
        BootstrapMapper.toDomain(json.decodeFromString(bootstrapSerializer, readResource(path)))

    private fun readResource(path: String): String {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return stream.bufferedReader().use { it.readText() }
    }
}
