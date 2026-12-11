package com.kelin.app.ui.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object KelinWidthTags {
    const val CONSTRAINED_HOST = "kelin_constrained_host"
    const val STANDARD_CONTENT = "kelin_standard_content"
}

/**
 * Center content and cap host width on large screens
 * (iOS: min(screen, referenceCanvas + 24)).
 */
@Composable
fun KelinConstrainedContentWidth(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val hostWidth = KelinWidthRules.constrainedHostWidth(maxWidth.value).dp
        Box(
            modifier = Modifier
                .widthIn(max = hostWidth)
                .fillMaxWidth()
                .fillMaxHeight()
                .testTag(KelinWidthTags.CONSTRAINED_HOST),
            contentAlignment = Alignment.TopCenter,
        ) {
            content()
        }
    }
}

/** Cap a child (Dock / cards) to standardContentWidth inside the host. */
fun Modifier.kelinStandardContentWidth(
    maxWidth: Dp = KelinLayout.standardContentWidth,
): Modifier =
    this
        .fillMaxWidth()
        .widthIn(max = maxWidth)
        .testTag(KelinWidthTags.STANDARD_CONTENT)
