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
import com.kelin.app.domain.model.SessionStoreError
import com.kelin.app.feature.chat.ChatFeatureModel
import com.kelin.app.feature.memory.MemoryFeatureModel
import com.kelin.app.feature.report.ReportFeatureModel
import com.kelin.app.feature.room.RoomFeatureModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A9-T01. Room, chat, memory, and report read one SessionStore version.
 */
class SnapshotVersionConsistencyTest {
    private val json = KelinJson.api
    private val bootstrapSerializer =
        ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())
    private val mutationSerializer =
        ApiEnvelopeDto.serializer(MutationResultDto.serializer())

    @Test
    fun roomChatMemoryReportMoveTogetherWhenPatchApplies() {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val reader = store.asReader()
        val room = RoomFeatureModel(reader)
        val chat = ChatFeatureModel(reader, store.asPatchApplier())
        val memory = MemoryFeatureModel(reader)
        val report = ReportFeatureModel(reader)

        assertSameVersion(1, store, room, chat, memory, report)

        val envelope = json.decodeFromString(
            mutationSerializer,
            readResource("fixtures/a1t02/feed_success.json"),
        )
        chat.onServerChatSuccess(SessionPatchMapper.toDomain(requireNotNull(envelope.data)))

        assertSameVersion(2, store, room, chat, memory, report)
        assertEquals(store.snapshot?.latestMemories, memory.latestMemories)
    }

    @Test
    fun stalePatchLeavesAllFourOnTheCurrentVersion() {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/full_user.json"))
        val reader = store.asReader()
        val room = RoomFeatureModel(reader)
        val chat = ChatFeatureModel(reader, store.asPatchApplier())
        val memory = MemoryFeatureModel(reader)
        val report = ReportFeatureModel(reader)
        assertSameVersion(184, store, room, chat, memory, report)

        val envelope = json.decodeFromString(
            mutationSerializer,
            readResource("fixtures/a1t02/feed_success.json"),
        )
        val rejected = runCatching {
            chat.onServerChatSuccess(SessionPatchMapper.toDomain(requireNotNull(envelope.data)))
        }
        assertTrue(rejected.exceptionOrNull() is SessionStoreError.StalePatch)
        assertSameVersion(184, store, room, chat, memory, report)
    }

    private fun assertSameVersion(
        expected: Int,
        store: SessionStore,
        room: RoomFeatureModel,
        chat: ChatFeatureModel,
        memory: MemoryFeatureModel,
        report: ReportFeatureModel,
    ) {
        assertEquals(expected, store.snapshotVersion)
        assertEquals(store.snapshotVersion, room.snapshotVersion)
        assertEquals(store.snapshotVersion, chat.snapshotVersion)
        assertEquals(store.snapshotVersion, memory.snapshotVersion)
        assertEquals(store.snapshotVersion, report.snapshotVersion)
    }

    private fun loadBootstrap(path: String) =
        BootstrapMapper.toDomain(json.decodeFromString(bootstrapSerializer, readResource(path)))

    private fun readResource(path: String): String {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return stream.bufferedReader().use { it.readText() }
    }
}
