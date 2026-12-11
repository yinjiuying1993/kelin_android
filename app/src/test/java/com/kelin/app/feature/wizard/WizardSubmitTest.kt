package com.kelin.app.feature.wizard

import com.kelin.app.core.error.AppError
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.model.WizardPhase
import com.kelin.app.domain.model.WizardRequestException
import com.kelin.app.domain.model.WizardSubmitter
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.UUID

class WizardSubmitTest {
    @Test
    fun fourKindsKeepSeparateClientIdsAndLeaveWaitingBeforeTheResult() = runTest {
        val calls = mutableListOf<Pair<WizardKind, UUID>>()
        val submitter = WizardSubmitter { kind, clientId ->
            calls += kind to clientId
            UUID.randomUUID()
        }
        val models = WizardKind.entries.map { WizardSubmitModel(it, submitter) }
        models.forEach { model ->
            assertEquals(WizardPhase.FORM, model.phase)
            model.submit()
            assertEquals(WizardPhase.RESULT, model.phase)
            assertNull(model.clientId)
            assertTrue(model.readingId != null)
        }
        assertEquals(WizardKind.entries.toList(), calls.map { it.first })
        assertEquals(4, calls.map { it.second }.toSet().size)
    }

    @Test
    fun theResultIdAppearsOnlyAfterWaitingEnds() = runTest {
        lateinit var model: WizardSubmitModel
        val readingId = UUID.fromString("40000000-0000-4000-8000-0000000000e1")
        model = WizardSubmitModel(WizardKind.PEACH, WizardSubmitter { _, _ ->
            assertEquals(WizardPhase.WAITING, model.phase)
            assertNull(model.readingId)
            readingId
        })
        model.submit()
        assertEquals(WizardPhase.RESULT, model.phase)
        assertEquals(readingId, model.readingId)
        assertNotEquals(WizardPhase.WAITING, model.phase)
    }

    @Test
    fun inProgressRetriesTheSameClientId() = runTest {
        val ids = mutableListOf<UUID>()
        var remaining = 2
        val model = WizardSubmitModel(WizardKind.ZIWEI, WizardSubmitter { _, clientId ->
            ids += clientId
            if (remaining > 0) {
                remaining -= 1
                throw WizardRequestException(AppError.IdempotencyInProgress)
            }
            UUID.randomUUID()
        })
        model.submit()
        assertEquals(WizardPhase.RESULT, model.phase)
        assertEquals(1, ids.toSet().size)
        assertEquals(3, ids.size)
    }

    @Test
    fun conflictClearsTheClientIdAndDoesNotOpenAResult() = runTest {
        val model = WizardSubmitModel(WizardKind.DIVINATION, WizardSubmitter { _, _ ->
            throw WizardRequestException(AppError.IdempotencyConflict)
        })
        model.submit()
        assertEquals(WizardPhase.FORM, model.phase)
        assertNull(model.clientId)
        assertNull(model.readingId)
        assertEquals(AppError.IdempotencyConflict, model.failure)
        assertEquals(false, model.showsRetry)
    }

    @Test
    fun aRetryableFailureStaysOffTheResultAndKeepsTheClientId() = runTest {
        val model = WizardSubmitModel(WizardKind.TAROT, WizardSubmitter { _, _ ->
            throw WizardRequestException(AppError.DrawFailed)
        })
        model.submit()
        val kept = model.clientId
        assertEquals(WizardPhase.FAILED, model.phase)
        assertNull(model.readingId)
        assertTrue(model.showsRetry)
        assertEquals("这次没抽出来", ErrorCopy.app(AppError.DrawFailed).message)
        model.retry()
        assertEquals(kept, model.clientId)
        assertEquals(WizardPhase.FAILED, model.phase)
    }

    @Test
    fun chartFailureCopyAndAbandonDoNotProduceAReading() = runTest {
        assertEquals("这次没排出来", ErrorCopy.app(AppError.ChartFailed).message)
        lateinit var model: WizardSubmitModel
        model = WizardSubmitModel(WizardKind.PEACH, WizardSubmitter { _, _ ->
            model.abandon()
            UUID.randomUUID()
        })
        model.submit()
        assertEquals(WizardPhase.FORM, model.phase)
        assertNull(model.readingId)
        assertNull(model.clientId)
    }

    @Test
    fun thisSliceDoesNotNameAWizardRoute() {
        val root = moduleRoot()
        val files = listOf(
            "app/src/main/java/com/kelin/app/domain/model/WizardModels.kt",
            "app/src/main/java/com/kelin/app/domain/rules/WizardSubmitRules.kt",
            "app/src/main/java/com/kelin/app/feature/wizard/WizardSubmitModel.kt",
        ).map { File(root, it).readText() }
        files.forEach { text ->
            assertTrue(!text.contains("/wizard"))
            assertTrue(!text.contains("pillars"))
        }
    }

    private fun moduleRoot(): File {
        val start = File(requireNotNull(System.getProperty("user.dir")))
        generateSequence(start) { it.parentFile }.take(5).forEach { dir ->
            if (File(dir, "app/src/main").isDirectory) return dir
        }
        error("android module root not found from ${start.absolutePath}")
    }
}
