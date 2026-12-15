package com.kelin.app.feature.memory

import com.kelin.app.core.log.KelinLogRedaction
import com.kelin.app.core.session.SessionPatchApplier
import com.kelin.app.core.session.SessionSnapshotReader
import com.kelin.app.data.memory.MemoryClientIdStore
import com.kelin.app.data.memory.MemoryListQuery
import com.kelin.app.data.memory.MemoryService
import com.kelin.app.domain.model.MemoryConfirm
import com.kelin.app.domain.model.MemoryDayGroup
import com.kelin.app.domain.model.MemoryDetailModel
import com.kelin.app.domain.model.MemoryFilter
import com.kelin.app.domain.model.MemoryListUiState
import com.kelin.app.domain.model.MemoryMutation
import com.kelin.app.domain.model.MemoryMutationError
import com.kelin.app.domain.model.MemoryPage
import com.kelin.app.domain.model.MemoryPublic
import com.kelin.app.domain.model.MemoryStatus
import com.kelin.app.domain.model.MemoryTombstone
import com.kelin.app.domain.model.SessionStoreError
import com.kelin.app.domain.rules.MemoryCacheRules
import com.kelin.app.domain.rules.MemoryHostStateRules
import com.kelin.app.domain.rules.MemoryMutationRules
import com.kelin.app.domain.rules.MemoryPresentationRules
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

/**
 * Memory list / detail / mutations.
 * On success only forwards the server [SessionPatch] via [SessionPatchApplier] (A5-T04).
 */
class MemoryFeatureModel(
    private val session: SessionSnapshotReader,
    private val memoryService: MemoryService? = null,
    private val patchApplier: SessionPatchApplier? = null,
    private val clientIds: MemoryClientIdStore? = null,
    private val accountUserId: UUID? = null,
    isOffline: Boolean = false,
    private val isCurrentSession: () -> Boolean = { true },
) {
    private val changes = MutableStateFlow(0)
    val updates = changes.asStateFlow()
    private fun changed() { changes.update { it + 1 } }

    var isOffline = isOffline
        set(value) { field = value; changed() }

    private var listGeneration = 0
    private val cachedByFilter = mutableMapOf<MemoryFilter, List<MemoryPublic>>()
    private val hiddenIds = mutableSetOf<UUID>()
    private val fallbackIds = mutableMapOf<String, UUID>()
    private data class RequestBasis(val version: Int? = null, val summary: String? = null)
    private val requestBasis = mutableMapOf<String, RequestBasis>()

    val snapshotVersion: Int
        get() = session.snapshotVersion

    val latestMemories: List<MemoryPublic>
        get() = session.snapshot?.latestMemories.orEmpty()

    var filter: MemoryFilter = MemoryFilter.ALL
        private set(value) { field = value; changed() }

    var items: List<MemoryPublic> = emptyList()
        private set(value) { field = value; changed() }

    var tombstones: List<MemoryTombstone> = emptyList()
        private set

    var nextCursor: String? = null
        private set

    var hasMore: Boolean = false
        private set(value) { field = value; changed() }

    var snapshotAt: String? = null
        private set

    var isLoading: Boolean = false
        private set(value) { field = value; changed() }

    var isMutating: Boolean = false
        private set(value) { field = value; changed() }

    var lastListPath: String? = null
        private set

    var selectedMemoryId: UUID? = null
        private set(value) { field = value; changed() }

    var lastDiagnosticLog: String? = null
        private set

    var correctionDraft: String = ""
        set(value) { field = value; changed() }

    var confirm: MemoryConfirm? = null
        set(value) { field = value; changed() }

    var mutationError: MemoryMutationError? = null
        private set(value) { field = value; changed() }

    var lastMutation: MemoryMutation? = null
        private set

    var lastUsedClientId: UUID? = null
        private set

    var loadError: MemoryMutationError? = null
        private set(value) { field = value; changed() }

    var hasLoadedOnce: Boolean = false
        private set

    val spiritName: String
        get() = session.snapshot?.spirit?.name?.trim().orEmpty().ifEmpty { "它" }

    val selectedDetail: MemoryDetailModel?
        get() {
            val id = selectedMemoryId ?: return null
            val memory = findMemory(id) ?: return null
            return MemoryPresentationRules.detail(memory)
        }

    fun groups(
        now: Instant = Instant.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<MemoryDayGroup> =
        MemoryPresentationRules.groups(
            memories = items,
            filter = filter,
            now = now,
            zoneId = zoneId,
        )

    val canClearAll: Boolean
        get() = isCurrentSession() && MemoryMutationRules.canClearAll(isOffline) &&
            (items.isNotEmpty() || visible(latestMemories, MemoryFilter.ALL).isNotEmpty() ||
                cachedByFilter.values.any { visible(it, MemoryFilter.ALL).isNotEmpty() }) &&
            !isMutating

    val isEmpty: Boolean
        get() = MemoryHostStateRules.isEmptyAll(
            filter = filter,
            items = items,
            loadError = loadError,
            isLoading = isLoading,
        )

    val hasNoFilterMatches: Boolean
        get() = MemoryHostStateRules.hasNoFilterMatches(
            filter = filter,
            items = items,
            loadError = loadError,
            isLoading = isLoading,
        )

    val uiState: MemoryListUiState
        get() = MemoryHostStateRules.resolve(
            filter = filter,
            items = items,
            isLoading = isLoading,
            isOffline = isOffline,
            loadError = loadError,
            mutationError = mutationError,
            spiritName = spiritName,
            hasLoadedOnce = hasLoadedOnce,
        )

    fun select(id: UUID) {
        val memory = findMemory(id) ?: return
        selectedMemoryId = id
        correctionDraft = memory.summary
        mutationError = null
        confirm = null
        lastDiagnosticLog = runCatching { KelinLogRedaction.memoryDetailOpened(memory) }.getOrNull()
    }

    fun dismissDetail() {
        val id = selectedMemoryId
        selectedMemoryId = null
        confirm = null
        correctionDraft = ""
        if (id != null) {
            lastDiagnosticLog = KelinLogRedaction.memoryDetailClosed(id)
        }
    }

    suspend fun setFilter(filter: MemoryFilter) {
        if (isMutating || !isCurrentSession()) return
        if (this.filter != filter) {
            this.filter = filter
            dismissDetail()
            items = visible(cachedByFilter[filter] ?: cachedByFilter[MemoryFilter.ALL] ?: latestMemories, filter)
            loadError = null
        }
        reload()
    }

    suspend fun reload() {
        if (isMutating || !isCurrentSession()) return
        listGeneration++
        nextCursor = null
        hasMore = false
        snapshotAt = null
        if (!hasLoadedOnce && items.isEmpty()) items = visible(latestMemories, filter)
        if (isOffline) {
            isLoading = false
            hasLoadedOnce = true
            return
        }
        loadPage(cursor = null)
    }

    suspend fun loadMore() {
        if (!hasMore || isLoading || isMutating || isOffline || !isCurrentSession()) return
        nextCursor?.let { loadPage(it) }
    }

    private suspend fun loadPage(cursor: String?) {
        val generation = ++listGeneration
        val query = filter
        isLoading = true
        try {
            val page = requireService().list(filter = query, cursor = cursor)
            currentCoroutineContext().ensureActive()
            if (generation == listGeneration && isCurrentSession()) {
                replacePage(page, cursor)
                lastListPath = MemoryListQuery.buildPath(filter = query, cursor = cursor)
                loadError = null
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: MemoryMutationError) {
            if (generation == listGeneration && isCurrentSession()) {
                loadError = error
                if (error == MemoryMutationError.InvalidCursor) {
                    nextCursor = null
                    hasMore = false
                }
            }
        } catch (_: Exception) {
            if (generation == listGeneration && isCurrentSession()) loadError = MemoryMutationError.Unknown
        } finally {
            if (generation == listGeneration) {
                hasLoadedOnce = true
                isLoading = false
            }
        }
    }

    suspend fun submitCorrect() {
        val memory = selectedMemory() ?: return
        val summary = try {
            MemoryMutationRules.validateSummary(correctionDraft)
        } catch (_: IllegalArgumentException) {
            mutationError = MemoryMutationError.InvalidInput
            return
        }
        val key = MemoryClientIdStore.correctKey(memory.id)
        val success = runMutation(key, RequestBasis(memory.version, summary)) { clientId ->
            requireService().correct(
                id = memory.id,
                expectedVersion = memory.version,
                summary = summary,
                clientId = clientId,
            )
        }
        if (success) {
            confirm = null
            selectedDetail?.let { correctionDraft = it.memory.summary }
        }
    }

    suspend fun submitSeal() {
        val memory = selectedMemory() ?: return
        val key = MemoryClientIdStore.sealKey(memory.id)
        if (runMutation(key, RequestBasis(memory.version)) { clientId ->
            requireService().seal(
                id = memory.id,
                expectedVersion = memory.version,
                clientId = clientId,
            )
        }) dismissDetail()
    }

    suspend fun submitDelete() {
        val memory = selectedMemory() ?: return
        val key = MemoryClientIdStore.deleteKey(memory.id)
        if (runMutation(key, RequestBasis(memory.version)) { clientId ->
            requireService().delete(
                id = memory.id,
                expectedVersion = memory.version,
                clientId = clientId,
            )
        }) dismissDetail()
    }

    suspend fun submitClearAll() {
        if (!canClearAll) {
            mutationError = MemoryMutationError.OfflineClearBlocked
            return
        }
        if (runMutation(MemoryClientIdStore.CLEAR_KEY, RequestBasis()) { clientId ->
            requireService().clearAll(clientId = clientId)
        }) dismissDetail()
    }

    private suspend fun runMutation(
        key: String,
        basis: RequestBasis,
        work: suspend (UUID) -> MemoryMutation,
    ): Boolean {
        if (isMutating || !isCurrentSession()) return false
        if (isOffline) {
            mutationError = MemoryMutationError.NetworkUnavailable
            return false
        }
        isMutating = true
        mutationError = null
        try {
            val previousBasis = requestBasis.put(key, basis)
            if (previousBasis != null && previousBasis != basis) forgetClientId(key)
            val clientId = resolveClientId(key)
            lastUsedClientId = clientId
            val mutation = work(clientId)
            currentCoroutineContext().ensureActive()
            if (!isCurrentSession()) return false
            val authoritative = withClearFlag(mutation)
            val knownBeforeClear = if (authoritative.patch.clearsAllMemories) {
                (latestMemories + items + cachedByFilter.values.flatten()).map { it.id }
            } else {
                emptyList()
            }
            try {
                patchApplier?.applyAuthoritativePatch(authoritative.patch)
            } catch (_: SessionStoreError.StalePatch) {
                mutationError = MemoryMutationError.Conflict
                return false
            } catch (_: SessionStoreError.MissingSnapshot) {
                mutationError = MemoryMutationError.Conflict
                return false
            }
            lastMutation = authoritative
            listGeneration++
            isLoading = false
            val patch = authoritative.patch
            rememberHidden(patch.memoryTombstones, patch.memoriesUpsert)
            if (authoritative.patch.clearsAllMemories) {
                hiddenIds.addAll(knownBeforeClear)
                items = emptyList()
                cachedByFilter.clear()
                tombstones = emptyList()
                nextCursor = null
                hasMore = false
                snapshotAt = null
            } else {
                items = visible(MemoryCacheRules.applyMutation(items, authoritative), filter)
                for ((cachedFilter, rows) in cachedByFilter.toMap()) {
                    cachedByFilter[cachedFilter] = visible(MemoryCacheRules.applyMutation(rows, authoritative), cachedFilter)
                }
            }
            cachedByFilter[filter] = items
            forgetClientId(key)
            requestBasis.remove(key)
            return true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: MemoryMutationError) {
            mutationError = error
            return false
        } catch (_: Exception) {
            mutationError = MemoryMutationError.Unknown
            return false
        } finally {
            isMutating = false
        }
    }

    private fun withClearFlag(mutation: MemoryMutation): MemoryMutation {
        if (mutation.resourceType != "memory_clear" && !mutation.patch.clearsAllMemories) {
            return mutation
        }
        return mutation.copy(patch = mutation.patch.copy(clearsAllMemories = true))
    }

    private fun resolveClientId(key: String): UUID {
        val store = clientIds
        val account = accountUserId
        if (store != null && account != null) {
            return store.clientId(key = key, accountUserId = account)
        }
        return fallbackIds.getOrPut(key, UUID::randomUUID)
    }

    private fun forgetClientId(key: String) {
        fallbackIds.remove(key)
        val store = clientIds ?: return
        val account = accountUserId ?: return
        store.forget(key = key, accountUserId = account)
    }

    private fun findMemory(id: UUID): MemoryPublic? {
        if (!isCurrentSession() || id in hiddenIds) return null
        return items.firstOrNull { it.id == id }
            ?: latestMemories.firstOrNull { it.id == id && it.status == MemoryStatus.ACTIVE }
    }

    private fun selectedMemory(): MemoryPublic? {
        val id = selectedMemoryId ?: return null
        return findMemory(id)
    }

    private fun replacePage(
        page: MemoryPage,
        cursor: String?,
    ) {
        rememberHidden(page.tombstones, page.items)
        val incoming = visible(page.items, filter)
        val order = (if (cursor == null) incoming else items + incoming).map { it.id }.distinct()
        val newest = MemoryCacheRules.merge(items, incoming, page.tombstones, hiddenIds).associateBy { it.id }
        items = order.mapNotNull(newest::get)
        cachedByFilter[filter] = items
        nextCursor = page.nextCursor?.takeIf { page.hasMore && it != cursor && it.isNotBlank() }
        hasMore = nextCursor != null
        snapshotAt = page.snapshotAt
    }

    private fun rememberHidden(tombstones: List<MemoryTombstone>, rows: List<MemoryPublic>) {
        hiddenIds.addAll(tombstones.map { it.id })
        hiddenIds.addAll(rows.filter { it.status != MemoryStatus.ACTIVE }.map { it.id })
        this.tombstones = (this.tombstones + tombstones).distinctBy { it.id }
    }

    private fun visible(rows: List<MemoryPublic>, filter: MemoryFilter): List<MemoryPublic> =
        rows.filter { it.status == MemoryStatus.ACTIVE && it.id !in hiddenIds &&
            (filter == MemoryFilter.ALL || filter.name == it.type.name) }

    private fun requireService(): MemoryService =
        memoryService ?: error("MemoryService required for paged list / mutations")
}
