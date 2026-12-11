package com.kelin.app.feature.pact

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.kelin.app.domain.model.PactQuestion
import com.kelin.app.domain.model.PactTheme
import com.kelin.app.domain.rules.PactPresentationRules
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography

object PactPanelTags {
    const val PANEL = "pact_panel"
    const val PHASE = "pact_phase"
    const val CREATE = "pact_create"
    const val SESSION = "pact_session"
    const val ANSWER = "pact_answer"
    const val SKIP = "pact_skip"
    const val QUESTION = "pact_question"
}

@Composable
fun PactPanel(
    phaseTitle: String,
    theme: PactTheme,
    onThemeChange: (PactTheme) -> Unit,
    titleDraft: String,
    onTitleChange: (String) -> Unit,
    answerDraft: String,
    onAnswerChange: (String) -> Unit,
    currentQuestion: PactQuestion?,
    canCreate: Boolean,
    canOpenSession: Boolean,
    canAnswer: Boolean,
    canSkip: Boolean,
    onCreate: () -> Unit,
    onOpenSession: () -> Unit,
    onAnswer: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(KelinRadius.standard))
            .background(KelinColor.surfacePrimary)
            .padding(KelinSpacing.standard)
            .testTag(PactPanelTags.PANEL),
        verticalArrangement = Arrangement.spacedBy(KelinSpacing.compact),
    ) {
        Text(
            text = PactPresentationRules.title,
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.cardTitle.size,
        )
        Text(
            text = phaseTitle,
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.label.size,
            modifier = Modifier.testTag(PactPanelTags.PHASE),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(KelinSpacing.compact)) {
            ThemeChip(
                label = PactPresentationRules.themeTitle(PactTheme.INTERVIEW),
                selected = theme == PactTheme.INTERVIEW,
                onClick = { onThemeChange(PactTheme.INTERVIEW) },
            )
            ThemeChip(
                label = PactPresentationRules.themeTitle(PactTheme.NOTES),
                selected = theme == PactTheme.NOTES,
                onClick = { onThemeChange(PactTheme.NOTES) },
            )
        }
        OutlinedTextField(
            value = titleDraft,
            onValueChange = onTitleChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("共学标题") },
            singleLine = true,
        )
        ActionChip(
            label = PactPresentationRules.createLabel,
            enabled = canCreate,
            tag = PactPanelTags.CREATE,
            onClick = onCreate,
        )
        ActionChip(
            label = PactPresentationRules.sessionLabel,
            enabled = canOpenSession,
            tag = PactPanelTags.SESSION,
            onClick = onOpenSession,
        )
        if (currentQuestion != null) {
            Text(
                text = currentQuestion.text,
                color = KelinColor.textPrimary,
                fontSize = KelinTypography.body.size,
                modifier = Modifier.testTag(PactPanelTags.QUESTION),
            )
            OutlinedTextField(
                value = answerDraft,
                onValueChange = onAnswerChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("写下回答") },
                singleLine = false,
                maxLines = 6,
            )
            ActionChip(
                label = PactPresentationRules.answerLabel,
                enabled = canAnswer,
                tag = PactPanelTags.ANSWER,
                onClick = onAnswer,
            )
        }
        Spacer(modifier = Modifier.height(KelinSpacing.xSmall))
        ActionChip(
            label = PactPresentationRules.skipLabel,
            enabled = canSkip,
            tag = PactPanelTags.SKIP,
            onClick = onSkip,
        )
    }
}

@Composable
private fun ThemeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Text(
        text = label,
        color = if (selected) KelinColor.accent else KelinColor.textSecondary,
        fontSize = KelinTypography.label.size,
        modifier = Modifier
            .clip(RoundedCornerShape(KelinRadius.small))
            .background(
                if (selected) KelinColor.primaryTint.copy(alpha = 0.2f)
                else KelinColor.surfaceSecondary,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    )
}

@Composable
private fun ActionChip(
    label: String,
    enabled: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    Text(
        text = label,
        color = KelinColor.textPrimary,
        fontSize = KelinTypography.label.size,
        modifier = Modifier
            .alpha(if (enabled) 1f else 0.4f)
            .clip(RoundedCornerShape(KelinRadius.small))
            .background(KelinColor.accent.copy(alpha = if (enabled) 0.9f else 0.35f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(tag),
    )
}
