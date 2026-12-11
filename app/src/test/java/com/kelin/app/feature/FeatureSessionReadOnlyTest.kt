package com.kelin.app.feature

import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asPatchApplier
import com.kelin.app.core.session.asReader
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.dto.MutationResultDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.data.network.mapper.SessionPatchMapper
import com.kelin.app.feature.chat.ChatFeatureModel
import com.kelin.app.feature.feed.FeedFeatureModel
import com.kelin.app.feature.growth.GrowthFeatureModel
import com.kelin.app.feature.memory.MemoryFeatureModel
import com.kelin.app.feature.pact.PactFeatureModel
import com.kelin.app.feature.promise.PromiseFeatureModel
import com.kelin.app.feature.recall.RecallFeatureModel
import com.kelin.app.feature.room.RoomFeatureModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FeatureSessionReadOnlyTest {
    private val json = KelinJson.api
    private val bootstrapSerializer =
        ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())
    private val mutationSerializer =
        ApiEnvelopeDto.serializer(MutationResultDto.serializer())

    @Test
    fun roomChatMemoryGrowthFeedShareSameSnapshotVersion() {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/full_user.json"))

        val reader = store.asReader()
        val room = RoomFeatureModel(reader)
        val chat = ChatFeatureModel(reader, store.asPatchApplier())
        val memory = MemoryFeatureModel(reader)
        val growth = GrowthFeatureModel(reader)
        val feed = FeedFeatureModel(reader)
        val promise = PromiseFeatureModel(reader)
        val pact = PactFeatureModel(reader)
        val recall = RecallFeatureModel(reader)

        assertEquals(184, room.snapshotVersion)
        assertEquals(184, chat.snapshotVersion)
        assertEquals(184, memory.snapshotVersion)
        assertEquals(184, growth.snapshotVersion)
        assertEquals(184, feed.snapshotVersion)
        assertEquals(184, promise.snapshotVersion)
        assertEquals(184, pact.snapshotVersion)
        assertEquals(184, recall.snapshotVersion)
        assertTrue(promise.canCreate)
        assertFalse(promise.canCompleteOrCancel)
        assertTrue(pact.canCreate)
        assertNull(store.snapshot?.activePact)
        assertFalse(recall.canSubmit)
        assertFalse(recall.isLost)
        assertEquals(2, memory.latestMemories.size)
        assertEquals("home", room.textStatus)
        assertEquals(store.snapshot?.spirit?.stage, growth.stage)
        assertEquals(store.snapshot?.room?.stageImageKey, growth.stageImageKey)
        assertEquals("今日 1/3", feed.foodQuota?.text)
        assertFalse(feed.foodQuota!!.isExhausted)
    }

    @Test
    fun chatSuccessAppliesServerPatchOnlyThroughStore() {
        val store = SessionStore()
        // Start from just_created (v1) so feed fixture patch (v2) is not stale.
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val reader = store.asReader()
        val room = RoomFeatureModel(reader)
        val chat = ChatFeatureModel(reader, store.asPatchApplier())
        val memory = MemoryFeatureModel(reader)
        assertEquals(1, room.snapshotVersion)

        val envelope = json.decodeFromString(
            mutationSerializer,
            readResource("fixtures/a1t02/feed_success.json"),
        )
        val patch = SessionPatchMapper.toDomain(requireNotNull(envelope.data))
        chat.onServerChatSuccess(patch)

        assertEquals(2, store.snapshotVersion)
        assertEquals(2, room.snapshotVersion)
        assertEquals(2, chat.snapshotVersion)
        assertEquals(2, memory.snapshotVersion)
        assertEquals("未名", store.snapshot?.spirit?.name)
    }

    @Test
    fun featureModelsExposeNoCrossFeatureMutators() {
        val banned = listOf(
            "apply",
            "replace",
            "clear",
            "setRoom",
            "setMemories",
            "updateRoomLabel",
            "increaseBond",
        )
        for (type in listOf(
            RoomFeatureModel::class.java,
            ChatFeatureModel::class.java,
            MemoryFeatureModel::class.java,
            GrowthFeatureModel::class.java,
            FeedFeatureModel::class.java,
            PromiseFeatureModel::class.java,
            PactFeatureModel::class.java,
            RecallFeatureModel::class.java,
        )) {
            val methods = type.methods.map { it.name }.toSet()
            for (name in banned) {
                if (type == ChatFeatureModel::class.java && name == "apply") {
                    // chat may only call applier via onServerChatSuccess
                    continue
                }
                assertFalse("${type.simpleName} must not expose $name", name in methods)
            }
        }
        assertTrue(
            ChatFeatureModel::class.java.methods.any { it.name == "onServerChatSuccess" },
        )
        assertFalse(
            RoomFeatureModel::class.java.methods.any { it.name == "onServerChatSuccess" },
        )
        assertFalse(
            MemoryFeatureModel::class.java.constructors.any { ctor ->
                ctor.parameterTypes.any { it == ChatFeatureModel::class.java }
            },
        )
        assertFalse(
            ChatFeatureModel::class.java.constructors.any { ctor ->
                ctor.parameterTypes.any { it == RoomFeatureModel::class.java }
            },
        )
    }

    @Test
    fun featureReaderCannotReplaceSnapshot() {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/full_user.json"))
        val reader = store.asReader()
        val readerMethods = reader.javaClass.methods.map { it.name }.toSet()
        assertFalse("replace" in readerMethods)
        assertFalse("apply" in readerMethods)
        assertFalse("clear" in readerMethods)
        assertTrue(readerMethods.any { it == "getSnapshot" || it == "getSnapshotVersion" })
    }

    private fun loadBootstrap(path: String) =
        BootstrapMapper.toDomain(json.decodeFromString(bootstrapSerializer, readResource(path)))

    private fun readResource(path: String): String {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return stream.bufferedReader().use { it.readText() }
    }
}
