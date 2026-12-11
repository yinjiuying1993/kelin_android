package com.kelin.app.feature.growth

import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asPatchApplier
import com.kelin.app.core.session.asReader
import com.kelin.app.data.memory.FakeMemoryService
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.dto.MutationResultDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.data.network.mapper.SessionPatchMapper
import com.kelin.app.domain.model.CognitionTier
import com.kelin.app.domain.model.GrowthTraitsFacts
import com.kelin.app.domain.model.RoomDockAction
import com.kelin.app.domain.model.RoomUserIntent
import com.kelin.app.domain.model.SessionPatch
import com.kelin.app.domain.model.SpiritStage
import com.kelin.app.domain.model.StageImageKey
import com.kelin.app.domain.rules.ClientSettlementBan
import com.kelin.app.domain.rules.GrowthStageDerivationBan
import com.kelin.app.domain.rules.GrowthTraitsSettlementBan
import com.kelin.app.domain.rules.GrowthValueFingerprint
import com.kelin.app.domain.rules.RoomDockIntentRules
import com.kelin.app.domain.model.TraitDimension
import com.kelin.app.feature.chat.ChatFeatureModel
import com.kelin.app.feature.memory.MemoryFeatureModel
import com.kelin.app.feature.room.RoomFeatureModel
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A6-T05: Feature / ViewModel interactions must not rewrite growth fields
 * (stage, stage_image_key, spirit version/name, trait facts) except via server patch.
 */
class GrowthValueImmutabilityTest {
    private val json = KelinJson.api
    private val bootstrapSerializer =
        ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())
    private val mutationSerializer =
        ApiEnvelopeDto.serializer(MutationResultDto.serializer())

    @Test
    fun roomChatMemoryGrowthReadsDoNotRewriteStoreGrowthFields() = runTest {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/full_user.json"))
        val reader = store.asReader()
        val growth = GrowthFeatureModel(reader)
        val before = GrowthValueFingerprint.capture(store, growth)

        val room = RoomFeatureModel(reader)
        val chat = ChatFeatureModel(reader, store.asPatchApplier())
        val memory = MemoryFeatureModel(reader, FakeMemoryService(initialItems = emptyList()))

        // Read-only projections / UI helpers.
        assertEquals(before.stage, growth.stage)
        assertEquals(before.stageImageKey, growth.stageImageKey)
        assertEquals(before.stage, room.fourPiece?.let { store.snapshot!!.spirit!!.stage })
        assertEquals(before.snapshotVersion, room.snapshotVersion)
        assertEquals(before.snapshotVersion, chat.snapshotVersion)
        assertEquals(before.snapshotVersion, memory.snapshotVersion)
        assertEquals(before.snapshotVersion, growth.snapshotVersion)

        // Room intents must not touch growth.
        room.dispatch(RoomUserIntent.OpenMoreMenu)
        room.dispatch(RoomUserIntent.DismissMoreMenu)
        for (action in RoomDockAction.entries) {
            RoomDockIntentRules.intentForPrimary(action)
        }

        // Memory list reload with empty seed — still no store growth rewrite.
        memory.reload()

        val after = GrowthValueFingerprint.capture(store, growth)
        assertEquals(before, after.copy(traitsFacts = before.traitsFacts))
        assertEquals(before.stage, store.snapshot?.spirit?.stage)
        assertEquals(before.stageImageKey, store.snapshot?.room?.stageImageKey)
        assertEquals(before.spiritVersion, store.snapshot?.spirit?.version)
        assertEquals(before.spiritName, store.snapshot?.spirit?.name)
    }

    @Test
    fun applyServerTraitsDoesNotMutateSessionStoreSpiritOrRoom() {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val growth = GrowthFeatureModel(store.asReader())
        val before = GrowthValueFingerprint.capture(store, growth)

        growth.applyServerTraits(
            GrowthTraitsFacts(
                closeness = 78,
                curiosity = 40,
                sharpness = 20,
                nocturnal = 66,
                stubborn = 55,
                cognition = CognitionTier.FAMILIAR,
            ),
        )

        val afterStore = GrowthValueFingerprint.capture(store, growth = null)
        assertEquals(before.snapshotVersion, afterStore.snapshotVersion)
        assertEquals(before.stage, afterStore.stage)
        assertEquals(before.stageImageKey, afterStore.stageImageKey)
        assertEquals(before.spiritVersion, afterStore.spiritVersion)
        assertEquals(before.spiritName, afterStore.spiritName)
        // Traits live only on GrowthFeatureModel until wire exposes them.
        assertEquals(78, growth.traitsFacts!!.closeness)
        assertEquals(CognitionTier.FAMILIAR, growth.traitsFacts!!.cognition)
    }

    @Test
    fun onlyAuthoritativePatchMayChangeStageImageInStore() {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val growth = GrowthFeatureModel(store.asReader())
        val before = GrowthValueFingerprint.capture(store, growth)
        assertEquals(SpiritStage.FORMED, before.stage)
        assertEquals(StageImageKey.FORMED_IMAGE, before.stageImageKey)

        // Feature reads alone — unchanged.
        growth.stageTitle
        growth.stageImageName
        assertEquals(before, GrowthValueFingerprint.capture(store, growth))

        // Server patch changes image key only.
        store.apply(
            SessionPatch(
                snapshotVersion = 2,
                room = store.snapshot!!.room!!.copy(stageImageKey = StageImageKey.AWAKE_IMAGE),
            ),
        )
        val after = GrowthValueFingerprint.capture(store, growth)
        assertEquals(2, after.snapshotVersion)
        assertEquals(StageImageKey.AWAKE_IMAGE, after.stageImageKey)
        assertEquals("awake_image", growth.stageImageName)
        // Stage enum unchanged when patch omitted spirit.
        assertEquals(SpiritStage.FORMED, after.stage)
        assertEquals(before.spiritVersion, after.spiritVersion)
    }

    @Test
    fun patchWithoutGrowthFieldsKeepsStageFingerprint() {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val growth = GrowthFeatureModel(store.asReader())
        val before = GrowthValueFingerprint.capture(store, growth)

        store.apply(SessionPatch(snapshotVersion = 2))

        val after = GrowthValueFingerprint.capture(store, growth)
        assertEquals(2, after.snapshotVersion)
        assertEquals(before.stage, after.stage)
        assertEquals(before.stageImageKey, after.stageImageKey)
        assertEquals(before.spiritName, after.spiritName)
        assertEquals(before.spiritVersion, after.spiritVersion)
    }

    @Test
    fun chatFeedPatchGrowthFieldsTrackStoreNotFeatureInvention() {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val growth = GrowthFeatureModel(store.asReader())
        val chat = ChatFeatureModel(store.asReader(), store.asPatchApplier())

        val envelope = json.decodeFromString(
            mutationSerializer,
            readResource("fixtures/a1t02/feed_success.json"),
        )
        val patch = SessionPatchMapper.toDomain(requireNotNull(envelope.data))
        chat.onServerChatSuccess(patch)

        // Growth Feature mirrors SessionStore after authoritative patch — no local invent.
        assertEquals(store.snapshotVersion, growth.snapshotVersion)
        assertEquals(store.snapshot?.spirit?.stage, growth.stage)
        assertEquals(store.snapshot?.room?.stageImageKey, growth.stageImageKey)
        assertEquals(store.snapshot?.spirit?.name, growth.spiritName)
        if (patch.room?.stageImageKey != null) {
            assertEquals(patch.room!!.stageImageKey, growth.stageImageKey)
        }
        if (patch.spirit?.stage != null) {
            assertEquals(patch.spirit!!.stage, growth.stage)
        }
    }

    @Test
    fun featureModelsExposeNoGrowthRewriteApis() {
        val bannedExact = listOf(
            "increaseBond",
            "setStage",
            "setStageLocally",
            "setStageImage",
            "advanceStage",
            "deriveStage",
            "evaluateEvolution",
            "adjustTrait",
            "setCloseness",
            "setCuriosity",
            "setSharpness",
            "setNocturnal",
            "setStubborn",
            "setCognition",
        )
        for (type in listOf(
            GrowthFeatureModel::class.java,
            RoomFeatureModel::class.java,
            ChatFeatureModel::class.java,
            MemoryFeatureModel::class.java,
        )) {
            val methods = type.methods.map { it.name }.toSet()
            for (name in bannedExact) {
                assertFalse("${type.simpleName} must not expose $name", name in methods)
            }
        }
        // Hard-fail ban surfaces remain available for tests / call sites.
        assertFails { ClientSettlementBan.setStageLocally("awake") }
        assertFails { ClientSettlementBan.increaseBond(1) }
        assertFails {
            GrowthStageDerivationBan.deriveStageFromBond(bond = 99, activeMemoryTypeCount = 3)
        }
        assertFails {
            GrowthTraitsSettlementBan.adjustTrait(TraitDimension.CLOSENESS, 50, 1)
        }
    }

    private fun assertFails(block: () -> Unit) {
        try {
            block()
            throw AssertionError("expected settlement / derivation ban")
        } catch (_: IllegalStateException) {
            // expected
        }
    }

    private fun loadBootstrap(path: String) =
        BootstrapMapper.toDomain(json.decodeFromString(bootstrapSerializer, readResource(path)))

    private fun readResource(path: String): String {
        val loader = requireNotNull(javaClass.classLoader)
        val stream = requireNotNull(loader.getResourceAsStream(path)) { "missing $path" }
        return stream.bufferedReader().use { it.readText() }
    }
}
