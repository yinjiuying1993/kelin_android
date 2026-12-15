package com.kelin.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.URI

class KelinRemoteImageRulesTest {
    @Test
    fun normalizeUrlRejectsNullBlankAndNonHttpUrls() {
        assertNull(KelinRemoteImageRules.normalizeUrl(null))
        assertNull(KelinRemoteImageRules.normalizeUrl(""))
        assertNull(KelinRemoteImageRules.normalizeUrl("   \t\n "))
        assertNull(KelinRemoteImageRules.normalizeUrl("/api/v1/avatars/1.jpg"))
        assertNull(KelinRemoteImageRules.normalizeUrl("file:///sdcard/avatar.jpg"))
        assertNull(KelinRemoteImageRules.normalizeUrl("content://media/external/images/1"))
        assertNull(KelinRemoteImageRules.normalizeUrl("data:image/png;base64,iVBORw0KGgo="))
        assertNull(KelinRemoteImageRules.normalizeUrl("javascript:alert(1)"))
        assertNull(KelinRemoteImageRules.normalizeUrl("https:///missing-host.jpg"))
        assertNull(KelinRemoteImageRules.normalizeUrl("https://cdn.kelin.app/has space.jpg"))
    }

    @Test
    fun normalizeUrlAcceptsTrimmedHttpAndHttpsUrls() {
        assertEquals(
            "https://cdn.kelin.app/avatars/spirit-1.jpg?sig=abc",
            KelinRemoteImageRules.normalizeUrl("  https://cdn.kelin.app/avatars/spirit-1.jpg?sig=abc  "),
        )
        assertEquals(
            "http://10.0.2.2:8000/media/token.jpg",
            KelinRemoteImageRules.normalizeUrl("http://10.0.2.2:8000/media/token.jpg"),
        )
        assertEquals(
            "HTTPS://storage.example.com/a.png",
            KelinRemoteImageRules.normalizeUrl("HTTPS://storage.example.com/a.png"),
        )
    }

    @Test
    fun decisionFallsBackWhenUrlMissingOrOverriddenOrRestoringDefault() {
        val validUrl = "https://cdn.kelin.app/avatars/spirit.jpg"
        assertEquals(
            RemoteImageDecision.LOAD_REMOTE,
            KelinRemoteImageRules.decision(validUrl),
        )
        assertEquals(
            RemoteImageDecision.SHOW_FALLBACK,
            KelinRemoteImageRules.decision(null),
        )
        assertEquals(
            RemoteImageDecision.SHOW_FALLBACK,
            KelinRemoteImageRules.decision("   "),
        )
        assertEquals(
            RemoteImageDecision.SHOW_FALLBACK,
            KelinRemoteImageRules.decision(validUrl, hasLocalOverride = true),
        )
        assertEquals(
            RemoteImageDecision.SHOW_FALLBACK,
            KelinRemoteImageRules.decision(validUrl, pendingRestoreDefault = true),
        )
    }

    @Test
    fun loadStateFallbackCoversEmptyLoadingAndError() {
        assertTrue(KelinRemoteImageRules.shouldShowFallbackForLoadState(isEmpty = true, isLoading = false, isError = false))
        assertTrue(KelinRemoteImageRules.shouldShowFallbackForLoadState(isEmpty = false, isLoading = true, isError = false))
        assertTrue(KelinRemoteImageRules.shouldShowFallbackForLoadState(isEmpty = false, isLoading = false, isError = true))
        assertFalse(KelinRemoteImageRules.shouldShowFallbackForLoadState(isEmpty = false, isLoading = false, isError = false))
    }

    @Test
    fun publicStorageUrlsLoadWithoutBearerWhenApiOriginDiffers() {
        val apiBase = URI("https://api.kelin.app")
        val storageUrl = "https://bucket.r2.cloudflarestorage.com/visit-cards/token.jpg?X-Amz-Signature=123"

        assertFalse(KelinRemoteImageRules.shouldAttachBearer(storageUrl, apiBase))
        assertTrue(
            KelinRemoteImageRules.buildHeaders(
                normalizedUrl = storageUrl,
                bearerToken = "secret-jwt",
                apiBaseUri = apiBase,
            ).isEmpty(),
        )
    }

    @Test
    fun sameOriginApiUrlsAttachBearerHeader() {
        val apiBase = URI("https://api.kelin.app")
        val sameOriginUrl = "https://api.kelin.app:443/api/v1/media/avatar.jpg"

        assertTrue(KelinRemoteImageRules.shouldAttachBearer(sameOriginUrl, apiBase))
        assertEquals(
            mapOf("Authorization" to "Bearer secret-jwt"),
            KelinRemoteImageRules.buildHeaders(
                normalizedUrl = sameOriginUrl,
                bearerToken = "  secret-jwt  ",
                apiBaseUri = apiBase,
            ),
        )
    }

    @Test
    fun differentPortDoesNotAttachBearerAndBlankTokenProducesNoHeaders() {
        val apiBase = URI("http://10.0.2.2:8000")
        assertFalse(KelinRemoteImageRules.shouldAttachBearer("http://10.0.2.2:9000/img.jpg", apiBase))
        assertTrue(
            KelinRemoteImageRules.buildHeaders(
                normalizedUrl = "http://10.0.2.2:8000/img.jpg",
                bearerToken = "   ",
                apiBaseUri = apiBase,
            ).isEmpty(),
        )
        assertEquals(
            mapOf("Authorization" to "Bearer explicit-token"),
            KelinRemoteImageRules.buildHeaders(
                normalizedUrl = "https://api.kelin.app/protected.jpg",
                bearerToken = "explicit-token",
                apiBaseUri = null,
            ),
        )
    }

    @Test
    fun gradleUsesCoil3WithoutGlideAndAllTargetScreensWireKelinRemoteImage() {
        val toml = repoFile("gradle/libs.versions.toml").readText()
        val gradle = repoFile("app/build.gradle.kts").readText()

        assertTrue(toml.contains("io.coil-kt.coil3"))
        assertTrue(toml.contains("coil-compose"))
        assertTrue(toml.contains("coil-network-okhttp"))
        assertFalse(toml.lowercase().contains("glide"))
        assertTrue(gradle.contains("libs.coil.compose"))
        assertTrue(gradle.contains("libs.coil.network.okhttp"))
        assertFalse(gradle.lowercase().contains("glide"))

        val screens = listOf(
            "app/src/main/java/com/kelin/app/feature/ask/AskHistoryAndReviewScreens.kt",
            "app/src/main/java/com/kelin/app/feature/spiritchat/SpiritChatComponents.kt",
            "app/src/main/java/com/kelin/app/feature/ownspirit/OwnSpiritScreen.kt",
            "app/src/main/java/com/kelin/app/feature/social/FootprintsScreen.kt",
            "app/src/main/java/com/kelin/app/feature/room/RoomMoreMenuSheet.kt",
        )
        screens.forEach { path ->
            val content = repoFile(path).readText()
            assertTrue("Expected $path to use KelinRemoteImage", content.contains("KelinRemoteImage("))
        }
        assertFalse(
            repoFile("app/src/main/java/com/kelin/app/feature/room/RoomMoreMenuSheet.kt")
                .readText()
                .contains("HttpURLConnection"),
        )
    }

    private fun repoFile(relative: String): File {
        val start = File(requireNotNull(System.getProperty("user.dir")))
        generateSequence(start) { it.parentFile }.take(5).forEach { dir ->
            val candidate = File(dir, relative)
            if (candidate.isFile) return candidate
        }
        error("missing $relative from ${start.absolutePath}")
    }
}
