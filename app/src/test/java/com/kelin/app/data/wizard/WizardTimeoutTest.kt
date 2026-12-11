package com.kelin.app.data.wizard

import com.kelin.app.data.chat.ChatPaths
import com.kelin.app.data.network.dto.WizardReadingKindDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class WizardTimeoutTest {
    @Test
    fun writesWaitLongerThanReadsAndChatIsSeparate() {
        assertEquals(120L, WizardTimeouts.WRITE_SECONDS)
        assertEquals(15L, WizardTimeouts.READ_SECONDS)
        assertEquals(80L, WizardTimeouts.CHAT_POST_SECONDS)
        listOf(
            WizardPaths.PEACH,
            WizardPaths.ZIWEI,
            WizardPaths.DIVINATION,
            WizardPaths.TAROT,
        ).forEach { path ->
            assertTrue(WizardTimeouts.appliesTo(path))
            assertEquals(WizardTimeouts.WRITE_SECONDS, WizardTimeouts.seconds(path))
        }
        val list = WizardPaths.readings(WizardReadingKindDto.PEACH_BLOSSOM, "abc", 30)
        val detail = WizardPaths.reading(UUID.fromString("00000000-0000-4000-8000-0000000000d1"))
        assertEquals(WizardTimeouts.READ_SECONDS, WizardTimeouts.seconds(list))
        assertEquals(WizardTimeouts.READ_SECONDS, WizardTimeouts.seconds(detail))
        assertFalse(WizardTimeouts.appliesTo(ChatPaths.CREATE_PATH))
        assertTrue(WizardTimeouts.WRITE_SECONDS != WizardTimeouts.CHAT_POST_SECONDS)
        assertTrue(WizardTimeouts.READ_SECONDS != WizardTimeouts.CHAT_POST_SECONDS)
    }
}
