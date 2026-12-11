package com.kelin.app.core.log

import com.kelin.app.domain.model.MemoryPublic
import com.kelin.app.domain.model.MemoryStatus
import com.kelin.app.domain.model.MemoryType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.UUID

class LogRedlineTest {
    @Test
    fun safeDiagnosticLinePasses() {
        val line = "chat_send_failed error_code=MODEL_UNAVAILABLE request_id=abc path=/api/v1/chat"
        assertTrue(KelinLogRedaction.hits(line).isEmpty())
        assertEquals(line, KelinLogRedaction.checked(line))
    }

    @Test
    fun jwtBodyAudioAndSignedUrlAreRejected() {
        val jwt = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9." +
            "eyJzdWIiOiIxMjM0NTY3ODkwIn0.dozjgNryP4J3jVmNHl0w5N_XgL0n3I9PlFUP0THsR8U"
        assertEquals(setOf(KelinLogRedaction.Hit.JWT), KelinLogRedaction.hits("auth token=$jwt"))
        assertEquals(
            setOf(KelinLogRedaction.Hit.JWT),
            KelinLogRedaction.hits("authorization=Bearer session-token"),
        )
        assertEquals(
            setOf(KelinLogRedaction.Hit.BODY),
            KelinLogRedaction.hits("chat_failed content=灯还亮着"),
        )
        assertEquals(
            setOf(KelinLogRedaction.Hit.BODY),
            KelinLogRedaction.hits("note 灯还亮着", bodies = listOf("灯还亮着")),
        )
        assertTrue(
            KelinLogRedaction.hits(
                "chat_send_failed error_code=MODEL_UNAVAILABLE",
                bodies = listOf("灯还亮着"),
            ).isEmpty(),
        )
        assertTrue(
            KelinLogRedaction.hits("tts path=/data/user/0/com.kelin.app/cache/reply.m4a")
                .contains(KelinLogRedaction.Hit.AUDIO_PATH),
        )
        assertTrue(
            KelinLogRedaction.hits("voice_url=content://media/external/audio/1")
                .contains(KelinLogRedaction.Hit.AUDIO_PATH),
        )
        assertTrue(
            KelinLogRedaction.hits(
                "https://example.supabase.co/storage/v1/object/sign/cards/a?token=abc",
            ).contains(KelinLogRedaction.Hit.SIGNED_URL),
        )
    }

    @Test
    fun memoryDetailLogStaysOnTheSafeSideOfTheRedline() {
        val summary = "不要叫宝宝，要叫阿年"
        val memory = MemoryPublic(
            id = UUID.fromString("00000000-0000-0000-0000-0000000000aa"),
            type = MemoryType.PREFERENCE,
            summary = summary,
            tags = emptyList(),
            salience = 10,
            confidence = 0.9,
            status = MemoryStatus.ACTIVE,
            version = 2,
            createdAt = "2026-09-08T00:00:00Z",
        )
        val opened = KelinLogRedaction.memoryDetailOpened(memory)
        val closed = KelinLogRedaction.memoryDetailClosed(memory.id)
        assertTrue(KelinLogRedaction.hits(opened, listOf(summary)).isEmpty())
        assertTrue(KelinLogRedaction.hits(closed, listOf(summary)).isEmpty())
        assertTrue(opened.contains("preference"))
        assertTrue(!opened.contains(summary))
    }

    @Test
    fun mainSourcesDoNotLogDirectly() {
        val root = sourceRoot()
        val forbidden = listOf(
            Regex("""android\.util\.Log"""),
            Regex("""(?m)^\s*println\("""),
            Regex("""System\.out"""),
            Regex("""\bTimber\."""),
        )
        val offenders = root.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .flatMap { file ->
                val text = file.readText()
                forbidden.filter { it.containsMatchIn(text) }.map { file.relativeTo(root).path }
            }
            .toList()
        assertTrue(offenders.toString(), offenders.isEmpty())
    }

    private fun sourceRoot(): File {
        val start = File(requireNotNull(System.getProperty("user.dir")))
        val names = listOf("src/main/java", "app/src/main/java")
        generateSequence(start) { it.parentFile }.take(5).forEach { dir ->
            names.forEach { name ->
                val candidate = File(dir, name)
                if (File(candidate, "com/kelin/app").isDirectory) return candidate
            }
        }
        error("main sources not found from ${start.absolutePath}")
    }
}
