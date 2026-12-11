package com.kelin.app.debug

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Release has no debug panel (A10-T02).
 */
@Composable
@Suppress("UNUSED_PARAMETER")
fun DebugPanelHost(
    environment: String,
    modifier: Modifier = Modifier,
) = Unit
