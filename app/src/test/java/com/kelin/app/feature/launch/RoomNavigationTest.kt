package com.kelin.app.feature.launch

import com.kelin.app.core.error.AppError
import com.kelin.app.core.error.RoomErrorCopy
import com.kelin.app.domain.model.RoomDockAction
import com.kelin.app.domain.model.RoomHostUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class RoomNavigationTest {
    private val first = RoomNavigationOwner(UUID(0, 1), UUID(1, 1))
    private val roomPath = RoomRoute.Dock(RoomDockAction.CHAT)
    private val craftPath = RoomRoute.ServiceStatus(RoomTab.CRAFT)
    private val askPath = RoomRoute.ServiceStatus(RoomTab.ASK)
    private val wizardPath = RoomRoute.ServiceStatus(RoomTab.WIZARD)

    @Test
    fun allTabsKeepIndependentStacksAndBackOnlyPopsActiveStack() {
        val tabs = RoomNavigation(first).open(roomPath)
            .select(RoomTab.CRAFT).open(craftPath)
            .select(RoomTab.ASK).open(askPath)
            .select(RoomTab.WIZARD).open(wizardPath)

        assertEquals(wizardPath, tabs.current)
        assertEquals(craftPath, tabs.select(RoomTab.CRAFT).current)
        assertEquals(askPath, tabs.select(RoomTab.ASK).current)
        assertEquals(roomPath, tabs.select(RoomTab.ROOM).current)
        assertSame(tabs, tabs.open(wizardPath))
        assertSame(tabs, tabs.open(askPath))

        val wizardRoot = tabs.back()
        assertNull(wizardRoot.current)
        assertEquals(RoomTab.WIZARD, wizardRoot.selected)
        assertEquals(craftPath, wizardRoot.select(RoomTab.CRAFT).current)
        assertEquals(roomPath, wizardRoot.back().current)
        assertFalse(wizardRoot.back().back().canGoBack)
    }

    @Test
    fun ownerChangeOrLossResetsEveryStackIncludingWhenAnOldOwnerReturns() {
        val previous = RoomNavigation(first).open(roomPath)
            .select(RoomTab.CRAFT).open(craftPath)
            .select(RoomTab.ASK).open(askPath)
            .select(RoomTab.WIZARD).open(wizardPath)

        assertSame(previous, previous.withOwner(first.copy()))
        for (next in listOf(null, first.copy(accountId = UUID(0, 2)), first.copy(spiritId = UUID(1, 2)))) {
            val reset = previous.withOwner(next)
            assertEquals(RoomTab.ROOM, reset.selected)
            assertNull(reset.current)
            assertFalse(reset.canGoBack)
            val returned = reset.withOwner(first)
            RoomTab.entries.forEach { assertNull(returned.select(it).current) }
        }
    }

    @Test
    fun blockedOwnerCannotNavigateAndNonRoomStatesNeverAuthorize() {
        val unavailable = RoomNavigation()
        assertSame(unavailable, unavailable.select(RoomTab.WIZARD))
        assertSame(unavailable, unavailable.open(roomPath))
        assertSame(unavailable, unavailable.back())
        val states = listOf(
            BootstrapDestination.Loading,
            BootstrapDestination.NeedsHatch,
            BootstrapDestination.Retry(AppError.Unauthenticated),
            BootstrapDestination.Room(RoomHostUiState.Loading, first),
            BootstrapDestination.Room(RoomHostUiState.Empty(RoomErrorCopy.emptyNoSpirit), first),
            BootstrapDestination.Room(RoomHostUiState.Error(RoomErrorCopy.bootstrapFailed), first),
        )
        states.forEach { assertNull(it.navigationOwner(first.accountId)) }
    }

    @Test
    fun secondaryRoutesAreTreatedAsNonRootForTabBarVisibility() {
        val root = RoomNavigation(first)
        assertNull(root.currentFor(RoomTab.ROOM))
        assertNull(root.currentFor(RoomTab.CRAFT))

        val roomNested = root.open(roomPath)
        assertEquals(roomPath, roomNested.currentFor(RoomTab.ROOM))
        assertNull(roomNested.back().currentFor(RoomTab.ROOM))

        val askNested = root.select(RoomTab.ASK).open(askPath)
        assertEquals(askPath, askNested.currentFor(RoomTab.ASK))
        assertNull(askNested.back().currentFor(RoomTab.ASK))
    }

    @Test
    fun roomStackPopsBackToRootInReverseOrder() {
        val second = RoomRoute.Dock(RoomDockAction.HISTORY)
        val stack = RoomNavigation(first).open(roomPath).open(second)
        assertTrue(stack.canGoBack)
        assertEquals(second, stack.current)
        assertEquals(roomPath, stack.back().current)
        assertNull(stack.back().back().current)
    }
}
