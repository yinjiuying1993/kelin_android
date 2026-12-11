package com.kelin.app.feature.room

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.kelin.app.domain.model.RoomMoreMenuModel
import com.kelin.app.domain.model.RoomMoreMenuRow
import com.kelin.app.domain.model.RoomUserIntent
import com.kelin.app.domain.rules.RoomMoreMenuRules
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography

object RoomMoreMenuTags {
    const val SHEET = "room_more_menu"
    const val DISMISS = "room_more_dismiss"
    fun row(destination: String): String = "room_more_row_$destination"
}

@Composable
fun RoomMoreMenuSheet(
    model: RoomMoreMenuModel,
    onIntent: (RoomUserIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxSize()
            .background(KelinColor.backgroundEdge.copy(alpha = 0.65f))
            .testTag(RoomMoreMenuTags.SHEET),
    ) {
        Spacer(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clickable { onIntent(RoomUserIntent.DismissMoreMenu) }
                .testTag(RoomMoreMenuTags.DISMISS),
        )
        Column(
            modifier = Modifier
                .width(RoomMoreMenuModel.DRAWER_WIDTH_DP.dp)
                .fillMaxHeight()
                .background(KelinColor.surfaceSecondary.copy(alpha = 0.96f))
                .padding(
                    horizontal = KelinSpacing.pageHorizontal,
                    vertical = KelinSpacing.section,
                ),
        ) {
            Text(
                text = "房间名录",
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.secondary.size,
            )
            Spacer(modifier = Modifier.height(KelinSpacing.small))
            Text(
                text = model.spiritName,
                color = KelinColor.textPrimary,
                fontSize = KelinTypography.pageTitle.size,
            )
            Text(
                text = "${model.stageTitle} · ${model.companionDayText}",
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.label.size,
            )
            Spacer(modifier = Modifier.height(KelinSpacing.section))
            model.rows.forEach { row ->
                MoreMenuRow(
                    row = row,
                    onClick = {
                        onIntent(RoomMoreMenuRules.intentFor(row.destination))
                    },
                )
                Spacer(modifier = Modifier.height(KelinSpacing.compact))
            }
        }
    }
}

@Composable
private fun MoreMenuRow(
    row: RoomMoreMenuRow,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(RoomMoreMenuTags.row(row.destination.name.lowercase()))
            .padding(vertical = KelinSpacing.small),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.Start,
    ) {
        Text(
            text = row.title,
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.body.size,
        )
        Text(
            text = row.subtitle,
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.label.size,
        )
    }
}
