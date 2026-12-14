package com.kelin.app.ui.components

import java.net.URI

enum class RemoteImageDecision {
    LOAD_REMOTE,
    SHOW_FALLBACK,
}

/**
 * Pure JVM decision rules for [KelinRemoteImage] URL validation, placeholder fallback,
 * and optional Bearer header attachment.
 *
 * Aligns with iOS behavior: public avatar/token URLs (e.g. Supabase Storage / R2 / CDN)
 * are fetched directly without an Authorization header; Bearer is only attached when a
 * caller explicitly provides a token for a matching API origin (or without an origin filter).
 */
object KelinRemoteImageRules {
    private const val HEADER_AUTHORIZATION = "Authorization"

    fun normalizeUrl(rawUrl: String?): String? {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val parsed = runCatching { URI(trimmed) }.getOrNull() ?: return null
        val scheme = parsed.scheme?.lowercase() ?: return null
        if (scheme != "http" && scheme != "https") return null
        if (parsed.host.isNullOrBlank()) return null
        return trimmed
    }

    fun decision(
        rawUrl: String?,
        hasLocalOverride: Boolean = false,
        pendingRestoreDefault: Boolean = false,
    ): RemoteImageDecision {
        if (hasLocalOverride || pendingRestoreDefault) {
            return RemoteImageDecision.SHOW_FALLBACK
        }
        return if (normalizeUrl(rawUrl) != null) {
            RemoteImageDecision.LOAD_REMOTE
        } else {
            RemoteImageDecision.SHOW_FALLBACK
        }
    }

    fun shouldAttachBearer(normalizedUrl: String, apiBaseUri: URI?): Boolean {
        if (apiBaseUri == null) return true
        val target = runCatching { URI(normalizedUrl) }.getOrNull() ?: return false
        val targetScheme = target.scheme?.lowercase() ?: return false
        val baseScheme = apiBaseUri.scheme?.lowercase() ?: return false
        if (targetScheme != baseScheme) return false
        val targetHost = target.host?.lowercase() ?: return false
        val baseHost = apiBaseUri.host?.lowercase() ?: return false
        if (targetHost != baseHost) return false
        return effectivePort(targetScheme, target.port) == effectivePort(baseScheme, apiBaseUri.port)
    }

    fun buildHeaders(
        normalizedUrl: String,
        bearerToken: String?,
        apiBaseUri: URI? = null,
    ): Map<String, String> {
        val token = bearerToken?.trim().orEmpty()
        if (token.isEmpty()) return emptyMap()
        if (!shouldAttachBearer(normalizedUrl, apiBaseUri)) return emptyMap()
        return mapOf(HEADER_AUTHORIZATION to "Bearer $token")
    }

    fun shouldShowFallbackForLoadState(
        isEmpty: Boolean,
        isLoading: Boolean,
        isError: Boolean,
    ): Boolean = isEmpty || isLoading || isError

    private fun effectivePort(scheme: String, port: Int): Int = when {
        port > 0 -> port
        scheme == "https" -> 443
        scheme == "http" -> 80
        else -> port
    }
}
