package com.kelin.app.feature.launch

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.kelin.app.data.wizard.WizardService
import com.kelin.app.domain.model.RoomDockAction
import com.kelin.app.domain.model.RoomHostUiState
import com.kelin.app.domain.rules.RoomPresenceRules
import com.kelin.app.feature.ask.AskHostScreen
import com.kelin.app.feature.ask.AskTabScope
import com.kelin.app.feature.chat.ChatFeatureModel
import com.kelin.app.feature.chat.RoomChatScreen
import com.kelin.app.feature.craft.CraftBundle
import com.kelin.app.feature.craft.CraftHostScreen
import com.kelin.app.feature.memory.MemoryFeatureModel
import com.kelin.app.feature.memory.MemoryScreen
import com.kelin.app.feature.room.RoomHostScreen
import com.kelin.app.feature.room.roomDockActionAvailable
import com.kelin.app.feature.room.roomPrimaryAction
import com.kelin.app.feature.spiritchat.SpiritChatHostScreen
import com.kelin.app.feature.spiritchat.SpiritChatScope
import com.kelin.app.feature.wizard.WizardHostScreen
import com.kelin.app.feature.wizard.WizardJournal
import java.util.UUID

@Composable
internal fun RoomNavigationShell(
    accountId: UUID,
    room: BootstrapDestination.Room,
    onRetry: () -> Unit,
    chatFactory: ((RoomNavigationOwner) -> ChatFeatureModel)? = null,
    memoryFactory: ((RoomNavigationOwner) -> MemoryFeatureModel)? = null,
    wizardFactory: ((RoomNavigationOwner) -> WizardService)? = null,
    craftFactory: ((RoomNavigationOwner) -> CraftBundle)? = null,
    wizardJournalFactory: ((RoomNavigationOwner) -> WizardJournal)? = null,
    askFactory: ((RoomNavigationOwner) -> AskTabScope)? = null,
    spiritChatFactory: ((RoomNavigationOwner) -> SpiritChatScope)? = null,
) {
    val owner = room.navigationOwner(accountId)
    if (owner == null) {
        RoomHostScreen(RoomHostUiState.Loading)
        return
    }

    // Drop the whole composition, including child page state, when the account or spirit changes.
    key(owner) {
        ScopedRoomNavigation(
            owner, room.state, onRetry, chatFactory, memoryFactory, wizardFactory, craftFactory, wizardJournalFactory, askFactory, spiritChatFactory,
        )
    }
}

@Composable
private fun ScopedRoomNavigation(
    owner: RoomNavigationOwner,
    roomState: RoomHostUiState,
    onRetry: () -> Unit,
    chatFactory: ((RoomNavigationOwner) -> ChatFeatureModel)?,
    memoryFactory: ((RoomNavigationOwner) -> MemoryFeatureModel)?,
    wizardFactory: ((RoomNavigationOwner) -> WizardService)?,
    craftFactory: ((RoomNavigationOwner) -> CraftBundle)?,
    wizardJournalFactory: ((RoomNavigationOwner) -> WizardJournal)?,
    askFactory: ((RoomNavigationOwner) -> AskTabScope)?,
    spiritChatFactory: ((RoomNavigationOwner) -> SpiritChatScope)?,
) {
    var navigation by remember { mutableStateOf(RoomNavigation(owner)) }
    val chat = remember(chatFactory) { chatFactory?.invoke(owner) }
    val memories = remember(memoryFactory) { memoryFactory?.invoke(owner) }
    val wizard = remember(wizardFactory) { wizardFactory?.invoke(owner) }
    val craft = remember(craftFactory) { craftFactory?.invoke(owner) }
    val wizardJournal = remember(wizardJournalFactory) { wizardJournalFactory?.invoke(owner) }
    val ask = remember(askFactory) { askFactory?.invoke(owner) }
    val spiritChat = remember(spiritChatFactory) { spiritChatFactory?.invoke(owner) }
    val scope = rememberCoroutineScope()
    BackHandler(enabled = navigation.canGoBack) { navigation = navigation.back() }

    Scaffold(
        bottomBar = {
            NavigationBar {
                RoomTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = navigation.selected == tab,
                        onClick = { navigation = navigation.select(tab) },
                        icon = { Text(tab.marker, modifier = Modifier.clearAndSetSemantics {}) },
                        label = { Text(tab.title) },
                        modifier = Modifier.testTag("room_tab_${tab.name}"),
                    )
                }
            }
        },
    ) { insets ->
        val content = Modifier.padding(insets)
        when (val route = navigation.current) {
            RoomRoute.Memories -> {
                if (memories != null) {
                    MemoryScreen(
                        memories, roomState, scope,
                        onBack = { navigation = navigation.back() },
                        onTalk = chat?.let { { navigation = navigation.open(RoomRoute.Dock(RoomDockAction.CHAT)) } },
                        onReconnect = onRetry,
                        modifier = content,
                    )
                } else {
                    UnavailablePage("记忆", "记忆服务暂未接入。", content, "返回房间" to { navigation = navigation.back() })
                }
            }
            is RoomRoute.Dock -> {
                if (chat != null && roomDockActionAvailable(route.action, hasChat = true)) {
                    RoomChatScreen(
                        model = chat,
                        historyOnly = route.action == RoomDockAction.HISTORY,
                        roomState = roomState,
                        scope = scope,
                        onBack = { navigation = navigation.back() },
                        onOpenHistory = { navigation = navigation.open(RoomRoute.Dock(RoomDockAction.HISTORY)) },
                        onReconnect = onRetry,
                        modifier = content,
                    )
                } else {
                    UnavailablePage(
                        title = RoomPresenceRules.dockActionTitle(route.action),
                        message = "此功能尚未接入，暂不可用。",
                        modifier = content,
                        action = "返回房间" to { navigation = navigation.back() },
                    )
                }
            }
            is RoomRoute.ServiceStatus -> UnavailablePage(
                title = "${route.tab.title}接入状态",
                message = "服务尚未接入，当前无法读取或提交内容。",
                modifier = content,
                action = "返回${route.tab.title}" to { navigation = navigation.back() },
            )
            is RoomRoute.SpiritChat -> {
                if (spiritChat != null) {
                    SpiritChatHostScreen(
                        scope = spiritChat,
                        isOffline = roomState !is RoomHostUiState.Ready,
                        initialPeerSpiritId = route.peerSpiritId,
                        initialPeerName = route.peerName,
                        onBack = { navigation = navigation.back() },
                        onSpiritMissing = onRetry,
                        modifier = content,
                    )
                } else {
                    UnavailablePage(
                        title = "精灵私聊暂不可用",
                        message = "精灵私聊服务尚未接入。",
                        modifier = content,
                        action = "返回问艺" to { navigation = navigation.back() },
                    )
                }
            }
            null -> when (val tab = navigation.selected) {
                RoomTab.ROOM -> Column(content.fillMaxSize()) {
                    val dockAvailable = roomPrimaryAction(roomState)?.let {
                        roomDockActionAvailable(it, hasChat = chat != null)
                    } == true
                    if (memories != null) {
                        TextButton(onClick = { navigation = navigation.open(RoomRoute.Memories) }) { Text("记忆") }
                    }
                    RoomHostScreen(
                        uiState = roomState,
                        modifier = Modifier.weight(1f),
                        onRetry = onRetry,
                        onPrimaryAction = if (dockAvailable) {
                            { action -> navigation = navigation.open(RoomRoute.Dock(action)) }
                        } else null,
                    )
                }
                RoomTab.CRAFT -> when {
                    craft == null -> UnavailablePage(
                        "传艺暂不可用", "传艺服务尚未接入。", content,
                        "查看接入状态" to { navigation = navigation.open(RoomRoute.ServiceStatus(tab)) },
                    )
                    else -> CraftHostScreen(bundle = craft, roomState = roomState, modifier = content)
                }
                RoomTab.ASK -> when {
                    ask == null -> UnavailablePage(
                        "问艺暂不可用", "问艺服务尚未接入。", content,
                        "查看接入状态" to { navigation = navigation.open(RoomRoute.ServiceStatus(tab)) },
                    )
                    roomState is RoomHostUiState.Ready && roomState.isRefreshing ->
                        RoomHostScreen(RoomHostUiState.Loading, modifier = content)
                    else -> AskHostScreen(
                        scope = ask,
                        isOffline = roomState !is RoomHostUiState.Ready,
                        onSpiritMissing = onRetry,
                        onOpenSpiritChat = if (spiritChat != null) {
                            { peerId, peerName ->
                                navigation = navigation.open(
                                    RoomRoute.SpiritChat(peerSpiritId = peerId, peerName = peerName),
                                )
                            }
                        } else null,
                        modifier = content,
                    )
                }
                RoomTab.WIZARD -> when {
                    wizard == null -> UnavailablePage(
                        "巫师暂不可用", "巫师服务尚未接入。", content,
                        "查看接入状态" to { navigation = navigation.open(RoomRoute.ServiceStatus(tab)) },
                    )
                    roomState !is RoomHostUiState.Ready -> UnavailablePage(
                        "巫师暂不可用", "重新连接后可继续。", content, "重新连接" to onRetry,
                    )
                    roomState.isRefreshing -> RoomHostScreen(RoomHostUiState.Loading, modifier = content)
                    else -> WizardHostScreen(
                        hasSpirit = true, service = wizard, onSpiritMissing = onRetry, modifier = content,
                        journal = wizardJournal,
                    )
                }
                else -> UnavailablePage(
                    title = "${tab.title}暂不可用",
                    message = "还没有接入服务。",
                    modifier = content,
                    action = "查看接入状态" to { navigation = navigation.open(RoomRoute.ServiceStatus(tab)) },
                )
            }
        }
    }
}

@Composable
private fun UnavailablePage(
    title: String,
    message: String,
    modifier: Modifier,
    action: Pair<String, () -> Unit>,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Text(message)
        TextButton(onClick = action.second) { Text(action.first) }
    }
}
