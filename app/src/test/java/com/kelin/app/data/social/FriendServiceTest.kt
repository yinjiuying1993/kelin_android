package com.kelin.app.data.social

import com.kelin.app.data.network.dto.AddFriendRequestDto
import com.kelin.app.data.network.dto.AddFriendResultDto
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.FriendPageDto
import com.kelin.app.data.network.json.KelinJson
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class FriendServiceTest {
    private val json = KelinJson.api

    @Test
    fun requestBodyIsInviteCodeOnly() {
        val clientId = UUID.fromString("00000000-0000-4000-8000-0000000000f1")
        val body = FriendPaths.createBody(clientId, "WXYZ6789")
        val encoded = json.encodeToJsonElement(AddFriendRequestDto.serializer(), body) as JsonObject
        assertEquals(clientId.toString(), encoded.getValue("client_id").jsonPrimitive.content)
        assertEquals("WXYZ6789", encoded.getValue("invite_code").jsonPrimitive.content)
        for (banned in FriendRulesForbidden.fields) {
            assertFalse(encoded.containsKey(banned))
        }
        assertEquals("/friends", FriendPaths.CREATE_PATH)
        assertEquals("/friends?limit=30", FriendPaths.listPath())
    }

    @Test
    fun fixturesMapPublicFriendOnly() {
        val page = FriendMapper.toDomain(
            requireNotNull(
                json.decodeFromString(
                    ApiEnvelopeDto.serializer(FriendPageDto.serializer()),
                    readResource("fixtures/friends/page_first.json"),
                ).data,
            ),
        )
        assertEquals("阿年", page.items.single().spirit.title)
        assertEquals("成形 · 在家", com.kelin.app.domain.rules.FriendRules.profileLine(page.items.single().spirit))
        assertFalse(page.hasMore)

        val added = FriendMapper.toDomain(
            requireNotNull(
                json.decodeFromString(
                    ApiEnvelopeDto.serializer(AddFriendResultDto.serializer()),
                    readResource("fixtures/friends/add_success.json"),
                ).data,
            ),
            serverTime = "2026-09-10T08:00:02Z",
        )
        assertEquals(page.items.single().friendId, added.friend.friendId)
        assertEquals(2, added.patch.snapshotVersion)
        assertTrue(added.patch.events.any { it.type == "friend.added" })
        assertTrue(added.patch.memoriesUpsert.isEmpty())
    }

    private fun readResource(path: String): String {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return stream.bufferedReader().use { it.readText() }
    }
}

private object FriendRulesForbidden {
    val fields = listOf(
        "memory",
        "latitude",
        "photo",
        "conversation",
        "bond",
        "user_id",
    )
}
