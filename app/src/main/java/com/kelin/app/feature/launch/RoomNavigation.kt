package com.kelin.app.feature.launch

import com.kelin.app.domain.model.RoomDockAction
import com.kelin.app.domain.model.RoomHostUiState
import java.util.UUID

internal enum class RoomTab(val title: String, val marker: String) {
    ROOM("房间", "⌂"),
    CRAFT("传艺", "✦"),
    ASK("问艺", "？"),
    WIZARD("巫师", "☾"),
}

internal data class RoomNavigationOwner(val accountId: UUID, val spiritId: UUID)

internal fun BootstrapDestination.navigationOwner(accountId: UUID): RoomNavigationOwner? =
    (this as? BootstrapDestination.Room)?.takeIf { room ->
        room.owner.accountId == accountId && when (val state = room.state) {
            is RoomHostUiState.Ready, is RoomHostUiState.Offline -> true
            is RoomHostUiState.Error -> state.retainedScene != null
            RoomHostUiState.Loading, is RoomHostUiState.Empty -> false
        }
    }?.owner

internal sealed interface RoomRoute {
    val tab: RoomTab

    data class Dock(val action: RoomDockAction) : RoomRoute {
        override val tab = RoomTab.ROOM
    }

    data object Memories : RoomRoute {
        override val tab = RoomTab.ROOM
    }

    data object Messages : RoomRoute {
        override val tab = RoomTab.ROOM
    }

    data object OwnSpirit : RoomRoute {
        override val tab = RoomTab.ROOM
    }

    data object Social : RoomRoute {
        override val tab = RoomTab.ROOM
    }

    data object Settings : RoomRoute {
        override val tab = RoomTab.ROOM
    }

    data class ServiceStatus(override val tab: RoomTab) : RoomRoute

    data class SpiritChat(
        val peerSpiritId: UUID? = null,
        val peerName: String = "",
    ) : RoomRoute {
        override val tab = RoomTab.ASK
    }
}

/** Separate back stack per tab. No owner means there is no authorized navigation surface. */
internal data class RoomNavigation(
    val owner: RoomNavigationOwner? = null,
    val selected: RoomTab = RoomTab.ROOM,
    private val paths: Map<RoomTab, List<RoomRoute>> = emptyMap(),
) {
    val current: RoomRoute? get() = paths[selected]?.lastOrNull()
    val canGoBack: Boolean get() = selected != RoomTab.ROOM || current != null

    fun currentFor(tab: RoomTab): RoomRoute? = paths[tab]?.lastOrNull()

    fun withOwner(next: RoomNavigationOwner?): RoomNavigation =
        if (owner == next) this else RoomNavigation(next)

    fun select(tab: RoomTab): RoomNavigation = if (owner == null) this else copy(selected = tab)

    fun open(route: RoomRoute): RoomNavigation {
        if (owner == null || route.tab != selected || current == route) return this
        val updated = paths[selected].orEmpty() + route
        return copy(paths = paths + (selected to updated))
    }

    fun clearV3TabsOnSpiritLoss(): RoomNavigation = copy(
        paths = paths - RoomTab.CRAFT - RoomTab.ASK - RoomTab.WIZARD,
    )

    fun back(): RoomNavigation {
        if (owner == null) return this
        val currentPath = paths[selected].orEmpty()
        return if (currentPath.isEmpty()) {
            copy(selected = RoomTab.ROOM)
        } else {
            copy(paths = paths + (selected to currentPath.dropLast(1)))
        }
    }
}
