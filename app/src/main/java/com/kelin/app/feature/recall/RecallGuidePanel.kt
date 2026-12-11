package com.kelin.app.feature.recall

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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.kelin.app.domain.rules.RecallPresentationRules
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography

object RecallGuideTags {
    const val PANEL = "recall_guide_panel"
    const val TITLE = "recall_guide_title"
    const val MESSAGE = "recall_guide_message"
    const val FOOD_BUTTON = "recall_food_button"
}

@Composable
fun RecallGuidePanel(
    title: String = RecallPresentationRules.title,
    message: String = RecallPresentationRules.message,
    foodButton: String = RecallPresentationRules.foodButton,
    canSubmit: Boolean,
    onSubmitFood: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(KelinRadius.standard))
            .background(KelinColor.surfacePrimary)
            .padding(KelinSpacing.standard)
            .testTag(RecallGuideTags.PANEL),
        verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
    ) {
        Text(
            text = title,
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.cardTitle.size,
            modifier = Modifier.testTag(RecallGuideTags.TITLE),
        )
        Text(
            text = message,
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.body.size,
            modifier = Modifier.testTag(RecallGuideTags.MESSAGE),
        )
        Text(
            text = foodButton,
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.label.size,
            modifier = Modifier
                .alpha(if (canSubmit) 1f else 0.4f)
                .clip(RoundedCornerShape(KelinRadius.small))
                .background(KelinColor.accent.copy(alpha = if (canSubmit) 0.9f else 0.35f))
                .clickable(enabled = canSubmit, onClick = onSubmitFood)
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag(RecallGuideTags.FOOD_BUTTON),
        )
    }
}
