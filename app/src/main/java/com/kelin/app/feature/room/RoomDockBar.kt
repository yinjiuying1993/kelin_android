package com.kelin.app.feature.room

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import com.kelin.app.domain.model.RoomDockAction
import com.kelin.app.domain.model.RoomUserIntent
import com.kelin.app.domain.rules.RoomDockIntentRules
import com.kelin.app.domain.rules.RoomPresenceRules
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography
import com.kelin.app.ui.theme.kelinStandardContentWidth

object RoomDockTags {
    const val BAR = "room_dock_bar"
    const val PRIMARY = "room_dock_primary"
    const val CRAFT = "room_dock_craft"
    const val ASK = "room_dock_ask"
    const val WIZARD = "room_dock_wizard"
}

/**
 * Bottom dock: primary CTA + craft/ask/wizard tabs.
 * Clicks only emit [RoomUserIntent]; never adjust vitality.
 */
@Composable
fun RoomDockBar(
    primaryAction: RoomDockAction,
    onIntent: (RoomUserIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .kelinStandardContentWidth()
            .height(KelinSize.roomActionDockHeight)
            .padding(horizontal = KelinSpacing.pageHorizontal)
            .background(
                color = KelinColor.surfacePrimary.copy(alpha = 0.95f),
                shape = RoundedCornerShape(KelinRadius.large),
            )
            .testTag(RoomDockTags.BAR),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        DockItem(
            title = RoomPresenceRules.dockActionTitle(primaryAction),
            tag = RoomDockTags.PRIMARY,
            onClick = { onIntent(RoomDockIntentRules.intentForPrimary(primaryAction)) },
            modifier = Modifier.weight(1f),
        )
        DockItem(
            title = "传艺",
            tag = RoomDockTags.CRAFT,
            onClick = { onIntent(RoomUserIntent.OpenCraft) },
            modifier = Modifier.weight(1f),
        )
        DockItem(
            title = "问艺",
            tag = RoomDockTags.ASK,
            onClick = { onIntent(RoomUserIntent.OpenAsk) },
            modifier = Modifier.weight(1f),
        )
        DockItem(
            title = "巫师",
            tag = RoomDockTags.WIZARD,
            onClick = { onIntent(RoomUserIntent.OpenWizard) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun DockItem(
    title: String,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(KelinSize.minimumTouchTarget)
            .clickable(onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = title,
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.label.size,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}
