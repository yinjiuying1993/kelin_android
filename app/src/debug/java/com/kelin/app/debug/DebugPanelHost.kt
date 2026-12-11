package com.kelin.app.debug

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
 * It shows the build environment and does not edit vitality or call providers.
 */
@Composable
fun DebugPanelHost(
    environment: String,
    modifier: Modifier = Modifier,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    var demoOpen by remember { mutableStateOf(false) }
    var navigationDemoOpen by remember { mutableStateOf(false) }
    var chatDemoOpen by remember { mutableStateOf(false) }
    var memoryDemoOpen by remember { mutableStateOf(false) }
    var roomDemoOpen by remember { mutableStateOf(false) }
    var wizardDemoOpen by remember { mutableStateOf(false) }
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
                TextButton(onClick = { demoOpen = true }) { Text("协议与孵化 Mock") }
                TextButton(onClick = { navigationDemoOpen = true }) { Text("四 Tab 导航 Mock") }
                TextButton(onClick = { chatDemoOpen = true }) { Text("普通对话 Mock") }
                TextButton(onClick = { memoryDemoOpen = true }) { Text("记忆 Mock") }
                TextButton(onClick = { roomDemoOpen = true }) { Text("房间呈现 Mock") }
                TextButton(onClick = { wizardDemoOpen = true }) { Text("巫师 Mock") }
            }
        }
    }
    if (demoOpen) HatchMockDemo(onClose = { demoOpen = false })
    if (navigationDemoOpen) NavigationMockDemo(onClose = { navigationDemoOpen = false })
    if (chatDemoOpen) NavigationMockDemo(onClose = { chatDemoOpen = false }, withChat = true)
    if (memoryDemoOpen) NavigationMockDemo(onClose = { memoryDemoOpen = false }, withMemories = true)
    if (roomDemoOpen) RoomPresentationMock(onClose = { roomDemoOpen = false })
    if (wizardDemoOpen) NavigationMockDemo(onClose = { wizardDemoOpen = false }, withWizard = true)
}
