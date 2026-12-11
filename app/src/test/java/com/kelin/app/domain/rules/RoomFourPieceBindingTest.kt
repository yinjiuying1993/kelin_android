package com.kelin.app.domain.rules

import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asReader
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.dto.MutationResultDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.data.network.mapper.SessionPatchMapper
import com.kelin.app.domain.model.PresenceStatus
import com.kelin.app.domain.model.RoomSnapshot
import com.kelin.app.domain.model.StageImageKey
import com.kelin.app.feature.room.RoomCanvasTags
import com.kelin.app.feature.room.RoomFeatureModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomFourPieceBindingTest {
    private val json = KelinJson.api
    private val bootstrapSerializer =
        ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())
    private val mutationSerializer =
        ApiEnvelopeDto.serializer(MutationResultDto.serializer())

    @Test
    fun bindsFourPieceFieldsFromSessionStoreRoom() {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/full_user.json"))
        val room = RoomFeatureModel(store.asReader())
        val piece = requireNotNull(room.fourPiece)

        assertEquals(store.snapshotVersion, piece.snapshotVersion)
        assertEquals(StageImageKey.FORMED_IMAGE, piece.stageImageKey)
        assertEquals(store.snapshot?.room?.stageImageKey, room.stageImageKey)
        assertNull(piece.emotionLabel)
        assertNull(room.emotionLabel)
        assertEquals(0, RoomFourPieceBinding.letterCount(piece))
        assertEquals(PresenceStatus.HOME, piece.status)
        assertEquals(
            VitalityDisplayRules.userFacingTextStatus(
                requireNotNull(store.snapshot?.room?.textStatus),
            ),
            piece.textStatus,
        )
        assertEquals(piece.textStatus, room.userFacingTextStatus)
        assertEquals("", piece.textStatus)
        assertEquals(piece.letter, room.letter)
    }

    @Test
    fun patchRoomUpdatesFourPieceWithSameSnapshotVersion() {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val room = RoomFeatureModel(store.asReader())
        val before = requireNotNull(room.fourPiece)
        assertEquals(StageImageKey.FORMED_IMAGE, before.stageImageKey)

        val envelope = json.decodeFromString(
            mutationSerializer,
            readResource("fixtures/a1t02/feed_success.json"),
        )
        val patch = SessionPatchMapper.toDomain(
            requireNotNull(envelope.data),
            serverTime = envelope.serverTime,
        )
        store.apply(patch)

        val after = requireNotNull(room.fourPiece)
        assertEquals(store.snapshotVersion, after.snapshotVersion)
        assertEquals(patch.snapshotVersion, after.snapshotVersion)
        assertEquals(StageImageKey.WHELP_IMAGE, after.stageImageKey)
        assertEquals(store.snapshot?.room?.stageImageKey, after.stageImageKey)
        assertEquals(store.snapshot?.room?.letterKey, room.letterKey)
        assertNull(after.emotionLabel)
    }

    @Test
    fun atMostOneLetterAndNoInventedEmotionFromVitals() {
        val withLetter = RoomFourPieceBinding.fromRoom(
            room = RoomSnapshot(
                stageImageKey = StageImageKey.WHELP_IMAGE,
                letterKey = "lost_recall",
                textStatus = "它不在",
                status = PresenceStatus.HOME,
            ),
            snapshotVersion = 9,
        )
        assertEquals(1, RoomFourPieceBinding.letterCount(withLetter))
        assertEquals("lost_recall", withLetter.letter?.titleKey)
        assertNull(withLetter.emotionLabel)

        val duePromise = RoomFourPieceBinding.fromRoom(
            room = RoomSnapshot(
                stageImageKey = StageImageKey.FORMED_IMAGE,
                letterKey = "promise_due",
                textStatus = "home",
                status = PresenceStatus.HOME,
            ),
            snapshotVersion = 10,
        )
        assertEquals(1, RoomFourPieceBinding.letterCount(duePromise))
        assertEquals("之前的约定到期了", duePromise.letter?.displayTitle)
        assertNull(duePromise.emotionLabel)

        // Binding must not grow vitality fields to invent emotion.
        val methods = RoomFourPieceBinding::class.java.methods.map { it.name }.toSet()
        assertTrue(methods.none { it.contains("hunger", ignoreCase = true) })
        assertTrue(methods.none { it.contains("energy", ignoreCase = true) })
        assertTrue(methods.none { it.contains("mood", ignoreCase = true) })
    }

    @Test
    fun noSpiritMeansNoFourPiece() {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/no_spirit.json"))
        val room = RoomFeatureModel(store.asReader())
        assertNull(room.room)
        assertNull(room.fourPiece)
        assertNull(room.scene)
    }

    @Test
    fun fourPieceTagContractLocked() {
        assertEquals(
            listOf(
                RoomCanvasTags.STAGE_IMAGE,
                RoomCanvasTags.EMOTION_LABEL,
                RoomCanvasTags.LETTER,
                RoomCanvasTags.TEXT_STATUS,
            ),
            RoomCanvasTags.fourPieceTags,
        )
        assertFalse(RoomCanvasTags.fourPieceTags.any { it.contains("weather") })
        assertNotNull(RoomCanvasTags.STAGE_IMAGE)
    }

    private fun loadBootstrap(path: String) =
        BootstrapMapper.toDomain(json.decodeFromString(bootstrapSerializer, readResource(path)))

    private fun readResource(path: String): String {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return stream.bufferedReader().use { it.readText() }
    }
}
