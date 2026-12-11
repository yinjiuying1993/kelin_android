package com.kelin.app.core.log

import com.kelin.app.domain.model.MemoryPublic
import java.util.UUID

/**
 * Diagnostic facts that are safe to log (A5-T02 / A9-T04).
 * A line may carry ids, error codes, routes, and versions.
 * It must not carry a JWT, message or memory body, audio path, or signed URL.
 */
object KelinLogRedaction {
    enum class Hit {
        JWT,
        BODY,
        AUDIO_PATH,
        SIGNED_URL,
    }

    fun memoryDetailOpened(memory: MemoryPublic): String =
        checked(
            "memory_detail_opened id=${memory.id} type=${memory.type.name.lowercase()} " +
                "status=${memory.status.name.lowercase()} version=${memory.version}",
            bodies = listOf(memory.summary),
        )

    fun memoryDetailClosed(id: UUID): String =
        checked("memory_detail_closed id=$id")

    fun checked(line: String, bodies: List<String> = emptyList()): String {
        val hits = hits(line, bodies)
        require(hits.isEmpty()) { "log redline: $hits" }
        return line
    }

    fun hits(line: String, bodies: List<String> = emptyList()): Set<Hit> {
        val found = linkedSetOf<Hit>()
        if (JWT.containsMatchIn(line) || BEARER.containsMatchIn(line) || TOKEN_FIELD.containsMatchIn(line)) {
            found += Hit.JWT
        }
        if (BODY_FIELD.containsMatchIn(line) || bodies.any { containsMemoryBody(line, it) }) {
            found += Hit.BODY
        }
        if (AUDIO.containsMatchIn(line)) {
            found += Hit.AUDIO_PATH
        }
        if (SIGNED.containsMatchIn(line)) {
            found += Hit.SIGNED_URL
        }
        return found
    }

    /** Returns true when [message] appears to contain memory body text. */
    fun containsMemoryBody(
        message: String,
        summary: String,
    ): Boolean {
        val body = summary.trim()
        if (body.isEmpty()) return false
        return message.contains(body)
    }

    private val JWT = Regex("""eyJ[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}""")
    private val BEARER = Regex("""(?i)\bbearer\s+\S+""")
    private val TOKEN_FIELD = Regex(
        """(?i)\b(refresh_token|access_token|id_token|authorization)\s*[=:]\s*\S+""",
    )
    private val BODY_FIELD = Regex(
        """(?i)\b(content|summary|transcript|prompt|body|letter|caption)\s*=\s*\S""",
    )
    private val AUDIO = Regex(
        """(?i)(\.(m4a|wav|mp3|aac|ogg|flac)\b|(file|content)://|\bvoice_url\s*=|/storage/emulated/)""",
    )
    private val SIGNED = Regex(
        """(?i)(/object/sign/|[?&](token|x-amz-signature|signature)=)""",
    )
}
