package com.kelin.app.feature.craft

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinSpacing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
internal fun CraftRedeemScreen(
    model: CraftRedeemModel,
    scope: CoroutineScope,
    offline: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var tick by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    LaunchedEffect(model) {
        model.isOffline = offline
        loading = true
        model.load()
        loading = false
        tick++
    }
    LaunchedEffect(offline) { model.isOffline = offline }
    BackHandler(onBack = onBack)
    tick

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(KelinColor.backgroundBase)
            .padding(KelinSpacing.pageHorizontal)
            .testTag("craft_redeem"),
        verticalArrangement = Arrangement.spacedBy(KelinSpacing.standard),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text(CraftRedeemPresentation.BACK) }
            Text(
                CraftRedeemPresentation.PAGE_TITLE,
                style = MaterialTheme.typography.titleLarge,
                color = KelinColor.textPrimary,
                modifier = Modifier.weight(1f),
            )
        }
        when {
            loading && model.status == null && model.loadError == null -> {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
            }
            model.loadError != null -> {
                val copy = ErrorCopy.app(requireNotNull(model.loadError))
                Text(copy.title, color = KelinColor.textPrimary)
                Text(copy.message, color = KelinColor.textSecondary)
                TextButton(onClick = {
                    scope.launch {
                        loading = true
                        model.load()
                        loading = false
                        tick++
                    }
                }) { Text(CraftRedeemPresentation.RETRY) }
            }
            else -> {
                model.statusMessage?.let { Text(it, color = KelinColor.textPrimary) }
                val treasury = model.treasury
                Text(
                    "${treasury.points} ${CraftHomePresentation.POINTS_UNIT}",
                    style = MaterialTheme.typography.headlineMedium,
                    color = KelinColor.textPrimary,
                )
                Text(
                    CraftHomePresentation.redeemGapLine(treasury.redeemGap),
                    color = KelinColor.accentCold,
                )
                LinearProgressIndicator(
                    progress = { CraftHomePresentation.treasuryProgress(treasury) },
                    modifier = Modifier.fillMaxWidth(),
                    color = KelinColor.accent,
                    trackColor = KelinColor.surfaceSecondary,
                )
                Text("状态：${model.statusLabel}", color = KelinColor.textSecondary)
                Text(CraftRedeemPresentation.DOLL_HINT, color = KelinColor.textSecondary)
                Button(
                    onClick = { /* Contact is a server-side handoff placeholder, matching iOS. */ },
                    enabled = model.isEligibleForContact && !model.hasCompletedRedeem,
                    modifier = Modifier.fillMaxWidth().testTag("craft_redeem_contact"),
                ) {
                    Text(model.contactTitle)
                }
            }
        }
    }
}
