package com.kelin.app.feature.social

import com.kelin.app.core.session.SessionPatchApplier
import com.kelin.app.core.session.SessionSnapshotReader
import com.kelin.app.data.social.FriendClientIdStore
import com.kelin.app.data.social.FriendService
import com.kelin.app.domain.model.Friend
import com.kelin.app.domain.model.FriendMutationError
import com.kelin.app.domain.model.SessionStoreError
import com.kelin.app.domain.rules.FriendRules
import java.util.UUID

/**
 * Friend list, add, and public detail (A8-T01).
 * Detail is title / stage / public status only. Success applies the server patch version.
 */
class FriendFeatureModel(
    private val session: SessionSnapshotReader,
    private val friendService: FriendService? = null,
    private val patchApplier: SessionPatchApplier? = null,
    private val clientIds: FriendClientIdStore? = null,
    private val accountUserId: UUID? = null,
    var isOffline: Boolean = false,
) {
    var friends: List<Friend> = emptyList()
        private set

    var nextCursor: String? = null
        private set

    var selectedFriendId: UUID? = null
        private set

    var draftInviteCode: String = ""

    var isMutating: Boolean = false
        private set

    var mutationError: FriendMutationError? = null
        private set

    var lastUsedClientId: UUID? = null
        private set

    val snapshotVersion: Int
        get() = session.snapshotVersion

    val ownInviteCode: String
        get() = session.snapshot?.spirit?.inviteCode.orEmpty()

    val isEmpty: Boolean
        get() = friends.isEmpty()

    val emptyCopy: String?
        get() = if (isEmpty) FriendRules.NO_FRIENDS_COPY else null

    val selectedFriend: Friend?
        get() = selectedFriendId?.let { id -> friends.firstOrNull { it.friendId == id } }

    val selectedTitle: String?
        get() = selectedFriend?.spirit?.title

    val selectedProfileLine: String?
        get() = selectedFriend?.spirit?.let(FriendRules::profileLine)

    suspend fun refresh() {
        if (isOffline) {
            mutationError = FriendMutationError.OfflineBlocked
            return
        }
        try {
            val page = requireService().list(cursor = null, limit = 30)
            friends = page.items
            nextCursor = page.nextCursor
            if (selectedFriendId != null && selectedFriend == null) {
                selectedFriendId = null
            }
            mutationError = null
        } catch (error: FriendMutationError) {
            mutationError = error
        }
    }

    fun select(friendId: UUID) {
        if (friends.none { it.friendId == friendId }) {
            mutationError = FriendMutationError.Unknown
            return
        }
        selectedFriendId = friendId
    }

    fun clearSelection() {
        selectedFriendId = null
    }

    suspend fun submitInviteCode() {
        val selfCode = ownInviteCode
        if (FriendRules.isSelfCode(draftInviteCode, selfCode)) {
            mutationError = FriendMutationError.SelfNotAllowed
            return
        }
        val code = try {
            FriendRules.validateInviteCode(draftInviteCode, selfCode)
        } catch (_: IllegalArgumentException) {
            mutationError = FriendMutationError.InvalidInput
            return
        }
        if (isOffline) {
            mutationError = FriendMutationError.OfflineBlocked
            return
        }
        isMutating = true
        mutationError = null
        try {
            val clientId = resolveClientId(code)
            lastUsedClientId = clientId
            val result = requireService().add(inviteCode = code, clientId = clientId)
            try {
                patchApplier?.applyAuthoritativePatch(result.patch)
            } catch (_: SessionStoreError.StalePatch) {
                mutationError = FriendMutationError.Conflict
                return
            } catch (_: SessionStoreError.MissingSnapshot) {
                mutationError = FriendMutationError.Conflict
                return
            }
            friends = merge(friends, result.upserted)
            selectedFriendId = result.friend.friendId
            draftInviteCode = ""
            forgetClientId(code)
        } catch (error: FriendMutationError) {
            mutationError = error
        } finally {
            isMutating = false
        }
    }

    private fun merge(
        existing: List<Friend>,
        incoming: List<Friend>,
    ): List<Friend> {
        val byId = existing.associateBy { it.friendId }.toMutableMap()
        for (friend in incoming) {
            byId[friend.friendId] = friend
        }
        return byId.values.sortedBy { it.createdAt }
    }

    private fun resolveClientId(code: String): UUID {
        val store = clientIds
        val account = accountUserId
        if (store != null && account != null) {
            return store.clientId(inviteCode = code, accountUserId = account)
        }
        return UUID.randomUUID()
    }

    private fun forgetClientId(code: String) {
        val store = clientIds ?: return
        val account = accountUserId ?: return
        store.forget(inviteCode = code, accountUserId = account)
    }

    private fun requireService(): FriendService =
        friendService ?: error("FriendService required")
}
