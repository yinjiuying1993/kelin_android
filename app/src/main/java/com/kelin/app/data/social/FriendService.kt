package com.kelin.app.data.social

import com.kelin.app.domain.model.Friend
import com.kelin.app.domain.model.FriendAddResult
import com.kelin.app.domain.model.FriendMutationError
import com.kelin.app.domain.model.FriendPage
import com.kelin.app.domain.model.PresenceStatus
import com.kelin.app.domain.model.PublicSpiritProfile
import com.kelin.app.domain.model.SessionPatch
import com.kelin.app.domain.model.SpiritStage
import com.kelin.app.domain.rules.FriendRules
import java.util.UUID

interface FriendService {
    suspend fun list(
        cursor: String? = null,
        limit: Int = 30,
    ): FriendPage

    suspend fun add(
        inviteCode: String,
        clientId: UUID,
    ): FriendAddResult
}

class FakeFriendService(
    private val pages: MutableList<FriendPage> = mutableListOf(),
    private val addFactory: (String, UUID) -> FriendAddResult = Companion::defaultAdd,
) : FriendService {
    private val seen = mutableMapOf<UUID, Pair<String, FriendAddResult>>()

    var lastPath: String? = null
        private set

    var lastInviteCode: String? = null
        private set

    var lastClientId: UUID? = null
        private set

    var callCount: Int = 0
        private set

    var failWith: FriendMutationError? = null

    fun enqueue(page: FriendPage) {
        pages += page
    }

    override suspend fun list(
        cursor: String?,
        limit: Int,
    ): FriendPage {
        callCount += 1
        lastPath = FriendPaths.listPath(limit = limit, cursor = cursor)
        failWith?.let { throw it }
        if (pages.isEmpty()) {
            return FriendPage(
                items = emptyList(),
                nextCursor = null,
                hasMore = false,
                snapshotAt = "2026-09-10T08:00:00Z",
            )
        }
        return pages.removeAt(0)
    }

    override suspend fun add(
        inviteCode: String,
        clientId: UUID,
    ): FriendAddResult {
        callCount += 1
        lastPath = FriendPaths.CREATE_PATH
        lastInviteCode = inviteCode
        lastClientId = clientId
        val body = FriendPaths.createBody(clientId, inviteCode)
        require(body.inviteCode == inviteCode)
        val existing = seen[clientId]
        if (existing != null) {
            require(existing.first == inviteCode) { "client_id reused with a different invite code" }
            return existing.second
        }
        failWith?.let { throw it }
        val result = addFactory(inviteCode, clientId)
        seen[clientId] = inviteCode to result
        return result
    }

    companion object {
        fun defaultAdd(
            inviteCode: String,
            clientId: UUID,
        ): FriendAddResult {
            val friend = Friend(
                friendId = UUID.fromString("30000000-0000-4000-8000-000000000001"),
                spirit = PublicSpiritProfile(
                    id = UUID.fromString("30000000-0000-4000-8000-000000000010"),
                    title = "阿年",
                    stage = SpiritStage.FORMED,
                    publicMarks = listOf("quiet"),
                    status = PresenceStatus.HOME,
                ),
                createdAt = "2026-09-10T08:00:00Z",
            )
            require(FriendRules.detailShowsOnlyPublicFace(friend.spirit))
            return FriendAddResult(
                friend = friend,
                patch = SessionPatch(snapshotVersion = 2),
                upserted = listOf(friend),
            ).also {
                require(clientId.toString().isNotEmpty())
                require(inviteCode.isNotEmpty())
            }
        }
    }
}
