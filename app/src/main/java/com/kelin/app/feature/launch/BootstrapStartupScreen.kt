package com.kelin.app.feature.launch

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.data.memory.MemoryService
import com.kelin.app.data.network.KelinApiClient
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
) {
    val snapshot by startup.snapshots.collectAsState()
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
    var attempt by remember(startup, accountId) { mutableIntStateOf(0) }
    var destination by remember(startup, accountId) {
        mutableStateOf<BootstrapDestination>(BootstrapDestination.Loading)
    }

    LaunchedEffect(startup, accountId, attempt, refreshKey) {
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
                RoomHostScreen(RoomHostUiState.Loading)
            } else {
                RoomNavigationShell(
                    accountId, projected, onRetry = { attempt += 1 }, chatFactory = chatFactory,
                    memoryFactory = memoryFactory, wizardFactory = wizardFactory,
                    craftFactory = craftFactory,
                    wizardJournalFactory = wizardJournalFactory,
                    askFactory = askFactory,
                    spiritChatFactory = spiritChatFactory,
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
