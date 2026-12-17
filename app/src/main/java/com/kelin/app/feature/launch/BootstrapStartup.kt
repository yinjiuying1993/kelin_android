package com.kelin.app.feature.launch

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.core.session.BootstrapOpenResult
import com.kelin.app.core.session.BootstrapSession
import com.kelin.app.data.ask.AskService
import com.kelin.app.data.ask.HttpAskService
import com.kelin.app.data.chat.ChatHistoryCache
import com.kelin.app.data.craft.CraftService
import com.kelin.app.data.craft.HttpCraftService
import com.kelin.app.data.audio.AudioSessionCoordinator
import com.kelin.app.data.audio.TtsAudioPlayer
import com.kelin.app.data.audio.VoiceRecorderEngine
import com.kelin.app.data.chat.ChatService
import com.kelin.app.data.chat.MessagesService
import com.kelin.app.data.chat.SpeechService
import com.kelin.app.data.memory.MemoryClientIdStore
import com.kelin.app.data.memory.MemoryService
import com.kelin.app.data.network.KelinApiClient
import com.kelin.app.data.ownspirit.HttpOwnSpiritService
import com.kelin.app.data.ownspirit.OwnSpiritService
import com.kelin.app.data.recall.HttpRecallService
import com.kelin.app.data.recall.RecallClientIdStore
import com.kelin.app.data.recall.RecallService
import com.kelin.app.data.room.HttpRoomSpiritProfileService
import com.kelin.app.data.room.RoomSpiritProfileService
import com.kelin.app.data.settings.HttpSettingsService
import com.kelin.app.data.social.HttpFriendService
import com.kelin.app.data.social.HttpPostcardService
import com.kelin.app.data.social.HttpVisitCardService
import com.kelin.app.data.spiritchat.HttpSpiritChatService
import com.kelin.app.data.spiritchat.OkHttpSpiritChatSocket
import com.kelin.app.data.spiritchat.SpiritChatService
import com.kelin.app.data.spiritchat.SpiritChatSocket
import com.kelin.app.data.v3.V3ClientIdStore
import com.kelin.app.data.wizard.LiveWizardService
import com.kelin.app.data.wizard.WizardPendingStore
import com.kelin.app.data.wizard.WizardService
import com.kelin.app.domain.model.BootstrapSnapshot
import com.kelin.app.domain.model.ChatContext
import com.kelin.app.domain.model.RoomHostUiState
import com.kelin.app.domain.rules.RoomFourPieceBinding
import com.kelin.app.domain.rules.RoomHostStateRules
import com.kelin.app.domain.rules.RoomSceneRules
import com.kelin.app.feature.ask.AskTabScope
import com.kelin.app.feature.chat.ChatFeatureModel
import com.kelin.app.feature.craft.CraftBundle
import com.kelin.app.feature.memory.MemoryFeatureModel
import com.kelin.app.feature.room.RoomHomeController
import com.kelin.app.feature.settings.SettingsController
import com.kelin.app.feature.social.FootprintsController
import com.kelin.app.feature.spiritchat.SpiritChatScope
import com.kelin.app.feature.wizard.WizardJournal
import kotlinx.coroutines.CancellationException
import java.time.Instant
import java.time.ZonedDateTime
import java.util.UUID

internal sealed interface BootstrapDestination {
    data object Loading : BootstrapDestination
    data object NeedsHatch : BootstrapDestination
    data class Room(val state: RoomHostUiState, val owner: RoomNavigationOwner) : BootstrapDestination
    data class Retry(val error: AppError) : BootstrapDestination
}

internal data class RoomChatServices(
    val chat: ChatService,
    val messages: MessagesService,
    val cache: ChatHistoryCache,
    val speech: SpeechService? = null,
    val recorderFactory: ((onInterrupt: () -> Unit) -> VoiceRecorderEngine)? = null,
    val ttsPlayerFactory: ((onInterrupt: () -> Unit) -> TtsAudioPlayer)? = null,
)

internal class BootstrapStartup(private val session: BootstrapSession) {
    val snapshots get() = session.snapshots

    fun craft(owner: RoomNavigationOwner, client: KelinApiClient): CraftService = scoped(owner) { HttpCraftService(client, it) }

    fun craftBundle(owner: RoomNavigationOwner, client: KelinApiClient): CraftBundle {
        val reader = session.scopedSnapshot(owner.accountId, owner.spiritId)
        return CraftBundle(
            session = reader,
            service = HttpCraftService(client) { reader.snapshot?.spirit != null },
            clientIds = V3ClientIdStore(),
            accountUserId = owner.accountId,
        )
    }

    fun ask(owner: RoomNavigationOwner, client: KelinApiClient): AskService = scoped(owner) { HttpAskService(client, it) }

    fun askScope(
        owner: RoomNavigationOwner,
        client: KelinApiClient,
        clientIds: V3ClientIdStore = V3ClientIdStore(),
    ): AskTabScope {
        val reader = session.scopedSnapshot(owner.accountId, owner.spiritId)
        return AskTabScope(
            session = reader,
            service = HttpAskService(client) { reader.snapshot?.spirit != null },
            clientIds = clientIds,
            accountUserId = owner.accountId,
        )
    }

    fun spiritChat(owner: RoomNavigationOwner, client: KelinApiClient): SpiritChatService =
        scoped(owner) { HttpSpiritChatService(client, it) }

    fun spiritChatSocket(owner: RoomNavigationOwner, client: KelinApiClient): SpiritChatSocket =
        scoped(owner) { OkHttpSpiritChatSocket(client.spiritChatStreamTransport(), it) }

    fun spiritChatScope(owner: RoomNavigationOwner, client: KelinApiClient): SpiritChatScope {
        val reader = session.scopedSnapshot(owner.accountId, owner.spiritId)
        val isCurrent = { reader.snapshot?.spirit != null }
        return SpiritChatScope(
            session = reader,
            service = HttpSpiritChatService(client, isCurrent),
            socket = OkHttpSpiritChatSocket(client.spiritChatStreamTransport(), isCurrent),
        )
    }

    private fun <T> scoped(owner: RoomNavigationOwner, make: (() -> Boolean) -> T): T {
        val reader = session.scopedSnapshot(owner.accountId, owner.spiritId)
        return make { reader.snapshot?.spirit != null }
    }

    fun wizard(owner: RoomNavigationOwner, client: KelinApiClient): WizardService {
        val reader = session.scopedSnapshot(owner.accountId, owner.spiritId)
        return LiveWizardService(client) { reader.snapshot?.spirit != null }
    }

    fun wizardJournal(owner: RoomNavigationOwner, store: WizardPendingStore): WizardJournal {
        val reader = session.scopedSnapshot(owner.accountId, owner.spiritId)
        return WizardJournal(store, owner.accountId, owner.spiritId) { reader.snapshot?.spirit != null }
    }

    fun recall(owner: RoomNavigationOwner, client: KelinApiClient): RecallService =
        scoped(owner) { HttpRecallService(client, it) }

    fun spiritProfile(owner: RoomNavigationOwner, client: KelinApiClient): RoomSpiritProfileService =
        scoped(owner) { HttpRoomSpiritProfileService(client, it) }

    fun ownSpiritService(owner: RoomNavigationOwner, client: KelinApiClient): OwnSpiritService =
        scoped(owner) { HttpOwnSpiritService(client, it) }

    fun roomHomeController(
        owner: RoomNavigationOwner,
        client: KelinApiClient,
        onBootstrapRefresh: () -> Unit,
        recallClientIds: RecallClientIdStore = RecallClientIdStore(),
    ): RoomHomeController {
        val reader = session.scopedSnapshot(owner.accountId, owner.spiritId)
        val isCurrent = { reader.snapshot?.spirit != null }
        return RoomHomeController(
            session = reader,
            patchApplier = session.scopedPatchApplier(owner.accountId, owner.spiritId),
            recallService = HttpRecallService(client, isCurrent),
            spiritProfileService = HttpRoomSpiritProfileService(client, isCurrent),
            recallClientIds = recallClientIds,
            accountUserId = owner.accountId,
            onBootstrapRefresh = onBootstrapRefresh,
        )
    }

    fun footprintsController(
        owner: RoomNavigationOwner,
        client: KelinApiClient,
    ): FootprintsController {
        val reader = session.scopedSnapshot(owner.accountId, owner.spiritId)
        val isCurrent = { reader.snapshot?.spirit != null }
        val visitCards = HttpVisitCardService(client, isCurrent)
        val friends = HttpFriendService(client, isCurrent)
        val postcards = HttpPostcardService(client, isCurrent)
        return FootprintsController(
            session = reader,
            patchApplier = session.scopedPatchApplier(owner.accountId, owner.spiritId),
            visitCardService = visitCards,
            outgoingCardService = visitCards,
            mediaUploadService = visitCards,
            postcardService = postcards,
            friendService = friends,
            friendDeleteService = friends,
            accountUserId = owner.accountId,
        )
    }

    fun settingsController(
        owner: RoomNavigationOwner,
        client: KelinApiClient,
        onBootstrapRefresh: () -> Unit,
    ): SettingsController {
        val reader = session.scopedSnapshot(owner.accountId, owner.spiritId)
        val isCurrent = { reader.snapshot?.spirit != null }
        return SettingsController(
            session = reader,
            settingsService = HttpSettingsService(client, isCurrent),
            friendService = HttpFriendService(client, isCurrent),
            onBootstrapRefresh = onBootstrapRefresh,
        )
    }

    fun memories(owner: RoomNavigationOwner, service: MemoryService): MemoryFeatureModel {
        val reader = session.scopedSnapshot(owner.accountId, owner.spiritId)
        return MemoryFeatureModel(
            session = reader,
            memoryService = service,
            patchApplier = session.scopedPatchApplier(owner.accountId, owner.spiritId),
            clientIds = MemoryClientIdStore(),
            accountUserId = owner.accountId,
            isCurrentSession = { reader.snapshot != null },
        )
    }

    fun chat(owner: RoomNavigationOwner, services: RoomChatServices): ChatFeatureModel {
        val reader = session.scopedSnapshot(owner.accountId, owner.spiritId)
        val audio = AudioSessionCoordinator()
        return ChatFeatureModel(
            session = reader,
            patchApplier = session.scopedPatchApplier(owner.accountId, owner.spiritId),
            chatService = services.chat,
            messagesService = services.messages,
            historyCache = services.cache,
            accountUserId = owner.accountId,
            audio = audio,
            makeContext = {
                val local = ZonedDateTime.now()
                ChatContext(local.zone.id, local.hour, "unknown")
            },
            now = { Instant.now().toString() },
            speechService = services.speech,
            recorder = services.recorderFactory?.invoke { audio.interrupt() },
            ttsPlayer = services.ttsPlayerFactory?.invoke { audio.interrupt() },
        )
    }

    fun projectRoom(destination: BootstrapDestination.Room, snapshot: BootstrapSnapshot?): BootstrapDestination.Room? {
        // Prefer the Compose-collected snapshot, but fall back to the live SessionStore value.
        // First-frame open can set destination=Room before collectAsState has flushed, which
        // previously projected null ("房间还没准备好") until a manual retry.
        val authoritative = listOfNotNull(snapshot, snapshots.value).firstOrNull { candidate ->
            session.activeAccountUserId == destination.owner.accountId &&
                candidate.spirit?.id == destination.owner.spiritId
        } ?: return null
        val state = destination.state
        val failure = when (state) {
            is RoomHostUiState.Offline -> AppError.NetworkUnavailable
            is RoomHostUiState.Error -> AppError.Unknown("")
            else -> null
        }
        return room(
            destination.owner.accountId,
            authoritative,
            (state as? RoomHostUiState.Ready)?.isRefreshing == true,
            failure,
        )
    }

    suspend fun open(
        accountId: UUID,
        onCached: (BootstrapDestination.Room) -> Unit = {},
    ): BootstrapDestination = try {
        when (val result = session.open(accountId) { cached ->
            room(accountId, cached, isRefreshing = true)?.let(onCached)
        }) {
            is BootstrapOpenResult.Fresh ->
                room(accountId, result.snapshot) ?: BootstrapDestination.NeedsHatch
            is BootstrapOpenResult.CachedFallback -> {
                val error = result.cause.toAppError()
                room(accountId, result.snapshot, failure = error) ?: BootstrapDestination.Retry(error)
            }
        }
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        BootstrapDestination.Retry(error.toAppError())
    }

    private fun room(
        accountId: UUID,
        snapshot: BootstrapSnapshot,
        isRefreshing: Boolean = false,
        failure: AppError? = null,
    ): BootstrapDestination.Room? {
        val spirit = snapshot.spirit ?: return null
        val offline = failure == AppError.NetworkUnavailable || failure == AppError.TimedOut
        return BootstrapDestination.Room(
            RoomHostStateRules.resolve(
                snapshot = snapshot,
                scene = RoomSceneRules.makeScene(spirit, snapshot.room, isOffline = offline),
                fourPiece = RoomFourPieceBinding.fromSnapshot(snapshot),
                isLoading = isRefreshing,
                isOffline = offline,
                hasError = failure != null && !offline,
            ),
            owner = RoomNavigationOwner(accountId, spirit.id),
        )
    }

    private fun Throwable.toAppError(): AppError =
        (this as? ApiRequestException)?.error ?: AppError.Unknown("")
}
