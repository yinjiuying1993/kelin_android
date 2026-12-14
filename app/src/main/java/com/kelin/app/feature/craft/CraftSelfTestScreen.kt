package com.kelin.app.feature.craft

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.kelin.app.domain.model.CraftSelfTestLine
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinSpacing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
internal fun CraftSelfTestScreen(
    model: CraftSelfTestModel,
    scope: CoroutineScope,
    offline: Boolean,
    onBack: () -> Unit,
    onFinish: () -> Unit,
    onTune: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var tick by remember { mutableIntStateOf(0) }
    var draft by remember { mutableStateOf("") }
    LaunchedEffect(model) {
        model.isOffline = offline
        model.begin()
        tick++
    }
    LaunchedEffect(offline) { model.isOffline = offline }
    BackHandler(onBack = onBack)
    tick

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(KelinColor.backgroundBase)
            .imePadding()
            .testTag("craft_self_test"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = KelinSpacing.pageHorizontal, vertical = KelinSpacing.small),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TextButton(onClick = onBack) { Text(CraftSelfTestPresentation.BACK) }
            Text(
                CraftSelfTestPresentation.PAGE_TITLE,
                style = MaterialTheme.typography.titleLarge,
                color = KelinColor.textPrimary,
                modifier = Modifier.weight(1f),
            )
        }
        model.statusMessage?.let {
            Text(
                it,
                color = KelinColor.textPrimary,
                modifier = Modifier
                    .padding(horizontal = KelinSpacing.pageHorizontal)
                    .padding(bottom = KelinSpacing.small)
                    .testTag("craft_self_test_status"),
            )
        }
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = KelinSpacing.pageHorizontal),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(model.lines) { line ->
                when (line) {
                    is CraftSelfTestLine.User -> Text("我：${line.text}", color = KelinColor.textPrimary)
                    is CraftSelfTestLine.Reply -> Text("它：${line.text}", color = KelinColor.textSecondary)
                }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(KelinSpacing.pageHorizontal)
                .padding(bottom = KelinSpacing.standard),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                enabled = !model.inputDisabled && !offline,
                placeholder = { Text(CraftSelfTestPresentation.PLACEHOLDER) },
                modifier = Modifier.fillMaxWidth().testTag("craft_self_test_input"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        scope.launch {
                            model.send(draft)
                            draft = ""
                            tick++
                        }
                    },
                    enabled = !model.inputDisabled && !offline && draft.isNotBlank(),
                    modifier = Modifier.testTag("craft_self_test_send"),
                ) { Text(CraftSelfTestPresentation.SEND) }
                TextButton(
                    onClick = {
                        scope.launch {
                            model.restart()
                            draft = ""
                            tick++
                        }
                    },
                    modifier = Modifier.testTag("craft_self_test_clear"),
                ) { Text(CraftSelfTestPresentation.CLEAR) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onFinish) { Text(CraftSelfTestPresentation.FINISH) }
                TextButton(onClick = onTune) { Text(CraftSelfTestPresentation.TUNE) }
            }
        }
    }
}
