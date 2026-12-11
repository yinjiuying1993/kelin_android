package com.kelin.app.data.auth

import com.kelin.app.core.error.ApiRequestException
import com.kelin.app.core.error.AppError
import com.kelin.app.data.network.KelinApiClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.builtins.serializer
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

class SupabaseAuthIntegrationTest {
    private lateinit var server: MockWebServer

    @Before
    fun startServer() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun stopServer() = server.shutdown()

    @Test
    fun anonymousSessionRefreshesAfter401AndReplaysOriginalWriteOnlyOnce() = runBlocking {
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val store = MemoryStore()
        try {
            val base = server.url("/").toUri()
            val auth = SupabaseSessionManager(SupabaseAuthApi(base, "publishable-test"), store, scope)
            val business = KelinApiClient(base, auth)
            server.enqueue(sessionResponse("first-access", "first-refresh"))
            server.enqueue(MockResponse().setResponseCode(401))
            server.enqueue(sessionResponse("second-access", "second-refresh"))
            server.enqueue(MockResponse().setResponseCode(401))
            server.enqueue(MockResponse().setResponseCode(204))

            assertEquals(USER_ID, auth.open().toString())
            val write = """{"client_id":"original-operation"}"""
            val failure = runCatching { business.post("/example", write, String.serializer(), 3) }
            assertEquals(AppError.Unauthenticated, (failure.exceptionOrNull() as ApiRequestException).error)
            assertEquals("second-refresh", store.saved?.refreshToken)
            auth.signOut()
            assertNull(store.saved)

            val signup = nextRequest()
            assertEquals("/auth/v1/signup", signup.path)
            assertEquals("POST", signup.method)
            assertEquals("publishable-test", signup.getHeader("apikey"))
            assertEquals("{}", signup.body.readUtf8())
            val initial = nextRequest()
            assertEquals("/api/v1/example", initial.path)
            assertEquals("Bearer first-access", initial.getHeader("Authorization"))
            assertEquals(write, initial.body.readUtf8())
            val refresh = nextRequest()
            assertEquals("/auth/v1/token?grant_type=refresh_token", refresh.path)
            assertEquals("publishable-test", refresh.getHeader("apikey"))
            assertEquals("""{"refresh_token":"first-refresh"}""", refresh.body.readUtf8())
            val retry = nextRequest()
            assertEquals(initial.path, retry.path)
            assertEquals(initial.method, retry.method)
            assertEquals("Bearer second-access", retry.getHeader("Authorization"))
            assertEquals(write, retry.body.readUtf8())
            val logout = nextRequest()
            assertEquals("/auth/v1/logout?scope=local", logout.path)
            assertEquals("Bearer second-access", logout.getHeader("Authorization"))
            assertEquals(5, server.requestCount)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun terminalAuthCodeIsNotInferredFromAnUnstructuredErrorMessage() = runBlocking {
        val auth = SupabaseAuthApi(server.url("/").toUri(), "publishable-test")
        server.enqueue(
            MockResponse().setResponseCode(400)
                .setBody("""{"code":400,"error_code":"refresh_token_not_found","msg":"ignored"}"""),
        )
        val terminal = runCatching { auth.refresh("expired") }.exceptionOrNull()
        assertEquals(InvalidAuthSession::class, terminal!!::class)

        server.enqueue(MockResponse().setResponseCode(503).setBody("refresh_token_not_found"))
        val transient = runCatching { auth.refresh("keep") }.exceptionOrNull() as ApiRequestException
        assertEquals(AppError.NetworkUnavailable, transient.error)
        assertFalse(transient.toString().contains("keep"))
    }

    private fun nextRequest() = checkNotNull(server.takeRequest(1, TimeUnit.SECONDS))

    private fun sessionResponse(accessToken: String, refreshToken: String) = MockResponse().setBody(
        """{"access_token":"$accessToken","refresh_token":"$refreshToken","expires_in":3600,"token_type":"bearer","user":{"id":"$USER_ID","is_anonymous":true}}""",
    )

    private class MemoryStore(var saved: AuthSession? = null) : AuthSessionStore {
        override suspend fun load(): AuthSession? = saved
        override suspend fun save(session: AuthSession) { saved = session }
        override suspend fun clear() { saved = null }
    }

    private companion object {
        const val USER_ID = "2f2ffe19-4b24-448f-9014-afd733c47506"
    }
}
