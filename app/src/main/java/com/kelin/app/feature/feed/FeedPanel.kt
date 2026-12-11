package com.kelin.app.feature.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.kelin.app.domain.model.FeedEmotionKind
import com.kelin.app.domain.model.FeedKind
import com.kelin.app.domain.model.QuotaChipModel
import com.kelin.app.domain.rules.FeedPresentationRules
import com.kelin.app.domain.rules.FeedSubmissionRules
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography

object FeedPanelTags {
    const val PANEL = "feed_panel"
    const val FOOD_QUOTA = "feed_quota_food"
    const val KNOWLEDGE_QUOTA = "feed_quota_knowledge"
    const val EMOTION_QUOTA = "feed_quota_emotion"
    const val FOOD_BUTTON = "feed_submit_food"
    const val KNOWLEDGE_BUTTON = "feed_submit_knowledge"
    const val EMOTION_BUTTON = "feed_submit_emotion"
}

@Composable
fun FeedPanel(
    foodQuota: QuotaChipModel?,
    knowledgeQuota: QuotaChipModel?,
    emotionQuota: QuotaChipModel?,
    knowledgeDraft: String,
    onKnowledgeDraftChange: (String) -> Unit,
    emotionKind: FeedEmotionKind?,
    onEmotionKindChange: (FeedEmotionKind) -> Unit,
    emotionNote: String,
    onEmotionNoteChange: (String) -> Unit,
    canSubmitFood: Boolean,
    canSubmitKnowledge: Boolean,
    canSubmitEmotion: Boolean,
    onSubmitFood: () -> Unit,
    onSubmitKnowledge: () -> Unit,
    onSubmitEmotion: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(KelinRadius.standard))
            .background(KelinColor.surfacePrimary)
            .padding(KelinSpacing.standard)
            .testTag(FeedPanelTags.PANEL),
        verticalArrangement = Arrangement.spacedBy(KelinSpacing.standard),
    ) {
        FeedKindSection(
            kind = FeedKind.FOOD,
            quota = foodQuota,
            quotaTag = FeedPanelTags.FOOD_QUOTA,
            canSubmit = canSubmitFood,
            buttonTag = FeedPanelTags.FOOD_BUTTON,
            onSubmit = onSubmitFood,
        )
        FeedKindSection(
            kind = FeedKind.KNOWLEDGE,
            quota = knowledgeQuota,
            quotaTag = FeedPanelTags.KNOWLEDGE_QUOTA,
            canSubmit = canSubmitKnowledge,
            buttonTag = FeedPanelTags.KNOWLEDGE_BUTTON,
            onSubmit = onSubmitKnowledge,
        ) {
            OutlinedTextField(
                value = knowledgeDraft,
                onValueChange = onKnowledgeDraftChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("写一点想教它的") },
                singleLine = false,
                maxLines = 6,
            )
        }
        FeedKindSection(
            kind = FeedKind.EMOTION,
            quota = emotionQuota,
            quotaTag = FeedPanelTags.EMOTION_QUOTA,
            canSubmit = canSubmitEmotion,
            buttonTag = FeedPanelTags.EMOTION_BUTTON,
            onSubmit = onSubmitEmotion,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
                modifier = Modifier.fillMaxWidth(),
            ) {
                FeedEmotionKind.entries.forEach { kind ->
                    val selected = emotionKind == kind
                    Text(
                        text = FeedSubmissionRules.emotionTitle(kind),
                        color = if (selected) KelinColor.accent else KelinColor.textSecondary,
                        fontSize = KelinTypography.label.size,
                        modifier = Modifier
                            .clip(RoundedCornerShape(KelinRadius.small))
                            .background(
                                if (selected) KelinColor.primaryTint.copy(alpha = 0.2f)
                                else KelinColor.surfaceSecondary,
                            )
                            .clickable { onEmotionKindChange(kind) }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(KelinSpacing.compact))
            OutlinedTextField(
                value = emotionNote,
                onValueChange = onEmotionNoteChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("原因（可选）") },
                singleLine = true,
            )
        }
    }
}

@Composable
private fun FeedKindSection(
    kind: FeedKind,
    quota: QuotaChipModel?,
    quotaTag: String,
    canSubmit: Boolean,
    buttonTag: String,
    onSubmit: () -> Unit,
    content: @Composable (() -> Unit)? = null,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = FeedPresentationRules.title(kind),
                color = KelinColor.textPrimary,
                fontSize = KelinTypography.cardTitle.size,
            )
            if (quota != null) {
                Text(
                    text = quota.text,
                    color = if (quota.isExhausted) {
                        KelinColor.textSecondary
                    } else {
                        KelinColor.primaryTint
                    },
                    fontSize = KelinTypography.label.size,
                    modifier = Modifier.testTag(quotaTag),
                )
            }
        }
        if (content != null) {
            Spacer(modifier = Modifier.height(KelinSpacing.compact))
            content()
        }
        Spacer(modifier = Modifier.height(KelinSpacing.compact))
        Text(
            text = FeedPresentationRules.submitLabel(kind),
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.label.size,
            modifier = Modifier
                .alpha(if (canSubmit) 1f else 0.4f)
                .clip(RoundedCornerShape(KelinRadius.small))
                .background(KelinColor.accent.copy(alpha = if (canSubmit) 0.9f else 0.35f))
                .clickable(enabled = canSubmit, onClick = onSubmit)
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag(buttonTag),
        )
    }
}
