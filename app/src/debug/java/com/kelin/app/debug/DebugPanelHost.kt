package com.kelin.app.debug

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

object DebugPanelTags {
    const val ENTRY = "debug_panel_entry"
    const val PANEL = "debug_panel"
}

/**
 * Debug-only panel. The release source set replaces this with an empty host.
 * It shows the build environment only and never drives Room UI with fake/mock data.
 */
@Composable
fun DebugPanelHost(
    environment: String,
    modifier: Modifier = Modifier,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val lines = DebugPanelGate.lines(environment, isDebugBuild = true)
    Column(modifier = modifier.padding(12.dp)) {
        Text(
            text = "调试",
            modifier = Modifier
                .clickable { open = !open }
                .testTag(DebugPanelTags.ENTRY),
        )
        if (open) {
            Column(Modifier.testTag(DebugPanelTags.PANEL)) {
                lines.forEach { line ->
                    Text(text = line)
                }
            }
        }
    }
}
