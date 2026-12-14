package com.kelin.app.feature.launch

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kelin.app.core.error.AppError
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.data.memory.MemoryService
import com.kelin.app.data.network.KelinApiClient
import com.kelin.app.data.recall.RecallClientIdStore
import com.kelin.app.data.wizard.WizardPendingStore
import com.kelin.app.domain.model.RoomHostUiState
import com.kelin.app.feature.room.RoomHostScreen
import java.util.UUID

@Composable
internal fun BootstrapStartupScreen(
    startup: BootstrapStartup,
    accountId: UUID,
    hatch: HatchFlow? = null,
    refreshKey: Int = 0,
    chat: RoomChatServices? = null,
    memories: MemoryService? = null,
    wizardClient: KelinApiClient? = null,
    craftClient: KelinApiClient? = null,
    wizardPending: WizardPendingStore? = null,
    askClient: KelinApiClient? = null,
    spiritChatClient: KelinApiClient? = null,
    roomClient: KelinApiClient? = null,
) {
    val snapshot by startup.snapshots.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    var attempt by remember(startup, accountId) { mutableIntStateOf(0) }
    var foregroundTick by remember(startup, accountId) { mutableIntStateOf(0) }
    var destination by remember(startup, accountId) {
        mutableStateOf<BootstrapDestination>(BootstrapDestination.Loading)
    }
    val recallClientIds = remember(accountId) { RecallClientIdStore() }

    val chatFactory = remember(startup, chat) {
        chat?.let { services -> { owner: RoomNavigationOwner -> startup.chat(owner, services) } }
    }
    val memoryFactory = remember(startup, memories) {
        memories?.let { service -> { owner: RoomNavigationOwner -> startup.memories(owner, service) } }
    }
    val wizardFactory = remember(startup, wizardClient) {
        wizardClient?.let { client -> { owner: RoomNavigationOwner -> startup.wizard(owner, client) } }
    }
    val craftFactory = remember(startup, craftClient) {
        craftClient?.let { client -> { owner: RoomNavigationOwner -> startup.craftBundle(owner, client) } }
    }
    val wizardJournalFactory = remember(startup, wizardPending) {
        wizardPending?.let { store -> { owner: RoomNavigationOwner -> startup.wizardJournal(owner, store) } }
    }
    val askFactory = remember(startup, askClient) {
        askClient?.let { client -> { owner: RoomNavigationOwner -> startup.askScope(owner, client) } }
    }
    val spiritChatFactory = remember(startup, spiritChatClient) {
        spiritChatClient?.let { client -> { owner: RoomNavigationOwner -> startup.spiritChatScope(owner, client) } }
    }
    val roomHomeControllerFactory = remember(startup, roomClient, recallClientIds) {
        roomClient?.let { client ->
            { owner: RoomNavigationOwner ->
                startup.roomHomeController(
                    owner = owner,
                    client = client,
                    onBootstrapRefresh = { attempt += 1 },
                    recallClientIds = recallClientIds,
                )
            }
        }
    }
    val footprintsControllerFactory = remember(startup, roomClient) {
        roomClient?.let { client ->
            { owner: RoomNavigationOwner -> startup.footprintsController(owner, client) }
        }
    }
    val settingsControllerFactory = remember(startup, roomClient) {
        roomClient?.let { client ->
            { owner: RoomNavigationOwner ->
                startup.settingsController(owner, client, onBootstrapRefresh = { attempt += 1 })
            }
        }
    }
    val ownSpiritServiceFactory = remember(startup, roomClient) {
        roomClient?.let { client ->
            { owner: RoomNavigationOwner -> startup.ownSpiritService(owner, client) }
        }
    }

    // Foreground bootstrap refresh (interval = 0) matching iOS `scenePhase == .active`.
    DisposableEffect(lifecycleOwner, startup, accountId) {
        var hasSeenFirstResume = false
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (hasSeenFirstResume) {
                    val current = destination
                    if (current is BootstrapDestination.Room ||
                        (current is BootstrapDestination.Retry && current.error == AppError.NetworkUnavailable)
                    ) {
                        foregroundTick += 1
                    }
                } else {
                    hasSeenFirstResume = true
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(startup, accountId, attempt, refreshKey, foregroundTick) {
        if (destination !is BootstrapDestination.Room) destination = BootstrapDestination.Loading
        val next = startup.open(accountId) { destination = it }
        if (next == BootstrapDestination.NeedsHatch) hatch?.allowStartAfterFreshEmpty(accountId)
        destination = next
        if (next is BootstrapDestination.Room && next.isConfirmedRoom()) hatch?.clearAfterFreshRoom(accountId)
    }

    when (val state = destination) {
        BootstrapDestination.Loading -> RoomHostScreen(RoomHostUiState.Loading)
        BootstrapDestination.NeedsHatch -> if (hatch == null) {
            StartupMessage(title = "还没有精灵", message = "孵化入口尚未接入。", action = null)
        } else {
            key(startup, hatch, accountId) {
                HatchScreen(
                    flow = hatch,
                    accountId = accountId,
                    refresh = { startup.open(accountId) },
                    onEnterRoom = { destination = it },
                )
            }
        }
        is BootstrapDestination.Room -> {
            val projected = startup.projectRoom(state, snapshot)
            if (projected == null) {
                StartupMessage(
                    title = "房间还没准备好",
                    message = "相处，会在身上留下痕迹。",
                    action = "重新同步" to { attempt += 1 },
                )
            } else {
                RoomNavigationShell(
                    accountId = accountId,
                    room = projected,
                    onRetry = { attempt += 1 },
                    snapshot = snapshot,
                    chatFactory = chatFactory,
                    memoryFactory = memoryFactory,
                    wizardFactory = wizardFactory,
                    craftFactory = craftFactory,
                    wizardJournalFactory = wizardJournalFactory,
                    askFactory = askFactory,
                    spiritChatFactory = spiritChatFactory,
                    roomHomeControllerFactory = roomHomeControllerFactory,
                    footprintsControllerFactory = footprintsControllerFactory,
                    settingsControllerFactory = settingsControllerFactory,
                    ownSpiritServiceFactory = ownSpiritServiceFactory,
                )
            }
        }
        is BootstrapDestination.Retry -> {
            val copy = ErrorCopy.app(state.error)
            StartupMessage(copy.title, copy.message, (copy.recoveryActionTitle ?: "再试一次") to { attempt += 1 })
        }
    }
}

@Composable
private fun StartupMessage(title: String, message: String, action: Pair<String, () -> Unit>?) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Text(message)
        if (action != null) Button(onClick = action.second) { Text(action.first) }
    }
}
