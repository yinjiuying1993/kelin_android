package com.kelin.app.feature.craft

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kelin.app.core.error.CraftWriteInvalidField
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinConstrainedContentWidth
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography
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
    val updates by form.updates.collectAsState()
    updates
    val editable = TeachSkillPresentation.canEdit(form.impartPhase)

    KelinConstrainedContentWidth(
        modifier = modifier
            .fillMaxSize()
            .background(KelinColor.backgroundBase)
            .imePadding()
            .testTag("craft_teach"),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            CraftPageHeader(
                title = TeachSkillPresentation.PAGE_TITLE,
                onBack = onBack,
                backTitle = TeachSkillPresentation.BACK,
                backEnabled = editable,
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = KelinSpacing.pageHorizontal)
                    .padding(top = 8.dp, bottom = KelinSpacing.compact),
                verticalArrangement = Arrangement.spacedBy(KelinSpacing.standard),
            ) {
                FormCard(invalid = form.highlightedField == CraftWriteInvalidField.TITLE) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FieldLabel(TeachSkillPresentation.TITLE_LABEL, required = true)
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = TeachSkillPresentation.titleCounter(form.draft.title),
                            color = KelinColor.textSecondary,
                            fontSize = KelinTypography.label.size,
                            lineHeight = KelinTypography.label.lineHeight,
                        )
                    }
                    CraftInlineInput(
                        value = form.draft.title,
                        onValueChange = { form.updateTitle(it) },
                        placeholder = TeachSkillPresentation.TITLE_PLACEHOLDER,
                        enabled = editable,
                        singleLine = true,
                        minHeight = KelinSize.inputMinimumHeight,
                        modifier = Modifier.testTag("craft_teach_title"),
                    )
                    HintRow(TeachSkillPresentation.TITLE_PLACEHOLDER)
                }

                FormCard(invalid = form.highlightedField == CraftWriteInvalidField.KEYWORDS) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FieldLabel(TeachSkillPresentation.KEYWORDS_LABEL, required = true)
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "公开灌注 · 第七艺",
                            color = KelinColor.textSecondary,
                            fontSize = KelinTypography.label.size,
                            lineHeight = KelinTypography.label.lineHeight,
                        )
                    }
                    CraftInlineInput(
                        value = form.draft.keywords,
                        onValueChange = { form.updateKeywords(it) },
                        placeholder = TeachSkillPresentation.KEYWORDS_PLACEHOLDER,
                        enabled = editable,
                        singleLine = false,
                        minHeight = 96.dp,
                        modifier = Modifier.testTag("craft_teach_keywords"),
                    )
                    HintRow(TeachSkillPresentation.KEYWORDS_HINT)
                }

                FormCard(invalid = form.highlightedField == CraftWriteInvalidField.DETAIL) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FieldLabel(TeachSkillPresentation.DETAIL_LABEL, required = true)
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "公开灌注 · 第七艺",
                            color = KelinColor.textSecondary,
                            fontSize = KelinTypography.label.size,
                            lineHeight = KelinTypography.label.lineHeight,
                        )
                    }
                    CraftInlineInput(
                        value = form.draft.description,
                        onValueChange = { form.updateDescription(it) },
                        placeholder = TeachSkillPresentation.DETAIL_PLACEHOLDER,
                        enabled = editable,
                        singleLine = false,
                        minHeight = 120.dp,
                        modifier = Modifier.testTag("craft_teach_detail"),
                    )
                    HintRow(TeachSkillPresentation.DETAIL_PLACEHOLDER)
                }

                FormCard(invalid = form.highlightedField == CraftWriteInvalidField.REFERENCE_LINKS) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FieldLabel(TeachSkillPresentation.LINKS_LABEL, required = false)
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "选填",
                            color = KelinColor.textSecondary,
                            fontSize = KelinTypography.label.size,
                        )
                    }
                    CraftInlineInput(
                        value = form.draft.referenceLinks,
                        onValueChange = { form.updateReferenceLinks(it) },
                        placeholder = "每行一个链接",
                        enabled = editable,
                        singleLine = false,
                        minHeight = 72.dp,
                        modifier = Modifier.testTag("craft_teach_links"),
                    )
                    HintRow(TeachSkillPresentation.LINKS_HINT)
                }

                Text(
                    text = TeachSkillPresentation.PRIVACY_NOTE,
                    color = KelinColor.textSecondary,
                    fontSize = KelinTypography.label.size,
                    lineHeight = KelinTypography.label.lineHeight,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                )

                form.submitErrorMessage?.let { message ->
                    Text(
                        text = message,
                        color = KelinColor.textPrimary,
                        fontSize = KelinTypography.secondary.size,
                        lineHeight = KelinTypography.secondary.lineHeight,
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
                    .background(KelinColor.backgroundBase),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(KelinColor.borderSubtle),
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = KelinSpacing.pageHorizontal)
                        .padding(top = 10.dp, bottom = KelinSpacing.standard),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(7f)
                                .height(KelinSize.primaryButtonHeight)
                                .clip(RoundedCornerShape(KelinRadius.small))
                                .background(KelinColor.surfaceSecondary)
                                .clickable(enabled = editable, role = Role.Button, onClick = onSelfTest)
                                .testTag("craft_teach_self_test"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = TeachSkillPresentation.SELF_TEST,
                                color = KelinColor.textPrimary.copy(alpha = if (editable) 1f else 0.5f),
                                fontSize = KelinTypography.body.size,
                                lineHeight = KelinTypography.body.lineHeight,
                                fontWeight = FontWeight.Medium,
                            )
                        }

                        val submitBg = when (form.impartPhase) {
                            TeachSkillImpartPhase.COMPLETED -> KelinColor.accentWarm.copy(alpha = 0.85f)
                            else -> KelinColor.accent
                        }
                        Box(
                            modifier = Modifier
                                .weight(5f)
                                .height(KelinSize.primaryButtonHeight)
                                .clip(RoundedCornerShape(KelinRadius.small))
                                .background(submitBg)
                                .clickable(enabled = editable, role = Role.Button) {
                                    scope.launch {
                                        val created = form.submit()
                                        if (created != null) {
                                            form.resetDraft()
                                            onCreated()
                                        }
                                    }
                                }
                                .testTag("craft_teach_submit"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (form.impartPhase == TeachSkillImpartPhase.TEACHING ||
                                    form.impartPhase == TeachSkillImpartPhase.RECORDING_KEYWORDS
                                ) {
                                    CircularProgressIndicator(
                                        color = KelinColor.textPrimary,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Text(
                                    text = TeachSkillPresentation.impartButtonTitle(form.impartPhase),
                                    color = KelinColor.textPrimary,
                                    fontSize = KelinTypography.body.size,
                                    lineHeight = KelinTypography.body.lineHeight,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }

                    Text(
                        text = TeachSkillPresentation.SELF_TEST_HINT,
                        color = KelinColor.textSecondary.copy(alpha = 0.7f),
                        fontSize = KelinTypography.label.size,
                        lineHeight = KelinTypography.label.lineHeight,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun FieldLabel(title: String, required: Boolean) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.cardTitle.size,
            lineHeight = KelinTypography.cardTitle.lineHeight,
            fontWeight = FontWeight.Medium,
        )
        if (required) {
            Text(
                text = "*",
                color = KelinColor.accent,
                fontSize = KelinTypography.label.size,
            )
        }
    }
}

@Composable
private fun HintRow(text: String) {
    Text(
        text = text,
        color = KelinColor.textSecondary,
        fontSize = KelinTypography.label.size,
        lineHeight = KelinTypography.label.lineHeight,
        modifier = Modifier.padding(top = 6.dp),
    )
}

@Composable
private fun CraftInlineInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    enabled: Boolean,
    singleLine: Boolean,
    minHeight: Dp,
    modifier: Modifier = Modifier,
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        singleLine = singleLine,
        textStyle = TextStyle(
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.body.size,
            lineHeight = KelinTypography.body.lineHeight,
        ),
        cursorBrush = SolidColor(KelinColor.accent),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .padding(vertical = 8.dp),
        decorationBox = { inner ->
            Box(contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = KelinColor.textSecondary.copy(alpha = 0.65f),
                        fontSize = KelinTypography.body.size,
                        lineHeight = KelinTypography.body.lineHeight,
                    )
                }
                inner()
            }
        },
    )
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
                    Modifier.border(
                        1.5.dp,
                        KelinColor.accentWarm.copy(alpha = 0.85f),
                        RoundedCornerShape(KelinRadius.standard),
                    )
                } else {
                    Modifier
                },
            )
            .padding(KelinSpacing.standard),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = { content() },
    )
}
