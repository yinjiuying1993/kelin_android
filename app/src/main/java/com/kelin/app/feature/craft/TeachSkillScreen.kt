package com.kelin.app.feature.craft

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.kelin.app.core.error.CraftWriteInvalidField
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
internal fun TeachSkillScreen(
    form: TeachSkillFormModel,
    scope: CoroutineScope,
    onBack: () -> Unit,
    onSelfTest: () -> Unit,
    onCreated: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var tick by remember { mutableIntStateOf(0) }
    tick
    val editable = TeachSkillPresentation.canEdit(form.impartPhase)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(KelinColor.backgroundBase)
            .imePadding()
            .testTag("craft_teach"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = KelinSpacing.pageHorizontal, vertical = KelinSpacing.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onBack, enabled = editable) { Text(TeachSkillPresentation.BACK) }
            Text(
                TeachSkillPresentation.PAGE_TITLE,
                style = MaterialTheme.typography.titleLarge,
                color = KelinColor.textPrimary,
                modifier = Modifier.weight(1f),
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = KelinSpacing.pageHorizontal)
                .padding(bottom = KelinSpacing.compact),
            verticalArrangement = Arrangement.spacedBy(KelinSpacing.standard),
        ) {
            FormCard(invalid = form.highlightedField == CraftWriteInvalidField.TITLE) {
                Row {
                    Text(TeachSkillPresentation.TITLE_LABEL + " *", color = KelinColor.textPrimary)
                    Spacer(Modifier.weight(1f))
                    Text(TeachSkillPresentation.titleCounter(form.draft.title), color = KelinColor.textSecondary)
                }
                OutlinedTextField(
                    value = form.draft.title,
                    onValueChange = {
                        form.updateTitle(it)
                        tick++
                    },
                    enabled = editable,
                    placeholder = { Text(TeachSkillPresentation.TITLE_PLACEHOLDER) },
                    modifier = Modifier.fillMaxWidth().testTag("craft_teach_title"),
                    singleLine = true,
                )
            }
            FormCard(invalid = form.highlightedField == CraftWriteInvalidField.KEYWORDS) {
                Text(TeachSkillPresentation.KEYWORDS_LABEL + " *", color = KelinColor.textPrimary)
                OutlinedTextField(
                    value = form.draft.keywords,
                    onValueChange = {
                        form.updateKeywords(it)
                        tick++
                    },
                    enabled = editable,
                    placeholder = { Text(TeachSkillPresentation.KEYWORDS_PLACEHOLDER) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(96.dp)
                        .testTag("craft_teach_keywords"),
                )
                Text(TeachSkillPresentation.KEYWORDS_HINT, color = KelinColor.textSecondary)
            }
            FormCard(invalid = form.highlightedField == CraftWriteInvalidField.DETAIL) {
                Text(TeachSkillPresentation.DETAIL_LABEL + " *", color = KelinColor.textPrimary)
                OutlinedTextField(
                    value = form.draft.description,
                    onValueChange = {
                        form.updateDescription(it)
                        tick++
                    },
                    enabled = editable,
                    placeholder = { Text(TeachSkillPresentation.DETAIL_PLACEHOLDER) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .testTag("craft_teach_detail"),
                )
            }
            FormCard(invalid = form.highlightedField == CraftWriteInvalidField.REFERENCE_LINKS) {
                Text(TeachSkillPresentation.LINKS_LABEL, color = KelinColor.textPrimary)
                OutlinedTextField(
                    value = form.draft.referenceLinks,
                    onValueChange = {
                        form.updateReferenceLinks(it)
                        tick++
                    },
                    enabled = editable,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .testTag("craft_teach_links"),
                )
                Text(TeachSkillPresentation.LINKS_HINT, color = KelinColor.textSecondary)
            }
            Text(TeachSkillPresentation.PRIVACY_NOTE, color = KelinColor.textSecondary)
            form.submitErrorMessage?.let { message ->
                Text(
                    message,
                    color = KelinColor.textPrimary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(KelinRadius.small))
                        .background(KelinColor.surfaceSecondary)
                        .padding(KelinSpacing.compact)
                        .testTag("craft_teach_error"),
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = KelinSpacing.pageHorizontal)
                .padding(bottom = KelinSpacing.standard, top = KelinSpacing.small),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(
                    onClick = onSelfTest,
                    enabled = editable,
                    modifier = Modifier.weight(1f).testTag("craft_teach_self_test"),
                ) {
                    Text(TeachSkillPresentation.SELF_TEST)
                }
                Button(
                    onClick = {
                        scope.launch {
                            val created = form.submit()
                            tick++
                            if (created != null) {
                                form.resetDraft()
                                onCreated()
                            }
                        }
                    },
                    enabled = editable,
                    modifier = Modifier.weight(1f).height(KelinSize.primaryButtonHeight).testTag("craft_teach_submit"),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (form.impartPhase == TeachSkillImpartPhase.TEACHING ||
                            form.impartPhase == TeachSkillImpartPhase.RECORDING_KEYWORDS
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.height(18.dp),
                                strokeWidth = 2.dp,
                            )
                        }
                        Text(TeachSkillPresentation.impartButtonTitle(form.impartPhase))
                    }
                }
            }
            Text(
                TeachSkillPresentation.SELF_TEST_HINT,
                color = KelinColor.textSecondary.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun FormCard(invalid: Boolean, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(KelinRadius.standard))
            .background(if (invalid) KelinColor.surfaceSecondary else KelinColor.surfacePrimary)
            .then(
                if (invalid) {
                    Modifier.border(1.5.dp, KelinColor.accentWarm.copy(alpha = 0.85f), RoundedCornerShape(KelinRadius.standard))
                } else {
                    Modifier
                },
            )
            .padding(KelinSpacing.standard),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = { content() },
    )
}
