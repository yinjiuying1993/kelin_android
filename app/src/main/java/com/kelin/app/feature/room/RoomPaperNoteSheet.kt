package com.kelin.app.feature.room

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelin.app.domain.model.RoomLetter
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography

object RoomPaperNoteSheetTags {
    const val SHEET: String = "room_paper_note_sheet"
    const val CLOSE: String = "room_paper_note_close"
    const val FOLD_AWAY: String = "room_paper_note_fold_away"
}

/**
 * Paper note modal sheet matching iOS `RoomPaperNoteSheet`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RoomPaperNoteSheet(
    letter: RoomLetter?,
    onDismiss: () -> Unit,
) {
    val resolved = RoomHomeRules.sheetFallbackLetter(letter)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = KelinColor.backgroundBase,
        contentColor = KelinColor.textPrimary,
        scrimColor = KelinColor.backgroundEdge.copy(alpha = 0.65f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = KelinSpacing.pageHorizontal)
                .padding(bottom = KelinSpacing.section)
                .testTag(RoomPaperNoteSheetTags.SHEET),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "字条",
                    color = KelinColor.textPrimary,
                    fontSize = KelinTypography.cardTitle.size,
                    fontWeight = FontWeight.SemiBold,
                )
                Box(
                    modifier = Modifier
                        .size(KelinSize.minimumTouchTarget)
                        .clip(CircleShape)
                        .background(KelinColor.surfaceSecondary.copy(alpha = 0.7f))
                        .border(1.dp, Color.White.copy(alpha = 0.06f), CircleShape)
                        .clickable(role = Role.Button, onClick = onDismiss)
                        .testTag(RoomPaperNoteSheetTags.CLOSE),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "✕",
                        color = KelinColor.textSecondary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            Spacer(modifier = Modifier.height(KelinSpacing.standard))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(KelinRadius.small))
                    .background(KelinColor.surfaceSecondary.copy(alpha = 0.60f))
                    .border(1.dp, KelinColor.borderSubtle, RoundedCornerShape(KelinRadius.small))
                    .padding(KelinSpacing.compact),
            ) {
                Text(
                    text = resolved.displayTitle,
                    color = KelinColor.textPrimary,
                    fontSize = KelinTypography.body.size,
                    lineHeight = KelinTypography.body.lineHeight,
                )
            }

            Spacer(modifier = Modifier.height(KelinSpacing.section))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                Box(
                    modifier = Modifier
                        .heightIn(min = KelinSize.minimumTouchTarget)
                        .clip(RoundedCornerShape(KelinRadius.small))
                        .background(KelinColor.accentSurface)
                        .clickable(role = Role.Button, onClick = onDismiss)
                        .padding(horizontal = KelinSpacing.standard, vertical = KelinSpacing.small)
                        .testTag(RoomPaperNoteSheetTags.FOLD_AWAY),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "收起折好",
                        color = KelinColor.accent,
                        fontSize = KelinTypography.label.size,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}
