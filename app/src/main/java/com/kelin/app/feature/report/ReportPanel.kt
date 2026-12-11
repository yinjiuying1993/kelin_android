package com.kelin.app.feature.report

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.kelin.app.domain.model.ReportCard
import com.kelin.app.domain.rules.ReportRules
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography

object ReportPanelTags {
    const val PANEL = "report_panel"
    const val EMPTY = "report_empty"
    const val TITLE = "report_title"
    const val LINE = "report_line"
    const val REQUEST_LINE = "report_request_line"
}

@Composable
fun ReportPanel(
    emptyCopy: String?,
    card: ReportCard?,
    canRequestLine: Boolean,
    onRequestLine: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(KelinRadius.standard))
            .background(KelinColor.surfacePrimary)
            .padding(KelinSpacing.standard)
            .testTag(ReportPanelTags.PANEL),
        verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
    ) {
        if (emptyCopy != null) {
            Text(
                text = emptyCopy,
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.body.size,
                modifier = Modifier.testTag(ReportPanelTags.EMPTY),
            )
        }
        if (card != null && emptyCopy == null) {
            Text(
                text = card.title,
                color = KelinColor.textPrimary,
                fontSize = KelinTypography.cardTitle.size,
                modifier = Modifier.testTag(ReportPanelTags.TITLE),
            )
            for (memory in card.topMemories) {
                Text(
                    text = ReportRules.memoryLine(memory),
                    color = KelinColor.textSecondary,
                    fontSize = KelinTypography.body.size,
                )
            }
            if (card.line != null) {
                Text(
                    text = card.line,
                    color = KelinColor.textPrimary,
                    fontSize = KelinTypography.body.size,
                    modifier = Modifier.testTag(ReportPanelTags.LINE),
                )
            }
        }
        if (canRequestLine) {
            Text(
                text = "补上这一句",
                color = KelinColor.textPrimary,
                fontSize = KelinTypography.label.size,
                modifier = Modifier
                    .clip(RoundedCornerShape(KelinRadius.small))
                    .background(KelinColor.accent)
                    .clickable(onClick = onRequestLine)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag(ReportPanelTags.REQUEST_LINE),
            )
        }
    }
}
