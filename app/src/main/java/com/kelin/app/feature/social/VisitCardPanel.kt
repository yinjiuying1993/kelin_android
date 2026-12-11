package com.kelin.app.feature.social

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.kelin.app.domain.model.VisitCardRow
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography

object VisitCardPanelTags {
    const val PANEL = "visit_card_panel"
    const val EMPTY = "visit_card_empty"
    const val LETTER = "visit_card_letter"
    const val REPLY = "visit_card_reply"
    const val SEND = "visit_card_reply_send"
}

@Composable
fun VisitCardPanel(
    cards: List<VisitCardRow>,
    emptyCopy: String?,
    letterText: String,
    replyDraft: String,
    onReplyChange: (String) -> Unit,
    canReply: Boolean,
    onOpen: (VisitCardRow) -> Unit,
    onReply: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(KelinRadius.standard))
            .background(KelinColor.surfacePrimary)
            .padding(KelinSpacing.standard)
            .testTag(VisitCardPanelTags.PANEL),
        verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
    ) {
        if (emptyCopy != null) {
            Text(
                text = emptyCopy,
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.body.size,
                modifier = Modifier.testTag(VisitCardPanelTags.EMPTY),
            )
        }
        for (card in cards) {
            Text(
                text = card.peer.title,
                color = KelinColor.textPrimary,
                fontSize = KelinTypography.body.size,
                modifier = Modifier.clickable { onOpen(card) },
            )
        }
        if (letterText.isNotEmpty()) {
            Text(
                text = letterText,
                color = KelinColor.textPrimary,
                fontSize = KelinTypography.body.size,
                modifier = Modifier.testTag(VisitCardPanelTags.LETTER),
            )
        }
        if (canReply) {
            OutlinedTextField(
                value = replyDraft,
                onValueChange = onReplyChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(VisitCardPanelTags.REPLY),
                singleLine = false,
            )
            Text(
                text = "回复",
                color = KelinColor.textPrimary,
                fontSize = KelinTypography.label.size,
                modifier = Modifier
                    .clip(RoundedCornerShape(KelinRadius.small))
                    .background(KelinColor.accent)
                    .clickable(onClick = onReply)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag(VisitCardPanelTags.SEND),
            )
        }
    }
}
