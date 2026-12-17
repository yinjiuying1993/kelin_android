package com.kelin.app.feature.launch

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.kelin.app.data.ownspirit.OwnSpiritService
import com.kelin.app.data.wizard.WizardService
import com.kelin.app.domain.model.BootstrapSnapshot
import com.kelin.app.domain.model.RoomDockAction
import com.kelin.app.domain.model.RoomHostUiState
import com.kelin.app.domain.model.RoomUserIntent
import com.kelin.app.domain.rules.RoomMoreMenuRules
import com.kelin.app.domain.rules.RoomPresenceRules
import com.kelin.app.domain.rules.V3GateSurface
import com.kelin.app.domain.rules.V3SpiritGateRules
import com.kelin.app.feature.ask.AskHostScreen
import com.kelin.app.feature.ask.AskTabScope
import com.kelin.app.feature.chat.ChatFeatureModel
import com.kelin.app.feature.chat.RoomChatScreen
import com.kelin.app.feature.craft.CraftBundle
import com.kelin.app.feature.craft.CraftHostScreen
import com.kelin.app.feature.memory.MemoryFeatureModel
import com.kelin.app.feature.memory.MemoryScreen
import com.kelin.app.feature.ownspirit.OwnSpiritController
import com.kelin.app.feature.ownspirit.OwnSpiritScreen
import com.kelin.app.feature.room.RoomDockChrome
import com.kelin.app.feature.room.RoomDockView
import com.kelin.app.feature.room.RoomHomeController
import com.kelin.app.feature.room.RoomHostScreen
import com.kelin.app.feature.room.V3SpiritRequiredView
import com.kelin.app.feature.room.roomDockActionAvailable
import com.kelin.app.feature.room.roomPrimaryAction
import com.kelin.app.feature.settings.SettingsController
import com.kelin.app.feature.settings.SettingsScreen
import com.kelin.app.feature.social.FootprintsController
import com.kelin.app.feature.social.FootprintsScreen
import com.kelin.app.feature.spiritchat.SpiritChatHostScreen
import com.kelin.app.feature.spiritchat.SpiritChatScope
import com.kelin.app.feature.wizard.WizardHostScreen
import com.kelin.app.feature.wizard.WizardHub
import com.kelin.app.feature.wizard.WizardHubScreen
import com.kelin.app.feature.wizard.WizardJournal
import com.kelin.app.ui.kelinDismissKeyboardOnTap
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinSpacing
import kotlinx.coroutines.launch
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
    snapshot: BootstrapSnapshot? = null,
    roomHomeControllerFactory: ((RoomNavigationOwner) -> RoomHomeController)? = null,
    footprintsControllerFactory: ((RoomNavigationOwner) -> FootprintsController)? = null,
    settingsControllerFactory: ((RoomNavigationOwner) -> SettingsController)? = null,
    ownSpiritServiceFactory: ((RoomNavigationOwner) -> OwnSpiritService)? = null,
) {
    val owner = room.navigationOwner(accountId)
    if (owner == null) {
        RoomHostScreen(RoomHostUiState.Loading)
        return
    }

    // Drop the whole composition, including child page state, when the account or spirit changes.
    key(owner) {
        ScopedRoomNavigation(
            owner = owner,
            roomState = room.state,
            snapshot = snapshot,
            onRetry = onRetry,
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

@Composable
private fun ScopedRoomNavigation(
    owner: RoomNavigationOwner,
    roomState: RoomHostUiState,
    snapshot: BootstrapSnapshot?,
    onRetry: () -> Unit,
    chatFactory: ((RoomNavigationOwner) -> ChatFeatureModel)?,
    memoryFactory: ((RoomNavigationOwner) -> MemoryFeatureModel)?,
    wizardFactory: ((RoomNavigationOwner) -> WizardService)?,
    craftFactory: ((RoomNavigationOwner) -> CraftBundle)?,
    wizardJournalFactory: ((RoomNavigationOwner) -> WizardJournal)?,
    askFactory: ((RoomNavigationOwner) -> AskTabScope)?,
    spiritChatFactory: ((RoomNavigationOwner) -> SpiritChatScope)?,
    roomHomeControllerFactory: ((RoomNavigationOwner) -> RoomHomeController)?,
    footprintsControllerFactory: ((RoomNavigationOwner) -> FootprintsController)?,
    settingsControllerFactory: ((RoomNavigationOwner) -> SettingsController)?,
    ownSpiritServiceFactory: ((RoomNavigationOwner) -> OwnSpiritService)?,
) {
    var navigation by remember { mutableStateOf(RoomNavigation(owner)) }
    var showLostRecallDialog by remember { mutableStateOf(false) }

    val chat = remember(chatFactory) { chatFactory?.invoke(owner) }
    val memories = remember(memoryFactory) { memoryFactory?.invoke(owner) }
    val wizard = remember(wizardFactory) { wizardFactory?.invoke(owner) }
    val craft = remember(craftFactory) { craftFactory?.invoke(owner) }
    val wizardJournal = remember(wizardJournalFactory) { wizardJournalFactory?.invoke(owner) }
    val ask = remember(askFactory) { askFactory?.invoke(owner) }
    val spiritChat = remember(spiritChatFactory) { spiritChatFactory?.invoke(owner) }
    val roomController = remember(roomHomeControllerFactory) { roomHomeControllerFactory?.invoke(owner) }
    val footprintsController = remember(footprintsControllerFactory) { footprintsControllerFactory?.invoke(owner) }
    val settingsController = remember(settingsControllerFactory) { settingsControllerFactory?.invoke(owner) }
    val ownSpiritService = remember(ownSpiritServiceFactory) { ownSpiritServiceFactory?.invoke(owner) }
    val scope = rememberCoroutineScope()

    val isOffline = roomState is RoomHostUiState.Offline || (roomState is RoomHostUiState.Ready && roomState.scene.isOffline)
    val primaryAction = roomPrimaryAction(roomState) ?: RoomDockAction.CHAT
    val hasSpirit = snapshot?.let { V3SpiritGateRules.hasSpirit(it) } ?: true
    val activeScene = when (roomState) {
        is RoomHostUiState.Ready -> roomState.scene
        is RoomHostUiState.Offline -> roomState.scene
        is RoomHostUiState.Error -> roomState.retainedScene
        else -> null
    }
    val overlayState by roomController?.state?.collectAsState()
        ?: remember { mutableStateOf(com.kelin.app.feature.room.RoomHomeUiOverlayState()) }

    // Clear V3 tab stacks immediately if spirit is lost from snapshot.
    LaunchedEffect(hasSpirit) {
        if (!hasSpirit) {
            navigation = navigation.clearV3TabsOnSpiritLoss()
        }
    }

    // Sync recall visibility and clear stale messages when presence/version updates.
    LaunchedEffect(activeScene?.primaryState, snapshot?.spirit?.version) {
        roomController?.syncWithSnapshot(activeScene?.primaryState)
    }

    // Refresh `/spirits/me` on enter and whenever returning to Room root from sub-routes.
    val isAtRoomRoot = navigation.selected == RoomTab.ROOM && navigation.currentFor(RoomTab.ROOM) == null
    LaunchedEffect(roomController, isAtRoomRoot, isOffline) {
        if (isAtRoomRoot && !isOffline) {
            roomController?.reloadOwnSpiritChrome(isOffline = false)
        }
    }

    BackHandler(enabled = navigation.canGoBack) { navigation = navigation.back() }

    val handlePrimaryDockSlot: () -> Unit = {
        if (navigation.selected != RoomTab.ROOM) {
            navigation = navigation.select(RoomTab.ROOM)
        } else {
            when (primaryAction) {
                RoomDockAction.HISTORY -> navigation = navigation.open(RoomRoute.Memories)
                RoomDockAction.CHAT -> navigation = navigation.open(RoomRoute.Dock(RoomDockAction.CHAT))
                RoomDockAction.SOCIAL -> navigation = navigation.open(RoomRoute.Social)
                RoomDockAction.RECALL -> showLostRecallDialog = true
            }
        }
    }

    val moreMenuModel = remember(snapshot, overlayState) {
        roomController?.moreMenuModel() ?: snapshot?.spirit?.let { spirit ->
            RoomMoreMenuRules.make(spirit = spirit, latestMemories = snapshot.latestMemories)
        }
    }

    var craftAtRoot by remember { mutableStateOf(true) }
    var askAtRoot by remember { mutableStateOf(true) }
    var wizardAtRoot by remember { mutableStateOf(true) }

    // Keep-alive 4-tab container matching iOS `RootView.readyContent` ZStack.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(KelinColor.backgroundBase)
            .statusBarsPadding()
            .navigationBarsPadding()
            .kelinDismissKeyboardOnTap(),
    ) {
        // Tab 1: ROOM
        KeepAliveTabLayer(visible = navigation.selected == RoomTab.ROOM) {
            when (val route = navigation.currentFor(RoomTab.ROOM)) {
                RoomRoute.Memories -> {
                    if (memories != null) {
                        MemoryScreen(
                            memories,
                            roomState,
                            scope,
                            onBack = { navigation = navigation.back() },
                            onTalk = chat?.let { { navigation = navigation.open(RoomRoute.Dock(RoomDockAction.CHAT)) } },
                            onReconnect = onRetry,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        UnavailablePage("记忆", "记忆服务暂未接入。", Modifier.fillMaxSize(), "返回房间" to { navigation = navigation.back() })
                    }
                }
                RoomRoute.Messages -> {
                    if (spiritChat != null) {
                        SpiritChatHostScreen(
                            scope = spiritChat,
                            isOffline = roomState !is RoomHostUiState.Ready,
                            askScope = ask,
                            onBack = { navigation = navigation.back() },
                            onSpiritMissing = onRetry,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        UnavailablePage("消息", "精灵私聊服务暂未接入。", Modifier.fillMaxSize(), "返回房间" to { navigation = navigation.back() })
                    }
                }
                RoomRoute.OwnSpirit -> {
                    val spirit = snapshot?.spirit
                    if (spirit != null) {
                        val ownSpiritController = remember(spirit.id, ownSpiritService) {
                            OwnSpiritController(
                                initialSpirit = spirit,
                                service = ownSpiritService,
                                onProfileSaved = { profile ->
                                    roomController?.applyOwnSpiritProfile(
                                        displayName = profile.displayName,
                                        avatarUrl = profile.avatarUrl,
                                    )
                                },
                            )
                        }
                        OwnSpiritScreen(
                            controller = ownSpiritController,
                            isOffline = isOffline,
                            onBack = { navigation = navigation.back() },
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        UnavailablePage("精灵", "还没有精灵住进房间。", Modifier.fillMaxSize(), "返回房间" to { navigation = navigation.back() })
                    }
                }
                RoomRoute.Social -> {
                    if (footprintsController != null) {
                        FootprintsScreen(
                            controller = footprintsController,
                            isOffline = isOffline,
                            onBack = { navigation = navigation.back() },
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        UnavailablePage("足迹", "足迹服务暂未接入。", Modifier.fillMaxSize(), "返回房间" to { navigation = navigation.back() })
                    }
                }
                RoomRoute.Settings -> {
                    if (settingsController != null) {
                        SettingsScreen(
                            controller = settingsController,
                            isOffline = isOffline,
                            onBack = { navigation = navigation.back() },
                            onOpenFriends = { navigation = navigation.open(RoomRoute.Social) },
                            onOpenMemories = { navigation = navigation.open(RoomRoute.Memories) },
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        UnavailablePage("设置", "设置服务暂未接入。", Modifier.fillMaxSize(), "返回房间" to { navigation = navigation.back() })
                    }
                }
                is RoomRoute.Dock -> {
                    val available = roomDockActionAvailable(
                        route.action,
                        hasChat = chat != null,
                        hasSocial = true,
                        hasRecall = roomController != null,
                    )
                    if (chat != null && available && (route.action == RoomDockAction.CHAT || route.action == RoomDockAction.HISTORY)) {
                        RoomChatScreen(
                            model = chat,
                            historyOnly = route.action == RoomDockAction.HISTORY,
                            roomState = roomState,
                            scope = scope,
                            onBack = { navigation = navigation.back() },
                            onOpenHistory = { navigation = navigation.open(RoomRoute.Dock(RoomDockAction.HISTORY)) },
                            onReconnect = onRetry,
                            spiritName = snapshot?.spirit?.name,
                            onRecall = {
                                scope.launch { roomController?.submitFoodRecall(isOffline = isOffline) }
                            },
                            onOpenSocial = { navigation = navigation.open(RoomRoute.Social) },
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        UnavailablePage(
                            title = RoomPresenceRules.dockActionTitle(route.action),
                            message = "此功能尚未接入，暂不可用。",
                            modifier = Modifier.fillMaxSize(),
                            action = "返回房间" to { navigation = navigation.back() },
                        )
                    }
                }
                else -> RoomHostScreen(
                    uiState = roomState,
                    modifier = Modifier.fillMaxSize(),
                    onRetry = onRetry,
                    onPrimaryAction = { handlePrimaryDockSlot() },
                    onSpiritTap = { navigation = navigation.open(RoomRoute.Dock(RoomDockAction.CHAT)) },
                    onBookshelfTap = { navigation = navigation.open(RoomRoute.Memories) },
                    onAwayRecallTap = {
                        scope.launch { roomController?.submitFoodRecall(isOffline = isOffline) }
                    },
                    onAwaySocialTap = { navigation = navigation.open(RoomRoute.Social) },
                    moreMenuModel = moreMenuModel,
                    onOpenOwnSpirit = { navigation = navigation.open(RoomRoute.OwnSpirit) },
                    onMoreMenuIntent = { intent ->
                        when (intent) {
                            RoomUserIntent.OpenMemory -> navigation = navigation.open(RoomRoute.Memories)
                            RoomUserIntent.OpenMessages -> navigation = navigation.open(RoomRoute.Messages)
                            RoomUserIntent.OpenSocial -> navigation = navigation.open(RoomRoute.Social)
                            RoomUserIntent.OpenSettings -> navigation = navigation.open(RoomRoute.Settings)
                            else -> Unit
                        }
                    },
                    isRecalling = overlayState.isRecalling,
                    recallHidden = overlayState.recallHidden,
                    recallMessage = overlayState.recallMessage,
                    snapshotVersion = snapshot?.snapshotVersion,
                    showLostRecallDialog = showLostRecallDialog,
                    onDismissLostRecallDialog = { showLostRecallDialog = false },
                    onConfirmLostRecall = {
                        scope.launch { roomController?.submitFoodRecall(isOffline = isOffline) }
                    },
                    dockContent = {
                        RoomDockView(
                            selectedTab = navigation.selected,
                            primaryAction = primaryAction,
                            chrome = RoomDockChrome.ELEVATED,
                            onPrimarySlotClick = handlePrimaryDockSlot,
                            onSelectTab = { tab -> navigation = navigation.select(tab) },
                        )
                    },
                )
            }
        }

        // Tab 2: CRAFT — hide tab bar on secondary pages (teach/detail/redeem/self-test), match iOS NavigationStack.
        KeepAliveTabLayer(visible = navigation.selected == RoomTab.CRAFT) {
            TabWithBottomDock(
                selectedTab = navigation.selected,
                primaryAction = primaryAction,
                showDock = craftAtRoot,
                onPrimarySlotClick = handlePrimaryDockSlot,
                onSelectTab = { tab -> navigation = navigation.select(tab) },
            ) {
                when {
                    !hasSpirit -> {
                        LaunchedEffect(Unit) { craftAtRoot = true }
                        V3SpiritRequiredView(
                            surface = V3GateSurface.CRAFT,
                            onReturnToRoom = { navigation = navigation.select(RoomTab.ROOM) },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    craft == null -> {
                        LaunchedEffect(Unit) { craftAtRoot = true }
                        UnavailablePage(
                            "传艺暂不可用",
                            "传艺服务尚未接入。",
                            Modifier.fillMaxSize(),
                            "返回房间" to { navigation = navigation.select(RoomTab.ROOM) },
                        )
                    }
                    else -> CraftHostScreen(
                        bundle = craft,
                        roomState = roomState,
                        modifier = Modifier.fillMaxSize(),
                        onRootChanged = { craftAtRoot = it },
                    )
                }
            }
        }

        // Tab 3: ASK
        KeepAliveTabLayer(visible = navigation.selected == RoomTab.ASK) {
            val askRoute = navigation.currentFor(RoomTab.ASK)
            if (askRoute is RoomRoute.SpiritChat) {
                if (spiritChat != null) {
                    SpiritChatHostScreen(
                        scope = spiritChat,
                        isOffline = roomState !is RoomHostUiState.Ready,
                        initialPeerSpiritId = askRoute.peerSpiritId,
                        initialPeerName = askRoute.peerName,
                        onBack = { navigation = navigation.back() },
                        onSpiritMissing = onRetry,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    UnavailablePage(
                        title = "精灵私聊暂不可用",
                        message = "精灵私聊服务尚未接入。",
                        modifier = Modifier.fillMaxSize(),
                        action = "返回问艺" to { navigation = navigation.back() },
                    )
                }
            } else {
                TabWithBottomDock(
                    selectedTab = navigation.selected,
                    primaryAction = primaryAction,
                    showDock = askAtRoot,
                    onPrimarySlotClick = handlePrimaryDockSlot,
                    onSelectTab = { tab -> navigation = navigation.select(tab) },
                ) {
                    when {
                        !hasSpirit -> {
                            LaunchedEffect(Unit) { askAtRoot = true }
                            V3SpiritRequiredView(
                                surface = V3GateSurface.ASK,
                                onReturnToRoom = { navigation = navigation.select(RoomTab.ROOM) },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        ask == null -> {
                            LaunchedEffect(Unit) { askAtRoot = true }
                            UnavailablePage(
                                "问艺暂不可用",
                                "问艺服务尚未接入。",
                                Modifier.fillMaxSize(),
                                "返回房间" to { navigation = navigation.select(RoomTab.ROOM) },
                            )
                        }
                        roomState is RoomHostUiState.Ready && roomState.isRefreshing -> {
                            LaunchedEffect(Unit) { askAtRoot = true }
                            RoomHostScreen(RoomHostUiState.Loading, modifier = Modifier.fillMaxSize())
                        }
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
                            modifier = Modifier.fillMaxSize(),
                            onRootChanged = { askAtRoot = it },
                        )
                    }
                }
            }
        }

        // Tab 4: WIZARD
        KeepAliveTabLayer(visible = navigation.selected == RoomTab.WIZARD) {
            TabWithBottomDock(
                selectedTab = navigation.selected,
                primaryAction = primaryAction,
                showDock = wizardAtRoot,
                onPrimarySlotClick = handlePrimaryDockSlot,
                onSelectTab = { tab -> navigation = navigation.select(tab) },
            ) {
                when {
                    !hasSpirit -> {
                        LaunchedEffect(Unit) { wizardAtRoot = true }
                        WizardHubScreen(
                            canOpen = false,
                            statusLine = WizardHub.NO_SPIRIT,
                            onOpen = {},
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    wizard == null -> {
                        LaunchedEffect(Unit) { wizardAtRoot = true }
                        UnavailablePage(
                            "巫师暂不可用",
                            "巫师服务尚未接入。",
                            Modifier.fillMaxSize(),
                            "返回房间" to { navigation = navigation.select(RoomTab.ROOM) },
                        )
                    }
                    roomState !is RoomHostUiState.Ready -> {
                        LaunchedEffect(Unit) { wizardAtRoot = true }
                        UnavailablePage(
                            "巫师暂不可用",
                            "重新连接后可继续。",
                            Modifier.fillMaxSize(),
                            "重新连接" to onRetry,
                        )
                    }
                    roomState.isRefreshing -> {
                        LaunchedEffect(Unit) { wizardAtRoot = true }
                        RoomHostScreen(RoomHostUiState.Loading, modifier = Modifier.fillMaxSize())
                    }
                    else -> WizardHostScreen(
                        hasSpirit = hasSpirit,
                        service = wizard,
                        onSpiritMissing = onRetry,
                        modifier = Modifier.fillMaxSize(),
                        journal = wizardJournal,
                        onRootChanged = { wizardAtRoot = it },
                    )
                }
            }
        }
    }
}

@Composable
private fun KeepAliveTabLayer(
    visible: Boolean,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(if (visible) 1f else 0f)
            .alpha(if (visible) 1f else 0f)
            .then(
                if (!visible) {
                    Modifier
                        .clearAndSetSemantics {}
                        .pointerInput(Unit) { /* Consume nothing; hidden behind zIndex 1 active tab. */ }
                } else {
                    Modifier
                },
            ),
    ) {
        content()
    }
}

@Composable
private fun TabWithBottomDock(
    selectedTab: RoomTab,
    primaryAction: RoomDockAction,
    onPrimarySlotClick: () -> Unit,
    onSelectTab: (RoomTab) -> Unit,
    showDock: Boolean = true,
    content: @Composable () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            content()
        }
        // Match iOS: RoomDockView only on tab roots; secondary NavigationStack pages hide it.
        if (showDock) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(KelinColor.backgroundBase)
                    .padding(horizontal = KelinSpacing.pageHorizontal)
                    .padding(bottom = KelinSpacing.standard),
            ) {
                RoomDockView(
                    selectedTab = selectedTab,
                    primaryAction = primaryAction,
                    chrome = RoomDockChrome.TAB_BAR,
                    onPrimarySlotClick = onPrimarySlotClick,
                    onSelectTab = onSelectTab,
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
        Text(title, style = MaterialTheme.typography.titleLarge, color = KelinColor.textPrimary)
        Text(message, color = KelinColor.textSecondary)
        TextButton(onClick = action.second) { Text(action.first, color = KelinColor.accent) }
    }
}
