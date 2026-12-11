package com.kelin.app.data.network

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.serializer
import okhttp3.Call
import okhttp3.EventListener
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class KelinApiClientTest {
    private lateinit var server: MockWebServer
    private val serializer = String.serializer()

    @Before
    fun startServer() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun stopServer() {
        server.shutdown()
    }

    @Test
    fun methodsPreservePathHeadersAndOptionalJsonBody() = runBlocking {
        val client = client()
        val body = """{"client_id":"operation-id"}"""
        val calls: List<Triple<String, String?, suspend () -> String>> = listOf(
            Triple("GET", null) { client.get(PATH, serializer, 3) },
            Triple("POST", body) { client.post(PATH, body, serializer, 3) },
            Triple("POST", null) { client.post(PATH, serializer = serializer, timeoutSeconds = 3) },
            Triple("PATCH", body) { client.patch(PATH, body, serializer, 3) },
            Triple("PUT", body) { client.put(PATH, body, serializer, 3) },
            Triple("DELETE", body) { client.delete(PATH, body, serializer, 3) },
            Triple("DELETE", null) { client.delete(PATH, serializer = serializer, timeoutSeconds = 3) },
        )
        val requestIds = mutableSetOf<UUID>()
        for ((method, jsonBody, send) in calls) {
            server.enqueue(MockResponse().setBody(SUCCESS))
            assertEquals("saved", send())
            val request = checkNotNull(server.takeRequest(2, TimeUnit.SECONDS))
            assertEquals(method, request.method)
            assertEquals("/api/v1$PATH", request.path)
            assertEquals("Bearer unit-token", request.getHeader("Authorization"))
            assertEquals("application/json", request.getHeader("Accept"))
            assertTrue(requestIds.add(UUID.fromString(request.getHeader("X-Request-ID"))))
            assertEquals(jsonBody.orEmpty(), request.body.readUtf8())
            if (jsonBody == null) {
                assertNull(request.getHeader("Content-Type"))
            } else {
                assertEquals("application/json; charset=utf-8", request.getHeader("Content-Type"))
            }
        }
    }

    @Test
    fun businessErrorsUseTheirCodeAndKeepWireMessagesOutOfExceptions() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(422).setBody(
                """{"ok":false,"error":{"code":"INVALID_INPUT","message":"private reason","details":{"field":"title"}},"request_id":"server-id","server_time":"2026-12-10T00:00:00Z"}""",
            ),
        )
        val exception = runCatching { client().get(PATH, serializer, 3) }.exceptionOrNull() as ApiRequestException
        assertEquals(AppError.InvalidInput("title"), exception.error)
        assertNull(exception.message)
    }

    @Test
    fun unauthorizedDoesNotDependOnJsonOrRetryInsideTheTransport() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(401).setBody("not an envelope"))
        assertEquals(AppError.Unauthenticated, failure { client().get(PATH, serializer, 3) })
        assertEquals(1, server.requestCount)
    }

    @Test
    fun malformedAndNonSuccessfulPayloadsAreNotReturnedAsSuccess() = runBlocking {
        server.enqueue(MockResponse().setBody("not JSON"))
        server.enqueue(MockResponse().setResponseCode(503).setBody(SUCCESS))
        assertEquals(AppError.Decoding, failure { client().get(PATH, serializer, 3) })
        assertEquals(AppError.Unknown("server-id"), failure { client().get(PATH, serializer, 3) })
    }

    @Test
    fun timeoutsDuringBodyReadRemainTimeouts() = runBlocking {
        server.enqueue(MockResponse().setBody(SUCCESS).setBodyDelay(2, TimeUnit.SECONDS))
        assertEquals(AppError.TimedOut, failure { client().get(PATH, serializer, 1) })
    }

    @Test
    fun disconnectedResponsesAreNetworkFailures() = runBlocking {
        server.enqueue(MockResponse().setBody(SUCCESS).setSocketPolicy(SocketPolicy.DISCONNECT_DURING_RESPONSE_BODY))
        assertEquals(AppError.NetworkUnavailable, failure { client().get(PATH, serializer, 3) })
    }

    @Test
    fun cancellingCoroutineCancelsCallWithoutTranslatingCancellationIntoFailure() = runBlocking {
        val cancelled = CountDownLatch(1)
        val http = OkHttpClient.Builder().eventListener(object : EventListener() {
            override fun canceled(call: Call) {
                cancelled.countDown()
            }
        }).build()
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))

        val request = async { client(http).get(PATH, serializer, 30) }
        val received = withContext(Dispatchers.IO) { server.takeRequest(3, TimeUnit.SECONDS) }
        checkNotNull(received)
        request.cancel()

        assertTrue(runCatching { request.await() }.exceptionOrNull() is CancellationException)
        assertTrue(cancelled.await(1, TimeUnit.SECONDS))
    }

    private fun client(http: OkHttpClient = OkHttpClient()): KelinApiClient =
        KelinApiClient(server.url("/").toUri(), AccessTokenProvider { " unit-token " }, http)

    private suspend fun failure(send: suspend () -> String): AppError =
        (runCatching { send() }.exceptionOrNull() as ApiRequestException).error

    private companion object {
        const val PATH = "/example?cursor=a%2Bb"
        const val SUCCESS = """{"ok":true,"data":"saved","request_id":"server-id","server_time":"2026-12-10T00:00:00Z"}"""
    }
}
