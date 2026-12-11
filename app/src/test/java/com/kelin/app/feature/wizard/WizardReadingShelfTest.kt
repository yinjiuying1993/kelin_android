package com.kelin.app.feature.wizard

import com.kelin.app.core.error.AppError
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.model.WizardRequestException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.UUID

class WizardReadingShelfTest {
    @Test
    fun eachKindKeepsOnlyItsOwnReadings() {
        val shelf = WizardReadingShelf { _, _ -> }
        val ids = WizardKind.entries.associateWith { UUID.randomUUID() }
        ids.forEach { (kind, id) -> shelf.remember(kind, id) }
        WizardKind.entries.forEach { kind ->
            assertEquals(listOf(ids.getValue(kind)), shelf.ids(kind))
        }
    }

    @Test
    fun aMissingReadingIsOpenedOnceAndNotReplaced() = runTest {
        val opened = mutableListOf<UUID>()
        val shelf = WizardReadingShelf { _, id ->
            opened += id
            throw WizardRequestException(AppError.NotFound)
        }
        val missing = UUID.fromString("40000000-0000-4000-8000-0000000000aa")
        val other = UUID.fromString("40000000-0000-4000-8000-0000000000bb")
        shelf.remember(WizardKind.PEACH, other)
        val error = try {
            shelf.open(WizardKind.PEACH, missing)
            null
        } catch (error: WizardRequestException) {
            error
        }
        assertEquals(AppError.NotFound, error?.error)
        assertEquals(listOf(missing), opened)
        assertEquals(listOf(other), shelf.ids(WizardKind.PEACH))
        assertNull(shelf.ids(WizardKind.ZIWEI).firstOrNull())
    }
}
