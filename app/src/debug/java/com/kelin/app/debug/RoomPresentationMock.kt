package com.kelin.app.debug

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kelin.app.core.error.RoomErrorCopy
import com.kelin.app.domain.model.PresenceStatus
import com.kelin.app.domain.model.RoomFourPiece
import com.kelin.app.domain.model.RoomHostUiState
import com.kelin.app.domain.model.RoomSceneModel
import com.kelin.app.domain.model.SpiritStatus
import com.kelin.app.domain.model.StageImageKey
import com.kelin.app.domain.rules.OfflinePresentationRules
import com.kelin.app.domain.rules.RoomPresenceRules
import com.kelin.app.domain.rules.RoomSceneRules
import com.kelin.app.feature.room.RoomHostScreen

/** Presentation-only examples for states the current wire shape cannot represent. */
@Composable
internal fun RoomPresentationMock(onClose: () -> Unit) {
    var status by remember { mutableStateOf(SpiritStatus.HOME) }
    var stage by remember { mutableStateOf<StageImageKey?>(StageImageKey.WHELP_IMAGE) }
    var offline by remember { mutableStateOf(false) }
    val letter = RoomSceneRules.primaryLetter(when (status) {
        SpiritStatus.HOME -> "promise_due"
        SpiritStatus.STUDY -> "study_pact"
        SpiritStatus.AWAY -> "away_visit"
        SpiritStatus.LOST -> "lost_recall"
    })
    val scene = RoomSceneModel(
        primaryState = status,
        isOffline = offline,
        title = RoomPresenceRules.title(status, "演示精灵"),
        statusText = RoomPresenceRules.fallbackStatusText(status),
        offlineBannerText = OfflinePresentationRules.bannerText(offline),
        letter = letter,
        spiritVisible = RoomPresenceRules.spiritVisible(status),
        primaryDockAction = RoomPresenceRules.primaryDockAction(status, offline),
        stageImageName = if (stage == null) "" else RoomSceneRules.stageImageName(stage),
    )
    val fourPiece = stage?.let {
        RoomFourPiece(
            snapshotVersion = 1,
            stageImageKey = it,
            emotionLabel = "好奇".takeIf { status == SpiritStatus.HOME },
            letter = letter,
            textStatus = scene.statusText,
            status = if (status == SpiritStatus.HOME) PresenceStatus.HOME else PresenceStatus.AWAY,
        )
    }
    val uiState = if (offline) RoomHostUiState.Offline(scene, fourPiece, RoomErrorCopy.offline)
    else RoomHostUiState.Ready(scene, fourPiece)

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding()) {
                Row {
                    TextButton(onClick = onClose) { Text("关闭房间 Mock") }
                    TextButton(onClick = { offline = !offline }) { Text(if (offline) "恢复连接" else "模拟断线") }
                }
                MockChoices(
                    listOf("在家" to SpiritStatus.HOME, "学习" to SpiritStatus.STUDY,
                        "出门" to SpiritStatus.AWAY, "走丢" to SpiritStatus.LOST),
                    status,
                ) { status = it }
                MockChoices(
                    listOf("幼灵" to StageImageKey.WHELP_IMAGE, "成形" to StageImageKey.FORMED_IMAGE,
                        "觉醒" to StageImageKey.AWAKE_IMAGE, "缺图回退" to null),
                    stage,
                ) { stage = it }
                RoomHostScreen(uiState, modifier = Modifier.weight(1f), onRetry = { offline = false })
            }
        }
    }
}

@Composable
private fun <T> MockChoices(options: List<Pair<String, T>>, selected: T, onSelect: (T) -> Unit) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (title, value) ->
            FilterChip(selected = selected == value, onClick = { onSelect(value) }, label = { Text(title) })
        }
    }
}
