package com.kelin.app.domain.rules

import com.kelin.app.core.session.SessionStore
import com.kelin.app.core.session.asReader
import com.kelin.app.data.network.dto.ApiEnvelopeDto
import com.kelin.app.data.network.dto.BootstrapSnapshotDto
import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.network.mapper.BootstrapMapper
import com.kelin.app.domain.model.LifeBand
import com.kelin.app.domain.model.VitalityTone
import com.kelin.app.domain.rules.ClientSettlementBan
import com.kelin.app.feature.room.RoomFeatureModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VitalityDisplayRulesTest {
    private val json = KelinJson.api
    private val bootstrapSerializer =
        ApiEnvelopeDto.serializer(BootstrapSnapshotDto.serializer())

    @Test
    fun hungerAndEnergyBandsMapToCopyWithoutLocalDecay() {
        assertEquals("很饿", VitalityDisplayRules.hungerBandName(LifeBand.L0))
        assertEquals("有点饿", VitalityDisplayRules.hungerBandName(LifeBand.L1))
        assertEquals("正常", VitalityDisplayRules.hungerBandName(LifeBand.L2))
        assertEquals("饱足", VitalityDisplayRules.hungerBandName(LifeBand.L3))
        assertEquals("饱足", VitalityDisplayRules.hungerBandName(LifeBand.L4))

        assertEquals("饿了", VitalityDisplayRules.hungerHomepageLabel(LifeBand.L0))
        assertEquals("有点饿", VitalityDisplayRules.hungerHomepageLabel(LifeBand.L1))
        assertNull(VitalityDisplayRules.hungerHomepageLabel(LifeBand.L2))
        assertNull(VitalityDisplayRules.hungerHomepageLabel(LifeBand.L4))

        assertEquals("很困", VitalityDisplayRules.energyBandName(LifeBand.L0))
        assertEquals("有点困", VitalityDisplayRules.energyBandName(LifeBand.L1))
        assertEquals("精神", VitalityDisplayRules.energyBandName(LifeBand.L3))
        assertEquals("困了", VitalityDisplayRules.energyHomepageLabel(LifeBand.L0))
        assertEquals("有点困", VitalityDisplayRules.energyHomepageLabel(LifeBand.L1))
        assertNull(VitalityDisplayRules.energyHomepageLabel(LifeBand.L2))

        assertEquals(VitalityTone.CAUTION, VitalityDisplayRules.toneForHungerBand(LifeBand.L0))
        assertEquals(VitalityTone.WARM, VitalityDisplayRules.toneForHungerBand(LifeBand.L1))
        assertEquals(VitalityTone.COLD, VitalityDisplayRules.toneForEnergyBand(LifeBand.L1))
    }

    @Test
    fun emotionLabelsAndMoodCopyAreReadOnlyMaps() {
        assertEquals("饿了", VitalityDisplayRules.emotionDisplayLabel("hungry"))
        assertEquals("困了", VitalityDisplayRules.emotionDisplayLabel("tired"))
        assertEquals("又饿又困", VitalityDisplayRules.emotionDisplayLabel("hungry_and_tired"))
        assertEquals("满足", VitalityDisplayRules.emotionDisplayLabel("satisfied"))
        assertEquals("平静", VitalityDisplayRules.emotionDisplayLabel("calm"))
        assertEquals("不安", VitalityDisplayRules.emotionDisplayLabel("uneasy"))
        assertNull(VitalityDisplayRules.emotionDisplayLabel(null))
        assertNull(VitalityDisplayRules.emotionDisplayLabel(""))

        assertEquals(VitalityTone.WARM, VitalityDisplayRules.toneForEmotion("hungry"))
        assertEquals(VitalityTone.COLD, VitalityDisplayRules.toneForEmotion("tired"))
        assertEquals(VitalityTone.POSITIVE, VitalityDisplayRules.toneForEmotion("satisfied"))
        assertEquals(VitalityTone.CAUTION, VitalityDisplayRules.toneForEmotion("uneasy"))
        assertEquals(VitalityTone.NEUTRAL, VitalityDisplayRules.toneForEmotion("calm"))
    }

    @Test
    fun textStatusStripsRawPresenceKeys() {
        assertEquals("", VitalityDisplayRules.userFacingTextStatus("home"))
        assertEquals("", VitalityDisplayRules.userFacingTextStatus("AWAY"))
        assertEquals("", VitalityDisplayRules.userFacingTextStatus("study"))
        assertEquals("", VitalityDisplayRules.userFacingTextStatus("lost"))
        assertEquals("门口有足迹", VitalityDisplayRules.userFacingTextStatus("门口有足迹"))
    }

    @Test
    fun roomFeatureExposesUserFacingTextStatusFromSnapshot() {
        val store = SessionStore()
        store.replace(loadBootstrap("fixtures/bootstrap/just_created.json"))
        val room = RoomFeatureModel(store.asReader())
        // fixture text_status is often the raw key "home"
        assertEquals(
            VitalityDisplayRules.userFacingTextStatus(requireNotNull(room.textStatus)),
            room.userFacingTextStatus,
        )
    }

    @Test
    fun vitalityRulesDoNotOfferLocalSettlementApis() {
        val methods = VitalityDisplayRules::class.java.methods.map { it.name }.toSet()
        for (forbidden in listOf("decay", "adjustHunger", "adjustEnergy", "adjustMood", "settle")) {
            assertTrue(
                "must not expose local vitality settlement helper named like $forbidden",
                methods.none { it.contains(forbidden, ignoreCase = true) },
            )
        }
        for (field in ClientSettlementBan.forbiddenVitalityCounters) {
            assertTrue(field in ClientSettlementBan.forbiddenLocalMutations)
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
