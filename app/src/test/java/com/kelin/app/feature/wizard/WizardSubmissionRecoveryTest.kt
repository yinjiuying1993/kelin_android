package com.kelin.app.feature.wizard

import com.kelin.app.core.error.AppError
import com.kelin.app.data.local.AccountDiskStorage
import com.kelin.app.data.network.dto.WizardTarotRequestDto
import com.kelin.app.data.wizard.LiveWizardService
import com.kelin.app.data.wizard.WizardService
import com.kelin.app.debug.WizardFixtureApi
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.model.WizardPhase
import com.kelin.app.domain.model.WizardRequestException
import com.kelin.app.domain.model.WizardSubmitter
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.UUID

class WizardSubmissionRecoveryTest {
    @get:Rule val folder = TemporaryFolder()
    private val account = UUID(1, 1)
    private val spirit = UUID(2, 1)
    private val kind = WizardKind.TAROT

    @Test
    fun processRecreationRecoversTheExactBodyAfterTheServerAlreadyWrote() = runTest {
        val directory = folder.newFolder()
        val writes = mutableListOf<String>()
        val api = WizardFixtureApi(loseFirstWriteResponse = true)
        val client = api.client(observer(writes))
        val firstStore = AccountDiskStorage(directory)
        val previous = flow(LiveWizardService(client), firstStore, "原来的问题")
        previous.send()
        assertEquals(AppError.NetworkUnavailable, previous.submit.failure)
        assertEquals(writes.single(), firstStore.wizardPending.load(account, spirit, kind)?.body)
        assertNull(firstStore.wizardPending.load(UUID(1, 2), spirit, kind))
        assertNull(firstStore.wizardPending.load(account, UUID(2, 2), kind))
        assertNull(firstStore.wizardPending.load(account, spirit, WizardKind.DIVINATION))

        val freshStore = AccountDiskStorage(directory)
        val restarted = flow(LiveWizardService(api.client(observer(writes))), freshStore, "不应用新表单")
        restarted.restoreSubmission()
        assertEquals(previous.submit.clientId, restarted.submit.clientId)
        assertTrue(restarted.submit.showsRetry)
        assertEquals(1, writes.size) // Restoring is read-only.
        restarted.retry()
        assertEquals(listOf(writes[0], writes[0]), writes)
        assertEquals(WizardPhase.RESULT, restarted.submit.phase)
        assertTrue(restarted.presented.cardLines.isNotEmpty())
        assertNull(freshStore.wizardPending.load(account, spirit, kind))
        restarted.loadHistory()
        assertEquals(listOf(restarted.submit.readingId), restarted.history.items.map { it.id })
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun leavingWhileAWriteIsPendingSuppressesTheLateResultAndKeepsTheRequest() = runTest {
        val store = AccountDiskStorage(folder.newFolder())
        val delegate = LiveWizardService(WizardFixtureApi().client())
        val entered = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        val slow = object : WizardService by delegate {
            override suspend fun submitTarot(body: WizardTarotRequestDto) = withContext(NonCancellable) {
                entered.complete(Unit)
                finish.await()
                delegate.submitTarot(body)
            }
        }
        val previous = flow(slow, store, "退出等待之后")
        val running = launch { previous.send() }
        entered.await()
        running.cancel()
        val restored = launch { previous.restoreSubmission() }
        runCurrent()
        assertFalse(restored.isCompleted)
        finish.complete(Unit)
        running.cancelAndJoin()
        restored.join()
        assertNull(previous.submit.readingId)
        assertTrue(previous.presented.blocks.isEmpty())
        assertEquals(previous.submit.clientId.toString(), store.wizardPending.load(account, spirit, kind)?.clientId)
        val next = flow(delegate, store, "")
        next.restoreSubmission()
        next.retry()
        next.loadHistory()
        assertEquals(1, next.history.items.size)
    }

    @Test
    fun stoppingRetriesDoesNotWriteAndAllowsAnExplicitNewRequest() = runTest {
        val store = AccountDiskStorage(folder.newFolder())
        val writes = mutableListOf<String>()
        val service = LiveWizardService(WizardFixtureApi(loseFirstWriteResponse = true).client(observer(writes)))
        val entry = flow(service, store, "先确认的问题")
        entry.send()
        assertTrue(entry.submit.showsRetry)
        entry.stopRetrying()
        assertNull(store.wizardPending.load(account, spirit, kind))
        assertEquals(1, writes.size)
        assertEquals(WizardPhase.FORM, entry.submit.phase)
        entry.tarot.question = "确认另一次请求"
        entry.send()
        assertEquals(WizardPhase.RESULT, entry.submit.phase)
        assertEquals(2, writes.size)
        assertFalse(writes[0] == writes[1])
    }

    @Test
    fun moderationIsNotRetriedAfterReopeningAndConflictEndsOnlyThatRequest() = runTest {
        val directory = folder.newFolder()
        val writes = mutableListOf<String>()
        var failure: String? = "MODERATION_REJECTED"
        val fixture = WizardFixtureApi()
        val client = fixture.client(OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val code = failure
            if (request.method != "POST" || code == null) chain.proceed(request) else {
                writes += Buffer().also { request.body?.writeTo(it) }.readUtf8()
                Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                    .code(if (code == "IDEMPOTENCY_CONFLICT") 409 else 422).message("Fixture")
                    .body("""{"ok":false,"data":null,"error":{"code":"$code","message":"hidden"},"request_id":"r1","server_time":"2026-11-19T00:00:00Z"}""".toResponseBody())
                    .build()
            }
        }.build())
        val service = LiveWizardService(client)
        val first = flow(service, AccountDiskStorage(directory), "会被拒绝")
        first.send()
        val rejectedId = first.submit.clientId
        val store = AccountDiskStorage(directory)
        val next = flow(service, store, "会被拒绝")
        next.restoreSubmission()
        assertEquals(AppError.ModerationRejected, next.submit.failure)
        assertFalse(next.submit.showsRetry)
        next.retry()
        assertEquals(1, writes.size)
        next.send()
        assertEquals(rejectedId, next.submit.clientId)
        assertEquals(writes[0], writes[1])

        failure = "IDEMPOTENCY_CONFLICT"
        next.tarot.question = "换一个问题"
        next.send()
        assertEquals(AppError.IdempotencyConflict, next.submit.failure)
        assertNull(next.submit.clientId)
        assertNull(store.wizardPending.load(account, spirit, kind))
        assertFalse(writes[1] == writes[2])
        failure = null
        next.send()
        assertEquals(WizardPhase.RESULT, next.submit.phase)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun inProgressWaitsForTheProvidedDelayAndKeepsTheSameId() = runTest {
        val attempts = mutableListOf<Pair<Long, UUID>>()
        val model = WizardSubmitModel(kind, WizardSubmitter { _, id ->
            attempts += currentTime to id
            if (attempts.size == 1) throw WizardRequestException(AppError.IdempotencyInProgress, 725)
            UUID(3, 1)
        })
        model.submit()
        assertEquals(listOf(0L, 725L), attempts.map { it.first })
        assertEquals(1, attempts.map { it.second }.distinct().size)
    }

    private fun flow(service: WizardService, store: AccountDiskStorage, question: String) = WizardEntryFlow(
        service, WizardHub(), WizardBirthForm(), WizardDivinationForm(),
        WizardTarotForm().apply { this.question = question }, kind,
    ).apply {
        useJournal(WizardJournal(store.wizardPending, account, spirit) { true })
        check(open(hasSpirit = true))
    }

    private fun observer(writes: MutableList<String>) = OkHttpClient.Builder().addInterceptor { chain ->
        val request = chain.request()
        if (request.method == "POST") writes += Buffer().also { request.body?.writeTo(it) }.readUtf8()
        chain.proceed(request)
    }.build()
}
