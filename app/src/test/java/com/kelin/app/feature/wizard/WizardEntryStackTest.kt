package com.kelin.app.feature.wizard

import com.kelin.app.domain.model.WizardKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class WizardEntryStackTest {
    @Test
    fun successReplacesWaitingAndBackReturnsToTheForm() {
        val shelf = WizardReadingShelf { _, _ -> }
        val stack = WizardEntryStack(WizardKind.PEACH, shelf)
        val id = UUID.randomUUID()
        stack.start()
        assertEquals(listOf(WizardPlace.FORM, WizardPlace.WAITING), stack.path)
        assertFalse(stack.allowsBack)
        stack.back()
        assertEquals(WizardPlace.WAITING, stack.top)
        stack.succeed(id)
        assertEquals(listOf(WizardPlace.FORM, WizardPlace.RESULT), stack.path)
        assertEquals(listOf(id), shelf.ids(WizardKind.PEACH))
        stack.back()
        assertEquals(listOf(WizardPlace.FORM), stack.path)
        assertNull(stack.readingId)
    }

    @Test
    fun leavingTheWaitingPageKeepsNoReading() {
        val shelf = WizardReadingShelf { _, _ -> }
        val stack = WizardEntryStack(WizardKind.DIVINATION, shelf)
        stack.start()
        stack.abandon()
        assertEquals(listOf(WizardPlace.FORM), stack.path)
        assertTrue(shelf.ids(WizardKind.DIVINATION).isEmpty())
        stack.start()
        stack.conflict()
        assertEquals(listOf(WizardPlace.FORM), stack.path)
        assertTrue(shelf.ids(WizardKind.DIVINATION).isEmpty())
    }

    @Test
    fun aMissingSpiritLeavesTheEntryAndARecordOpensWithoutWaiting() {
        val shelf = WizardReadingShelf { _, _ -> }
        val hub = WizardHub()
        val stack = WizardEntryStack(WizardKind.TAROT, shelf)
        val id = UUID.randomUUID()
        shelf.remember(WizardKind.TAROT, id)
        stack.openRecord(id)
        assertEquals(listOf(WizardPlace.FORM, WizardPlace.RESULT), stack.path)
        assertEquals(listOf(id), shelf.ids(WizardKind.TAROT))
        stack.back()
        stack.start()
        stack.notFound(hub)
        assertEquals(listOf(WizardPlace.FORM), stack.path)
        assertTrue(stack.dismissed)
        assertFalse(hub.canOpen(hasSpirit = true))
        assertEquals(listOf(id), shelf.ids(WizardKind.TAROT))
    }
}
