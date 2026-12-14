package com.kelin.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.compose.SubcomposeAsyncImage
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageRequest
import coil3.request.crossfade
import java.net.URI

/**
 * Shared Coil-backed remote image component for Kelin avatars and visit-card tokens.
 *
 * - Blank or non-HTTP(S) URLs bypass network loading and render [placeholder] directly.
 * - Loading and error states fall back cleanly to [placeholder] / [error].
 * - Public storage URLs load directly (matching iOS `AsyncImage` / `URLSession.shared`);
 *   when [bearerToken] is provided, `Authorization: Bearer` is attached according to
 *   [KelinRemoteImageRules.buildHeaders].
 */
@Composable
fun KelinRemoteImage(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    bearerToken: String? = null,
    apiBaseUri: URI? = null,
    crossfade: Boolean = true,
    placeholder: @Composable () -> Unit,
    error: @Composable () -> Unit = placeholder,
) {
    val normalizedUrl = remember(url) { KelinRemoteImageRules.normalizeUrl(url) }
    if (normalizedUrl == null) {
        Box(
            modifier = modifier,
            contentAlignment = Alignment.Center,
        ) {
            placeholder()
        }
        return
    }

    val context = LocalContext.current
    val headers = remember(normalizedUrl, bearerToken, apiBaseUri) {
        KelinRemoteImageRules.buildHeaders(
            normalizedUrl = normalizedUrl,
            bearerToken = bearerToken,
            apiBaseUri = apiBaseUri,
        )
    }
    val request = remember(context, normalizedUrl, headers, crossfade) {
        ImageRequest.Builder(context)
            .data(normalizedUrl)
            .crossfade(crossfade)
            .apply {
                if (headers.isNotEmpty()) {
                    val networkHeaders = NetworkHeaders.Builder().apply {
                        headers.forEach { (key, value) -> set(key, value) }
                    }.build()
                    httpHeaders(networkHeaders)
                }
            }
            .build()
    }

    SubcomposeAsyncImage(
        model = request,
        contentDescription = contentDescription,
        contentScale = contentScale,
        modifier = modifier,
        loading = { placeholder() },
        error = { error() },
    )
}
