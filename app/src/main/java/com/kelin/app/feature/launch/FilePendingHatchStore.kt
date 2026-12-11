package com.kelin.app.feature.launch

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.util.UUID

/** Callers provide an app-private directory. The old intent survives an interrupted replacement. */
internal class FilePendingHatchStore(private val directory: File) : PendingHatchStore {
    override suspend fun read(accountId: UUID): PendingHatch? = withContext(Dispatchers.IO) {
        val body = try {
            Files.readAllBytes(path(accountId)).decodeToString()
        } catch (_: NoSuchFileException) {
            return@withContext null
        }
        Json.decodeFromString<PendingHatch>(body)
    }

    override suspend fun save(accountId: UUID, pending: PendingHatch) = withContext(Dispatchers.IO) {
        val folder = Files.createDirectories(directory.toPath())
        val temporary = Files.createTempFile(folder, "hatch-", ".tmp")
        try {
            FileOutputStream(temporary.toFile()).use { stream ->
                stream.write(Json.encodeToString(PendingHatch.serializer(), pending).encodeToByteArray())
                stream.fd.sync()
            }
            Files.move(temporary, path(accountId), ATOMIC_MOVE, REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(temporary)
        }
        Unit
    }

    override suspend fun clear(accountId: UUID) = withContext(Dispatchers.IO) {
        Files.deleteIfExists(path(accountId))
        Unit
    }

    private fun path(accountId: UUID) = directory.toPath().resolve("$accountId.json")
}
