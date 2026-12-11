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
import com.kelin.app.domain.model.Friend
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography

object FriendPanelTags {
    const val PANEL = "friend_panel"
    const val EMPTY = "friend_empty"
    const val LIST = "friend_list"
    const val DRAFT = "friend_invite_draft"
    const val ADD = "friend_add"
    const val DETAIL_TITLE = "friend_detail_title"
    const val DETAIL_LINE = "friend_detail_line"
}

@Composable
fun FriendPanel(
    friends: List<Friend>,
    emptyCopy: String?,
    draftInviteCode: String,
    onDraftChange: (String) -> Unit,
    canAdd: Boolean,
    onAdd: () -> Unit,
    selectedTitle: String?,
    selectedProfileLine: String?,
    onSelect: (Friend) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(KelinRadius.standard))
            .background(KelinColor.surfacePrimary)
            .padding(KelinSpacing.standard)
            .testTag(FriendPanelTags.PANEL),
        verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
    ) {
        if (emptyCopy != null) {
            Text(
                text = emptyCopy,
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.body.size,
                modifier = Modifier.testTag(FriendPanelTags.EMPTY),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag(FriendPanelTags.LIST),
            verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
        ) {
            for (friend in friends) {
                Text(
                    text = friend.spirit.title,
                    color = KelinColor.textPrimary,
                    fontSize = KelinTypography.body.size,
                    modifier = Modifier.clickable { onSelect(friend) },
                )
            }
        }
        if (selectedTitle != null && selectedProfileLine != null) {
            Text(
                text = selectedTitle,
                color = KelinColor.textPrimary,
                fontSize = KelinTypography.cardTitle.size,
                modifier = Modifier.testTag(FriendPanelTags.DETAIL_TITLE),
            )
            Text(
                text = selectedProfileLine,
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.body.size,
                modifier = Modifier.testTag(FriendPanelTags.DETAIL_LINE),
            )
        }
        OutlinedTextField(
            value = draftInviteCode,
            onValueChange = onDraftChange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(FriendPanelTags.DRAFT),
            singleLine = true,
        )
        Text(
            text = "加入",
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.label.size,
            modifier = Modifier
                .clip(RoundedCornerShape(KelinRadius.small))
                .background(KelinColor.accent.copy(alpha = if (canAdd) 0.9f else 0.35f))
                .clickable(enabled = canAdd, onClick = onAdd)
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag(FriendPanelTags.ADD),
        )
    }
}
