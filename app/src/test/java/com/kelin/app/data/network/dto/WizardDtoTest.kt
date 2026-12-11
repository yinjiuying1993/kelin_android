package com.kelin.app.data.network.dto

import com.kelin.app.data.network.json.KelinJson
import com.kelin.app.data.wizard.WizardDecode
import com.kelin.app.data.wizard.WizardPaths
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class WizardDtoTest {
    private val json = KelinJson.api

    @Test
    fun peachZiweiAndListDecodeAndExtraKeysFail() {
        val peach = json.decodeFromString(
            ApiEnvelopeDto.serializer(WizardPeachDto.serializer()),
            PEACH,
        )
        val peachData = requireNotNull(peach.data)
        WizardDecode.peach(peachData)
        assertEquals("甲子", peachData.pillars.year)
        val emptyPattern = json.decodeFromString(
            ApiEnvelopeDto.serializer(WizardPeachDto.serializer()),
            PEACH.replace("\"pattern\":\"……\"", "\"pattern\":\"\""),
        )
        assertEquals("", requireNotNull(emptyPattern.data).pattern)

        val ziwei = json.decodeFromString(
            ApiEnvelopeDto.serializer(WizardZiweiDto.serializer()),
            ZIWEI,
        )
        assertEquals(WizardGenderDto.FEMALE, requireNotNull(ziwei.data).gender)
        assertTrue(
            runCatching {
                json.decodeFromString(ApiEnvelopeDto.serializer(WizardPeachDto.serializer()), ZIWEI)
            }.exceptionOrNull() is SerializationException,
        )
        assertTrue(
            runCatching {
                json.decodeFromString(ApiEnvelopeDto.serializer(WizardZiweiDto.serializer()), PEACH)
            }.exceptionOrNull() is SerializationException,
        )
        assertTrue(
            runCatching {
                json.decodeFromString(
                    ApiEnvelopeDto.serializer(WizardPeachDto.serializer()),
                    PEACH.replace("\"career\":\"……\"", "\"career\":\"……\",\"chart\":{}"),
                )
            }.exceptionOrNull() is SerializationException,
        )

        val page = json.decodeFromString(
            ApiEnvelopeDto.serializer(WizardReadingPageDto.serializer()),
            EMPTY_PAGE,
        )
        val pageData = requireNotNull(page.data)
        assertTrue(pageData.items.isEmpty())
        assertNull(pageData.nextCursor)
        assertFalse(pageData.hasMore)
        val listed = json.decodeFromString(
            ApiEnvelopeDto.serializer(WizardReadingPageDto.serializer()),
            PAGE_WITH_ITEM,
        )
        assertEquals("阳历 1998-03-21 12时", requireNotNull(listed.data).items[0].summary)
        assertEquals(WizardReadingKindDto.PEACH_BLOSSOM, listed.data!!.items[0].kind)
    }

    @Test
    fun divinationAndTarotKeepServerTextAndCardOrder() {
        val cast = json.decodeFromString(
            ApiEnvelopeDto.serializer(WizardDivinationDto.serializer()),
            DIVINATION,
        )
        val castData = requireNotNull(cast.data)
        assertEquals(8, castData.upper)
        assertEquals(6, castData.movingLine)
        assertEquals("坤为地", castData.primaryName)
        assertEquals("山地剥", castData.changedName)
        assertEquals(WizardGradeDto.MIDDLE, castData.grade)
        assertEquals("", castData.verse)
        assertTrue(
            runCatching {
                json.decodeFromString(
                    ApiEnvelopeDto.serializer(WizardDivinationDto.serializer()),
                    DIVINATION.replace("\"中平签\"", "\"大吉\""),
                )
            }.exceptionOrNull() is SerializationException,
        )

        val tarot = WizardDecode.decodeTarot(TAROT)
        val cards = requireNotNull(tarot.data).cards
        assertEquals(WizardTarotPositionDto.PRESENT, cards[1].position)
        assertEquals("乙牌", cards[1].name)
        assertTrue(cards[1].reversed)
        assertEquals("", tarot.data!!.past)
        val swapped = TAROT.replace(
            """{"position":"past","name":"甲牌","reversed":false}""",
            """{"position":"future","name":"甲牌","reversed":false}""",
        ).replace(
            """{"position":"future","name":"丙牌","reversed":false}""",
            """{"position":"past","name":"丙牌","reversed":false}""",
        )
        assertTrue(
            runCatching { WizardDecode.decodeTarot(swapped) }.exceptionOrNull() is SerializationException,
        )
    }

    @Test
    fun requestsOmitComputedFieldsAndPathsStayOnTheWizardRoutes() {
        val birth = json.encodeToString(
            WizardBirthRequestDto.serializer(),
            WizardBirthRequestDto(
                clientId = "00000000-0000-4000-8000-0000000000c1",
                calendar = WizardCalendarDto.SOLAR,
                year = 1998,
                month = 3,
                day = 21,
                hour = 12,
                leapMonth = false,
                gender = WizardGenderDto.FEMALE,
            ),
        )
        assertEquals(
            setOf("client_id", "calendar", "year", "month", "day", "hour", "leap_month", "gender"),
            json.parseToJsonElement(birth).jsonObject.keys,
        )
        val numbers = WizardDecode.divinationRequest(
            "00000000-0000-4000-8000-0000000000c2",
            listOf(8, 16),
            "问一下",
        )
        val castBody = json.encodeToString(WizardDivinationRequestDto.serializer(), numbers)
        assertEquals(setOf("client_id", "numbers", "question"), json.parseToJsonElement(castBody).jsonObject.keys)
        assertTrue(
            runCatching {
                WizardDecode.divinationRequest("00000000-0000-4000-8000-0000000000c2", listOf(8), "问一下")
            }.exceptionOrNull() is SerializationException,
        )
        val tarotBody = json.encodeToString(
            WizardTarotRequestDto.serializer(),
            WizardTarotRequestDto("00000000-0000-4000-8000-0000000000c3", "问一下"),
        )
        assertEquals(setOf("client_id", "question"), json.parseToJsonElement(tarotBody).jsonObject.keys)

        val id = UUID.fromString("00000000-0000-4000-8000-0000000000d1")
        assertEquals("/wizard/peach-blossom", WizardPaths.PEACH)
        assertEquals("/wizard/ziwei", WizardPaths.ZIWEI)
        assertEquals("/wizard/divination", WizardPaths.DIVINATION)
        assertEquals("/wizard/tarot", WizardPaths.TAROT)
        assertEquals("/wizard/readings?kind=peach_blossom", WizardPaths.readings(WizardReadingKindDto.PEACH_BLOSSOM))
        assertEquals(
            "/wizard/readings?kind=tarot&cursor=abc&limit=30",
            WizardPaths.readings(WizardReadingKindDto.TAROT, "abc", 30),
        )
        assertEquals("/wizard/readings/$id", WizardPaths.reading(id))
    }

    private companion object {
        const val PEACH: String = """
            {"ok":true,"data":{"id":"00000000-0000-4000-8000-0000000000d1","pillars":{"year":"甲子","month":"乙丑","day":"丙寅","hour":"丁卯"},"gender":"female","calendar":"solar","leap_month":false,"pattern":"……","day_master":"……","marriage":"……","wealth":"……","career":"……"},"error":null,"request_id":"00000000-0000-4000-8000-0000000000f1","server_time":"2026-11-19T00:00:00Z"}
        """
        const val ZIWEI: String = """
            {"ok":true,"data":{"id":"00000000-0000-4000-8000-0000000000d2","pillars":{"year":"甲子","month":"乙丑","day":"丙寅","hour":"丁卯"},"gender":"female","calendar":"solar","leap_month":false,"marriage":"……","career":"……","wealth":"……"},"error":null,"request_id":"00000000-0000-4000-8000-0000000000f2","server_time":"2026-11-19T00:00:00Z"}
        """
        const val DIVINATION: String = """
            {"ok":true,"data":{"id":"00000000-0000-4000-8000-0000000000d3","upper":8,"lower":8,"moving_line":6,"primary_name":"坤为地","changed_name":"山地剥","question":"问一下","grade":"中平签","verse":"","answer":""},"error":null,"request_id":"00000000-0000-4000-8000-0000000000f3","server_time":"2026-11-19T00:00:00Z"}
        """
        const val TAROT: String = """
            {"ok":true,"data":{"id":"00000000-0000-4000-8000-0000000000d4","question":"问一下","cards":[{"position":"past","name":"甲牌","reversed":false},{"position":"present","name":"乙牌","reversed":true},{"position":"future","name":"丙牌","reversed":false}],"past":"","present":"","future":""},"error":null,"request_id":"00000000-0000-4000-8000-0000000000f4","server_time":"2026-11-19T00:00:00Z"}
        """
        const val EMPTY_PAGE: String = """
            {"ok":true,"data":{"items":[],"next_cursor":null,"has_more":false},"error":null,"request_id":"00000000-0000-4000-8000-0000000000f1","server_time":"2026-11-19T00:00:00Z"}
        """
        const val PAGE_WITH_ITEM: String = """
            {"ok":true,"data":{"items":[{"id":"00000000-0000-4000-8000-0000000000d1","kind":"peach_blossom","created_at":"2026-11-19T03:00:00Z","summary":"阳历 1998-03-21 12时"}],"next_cursor":null,"has_more":false},"error":null,"request_id":"00000000-0000-4000-8000-0000000000f1","server_time":"2026-11-19T00:00:00Z"}
        """
    }
}
