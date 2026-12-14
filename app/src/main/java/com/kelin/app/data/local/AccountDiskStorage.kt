package com.kelin.app.data.local

import com.kelin.app.data.chat.ChatHistoryCache
import com.kelin.app.data.chat.ChatMessageStore
import com.kelin.app.data.sync.PendingOperation
import com.kelin.app.data.sync.PendingOperationStore
import com.kelin.app.data.sync.withOriginalRequest
import com.kelin.app.data.wizard.WizardPendingRequest
import com.kelin.app.data.wizard.WizardPendingStore
import com.kelin.app.domain.model.BootstrapSnapshot
import com.kelin.app.domain.model.ChatMessage
import com.kelin.app.domain.model.ChatMessageStatus
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.feature.launch.PendingHatch
import com.kelin.app.feature.launch.PendingHatchStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.util.UUID

/** One local-format file per account, outside backups. No API payloads are interpreted here. */
internal class AccountDiskStorage(directory: File) {
    private val folder = directory.toPath()

    val bootstrap: BootstrapLocalStore = object : BootstrapLocalStore {
        override suspend fun upsert(accountUserId: UUID, snapshot: BootstrapSnapshot) =
            update(accountUserId) { it.copy(snapshot = snapshot) }

        override suspend fun fetch(accountUserId: UUID): BootstrapSnapshot? =
            onDisk { read(accountUserId).snapshot }

        override suspend fun clear(accountUserId: UUID) =
            update(accountUserId) { it.copy(snapshot = null) }

        override suspend fun clearAll() = onDisk {
            if (!Files.isDirectory(folder)) return@onDisk
            Files.newDirectoryStream(folder, "*.json").use { files ->
                for (file in files) {
                    val account = runCatching { UUID.fromString(file.fileName.toString().removeSuffix(".json")) }
                        .getOrNull() ?: continue
                    val previous = read(account)
                    if (previous.snapshot != null) write(account, previous.copy(snapshot = null))
                }
            }
        }
    }

    val chatHistory = ChatHistoryCache(object : ChatMessageStore {
        override suspend fun read(accountId: UUID): List<ChatMessage> =
            onDisk { this@AccountDiskStorage.read(accountId).messages }

        override suspend fun replace(accountId: UUID, messages: List<ChatMessage>) =
            update(accountId) {
                var settled = 0
                val retained = messages.asReversed().filter { message ->
                    when (message.status) {
                        ChatMessageStatus.ACCEPTED, ChatMessageStatus.GENERATED -> ++settled <= MAX_SETTLED_MESSAGES
                        else -> true // Never evict queued, sending, or failed user messages.
                    }
                }.asReversed()
                it.copy(messages = retained)
            }

        override suspend fun clear(accountId: UUID) =
            update(accountId) { it.copy(messages = emptyList()) }
    })

    val pending: PendingOperationStore = object : PendingOperationStore {
        override suspend fun upsert(record: PendingOperation) = update(record.accountUserId) { state ->
            val existing = state.pending.firstOrNull { it.id == record.id }
            state.copy(pending = state.pending.filterNot { it.id == record.id } + record.withOriginalRequest(existing))
        }

        override suspend fun fetch(accountUserId: UUID): List<PendingOperation> =
            onDisk { read(accountUserId).pending }

        override suspend fun delete(id: UUID, accountUserId: UUID) =
            update(accountUserId) { state -> state.copy(pending = state.pending.filterNot { it.id == id }) }
    }

    val wizardPending: WizardPendingStore = object : WizardPendingStore {
        override suspend fun load(account: UUID, spirit: UUID, kind: WizardKind): WizardPendingRequest? =
            onDisk { read(account).wizardPending.firstOrNull { it.spiritId == spirit.toString() && it.kind == kind } }

        override suspend fun save(account: UUID, request: WizardPendingRequest) = update(account) { state ->
            val saved = state.wizardPending.filterNot { it.spiritId == request.spiritId && it.kind == request.kind }
            state.copy(wizardPending = saved + request)
        }

        override suspend fun remove(account: UUID, request: WizardPendingRequest) = update(account) { state ->
            state.copy(wizardPending = state.wizardPending.filterNot {
                it.spiritId == request.spiritId && it.kind == request.kind && it.clientId == request.clientId
            })
        }
    }

    val pendingHatch: PendingHatchStore = object : PendingHatchStore {
        override suspend fun read(accountId: UUID): PendingHatch? =
            onDisk { this@AccountDiskStorage.read(accountId).pendingHatch }

        override suspend fun save(accountId: UUID, pending: PendingHatch) =
            update(accountId) { it.copy(pendingHatch = pending) }

        override suspend fun clear(accountId: UUID) =
            update(accountId) { it.copy(pendingHatch = null) }
    }

    suspend fun clearAccount(accountId: UUID) = onDisk {
        // Remove an interrupted write too; an abandoned temporary file is never read.
        Files.deleteIfExists(temporary(accountId))
        Files.deleteIfExists(path(accountId))
        Unit
    }

    private suspend fun update(accountId: UUID, transform: (AccountRecord) -> AccountRecord) = onDisk {
        val previous = read(accountId)
        val next = transform(previous)
        if (next != previous) write(accountId, next)
    }

    private fun read(accountId: UUID): AccountRecord {
        val encoded = try {
            Files.readAllBytes(path(accountId))
        } catch (_: NoSuchFileException) {
            return AccountRecord(accountId.toString())
        }
        val record = try {
            json.decodeFromString(AccountRecord.serializer(), encoded.decodeToString(throwOnInvalidSequence = true))
        } catch (_: Exception) {
            throw IOException("Unreadable local account data")
        }
        if (record.format != 1 || record.accountId != accountId.toString() ||
            record.pending.any { it.accountUserId != accountId }
        ) {
            throw IOException("Unsupported or mismatched local account data")
        }
        return record
    }

    private fun write(accountId: UUID, record: AccountRecord) {
        Files.createDirectories(folder)
        val temporary = temporary(accountId)
        try {
            val content = json.encodeToString(AccountRecord.serializer(), record).encodeToByteArray()
            FileOutputStream(temporary.toFile()).use { stream ->
                stream.write(content)
                stream.fd.sync()
            }
            Files.move(temporary, path(accountId), ATOMIC_MOVE, REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(temporary)
        }
    }

    private fun path(accountId: UUID): Path = folder.resolve("$accountId.json")
    private fun temporary(accountId: UUID): Path = folder.resolve("$accountId.tmp")

    private suspend fun <T> onDisk(action: () -> T): T = withContext(Dispatchers.IO) {
        lock.withLock { action() }
    }

    @Serializable
    private data class AccountRecord(
        val accountId: String,
        val format: Int = 1,
        val snapshot: BootstrapSnapshot? = null,
        val messages: List<ChatMessage> = emptyList(),
        val pending: List<PendingOperation> = emptyList(),
        val wizardPending: List<WizardPendingRequest> = emptyList(),
        val pendingHatch: PendingHatch? = null,
    )

    private companion object {
        const val MAX_SETTLED_MESSAGES = 50
        // Serialize read-modify-write even if the app graph is recreated in the same process.
        val lock = Mutex()
        val json = Json { encodeDefaults = true }
    }
}
