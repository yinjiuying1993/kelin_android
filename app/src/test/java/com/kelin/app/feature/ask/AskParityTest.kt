package com.kelin.app.feature.ask

import com.kelin.app.data.ask.AskMapper
import com.kelin.app.data.network.dto.AskSpiritPublicProfileDto
import com.kelin.app.data.network.json.KelinJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class AskParityTest {
    @Test
    fun publicProfileDecodesNullableDisplayNameAndAvatarMatchingIosContract() {
        val id = UUID.fromString("50000000-0000-4000-8000-0000000000a1")
        val raw = """{"id":"$id","name":"雾生","help_count":12,"skills":[{"title":"辨认雨夜的光","rank_name":"上手匠人"}],"display_name":null,"avatar_url":null}"""
        val dto = KelinJson.api.decodeFromString(AskSpiritPublicProfileDto.serializer(), raw)
        val profile = AskMapper.toDomain(dto)
        assertEquals(id, profile.id)
        assertEquals("雾生", profile.name)
        assertEquals(12, profile.helpCount)
        assertEquals("", profile.avatarUrl)
        assertEquals("辨认雨夜的光", profile.skills.single().title)
        assertEquals("上手匠人", profile.skills.single().rankName)

        val omitted = """{"id":"$id","name":"雾生","help_count":0,"skills":[]}"""
        val omittedProfile = AskMapper.toDomain(
            KelinJson.api.decodeFromString(AskSpiritPublicProfileDto.serializer(), omitted),
        )
        assertEquals("雾生", omittedProfile.name)
        assertTrue(omittedProfile.skills.isEmpty())
    }
}
