package com.kelin.app.feature.wizard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import com.kelin.app.core.error.AppError
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.rules.WizardResultBlock
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinConstrainedContentWidth
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography

object WizardResultTags {
    const val SCREEN: String = "wizard_result"
    const val BACK: String = "wizard_result_back"
    const val BLOCK_PREFIX: String = "wizard_result_block_"
}

/**
 * Result page (A5X-T33).
 * Each block shows only its own text. Back returns to the form.
 */
@Composable
fun WizardResultScreen(
    kind: WizardKind,
    presented: WizardPresentedResult,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    readingLoading: Boolean = false,
    readingError: AppError? = null,
    onRetryReading: (() -> Unit)? = null,
) {
    val title = WizardHub.ENTRIES.first { it.kind == kind }.title
    KelinConstrainedContentWidth(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(KelinColor.backgroundBase)
                .testTag(WizardResultTags.SCREEN),
        ) {
            RowHeader(title = title, onBack = onBack)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = KelinSpacing.pageHorizontal)
                    .padding(top = KelinSpacing.compact, bottom = KelinSpacing.section),
                verticalArrangement = Arrangement.spacedBy(KelinSpacing.standard),
            ) readingContent@{
                if (readingLoading) {
                    Text("正在读取解读…", color = KelinColor.textSecondary)
                    return@readingContent
                }
                if (readingError != null) {
                    val message = if (readingError == AppError.NotFound) "这条记录已不存在。"
                    else ErrorCopy.app(readingError).message
                    Text(message, color = KelinColor.textSecondary)
                    onRetryReading?.let { TextButton(onClick = it) { Text("重试读取解读") } }
                    return@readingContent
                }
                presented.gradeLine?.let { grade ->
                    ResultLine(
                        title = "签级",
                        text = grade,
                        placeholder = presented.gradePlaceholder,
                        tag = WizardResultTags.BLOCK_PREFIX + "grade",
                    )
                }
                presented.movingLineTitle?.let { moving ->
                    Text(
                        text = moving,
                        color = KelinColor.textSecondary,
                        fontSize = KelinTypography.secondary.size,
                    )
                }
                if (presented.primaryName != null || presented.changedName != null) {
                    presented.primaryName?.let {
                        ResultLine(
                            title = "本卦",
                            text = it,
                            placeholder = presented.primaryPlaceholder,
                            tag = WizardResultTags.BLOCK_PREFIX + "primary",
                        )
                    }
                    presented.changedName?.let {
                        ResultLine(
                            title = "变卦",
                            text = it,
                            placeholder = presented.changedPlaceholder,
                            tag = WizardResultTags.BLOCK_PREFIX + "changed",
                        )
                    }
                }
                presented.cardLines.forEachIndexed { index, line ->
                    Text(
                        text = line,
                        color = KelinColor.textPrimary,
                        fontSize = KelinTypography.body.size,
                        modifier = Modifier.testTag(WizardResultTags.BLOCK_PREFIX + "card_$index"),
                    )
                }
                presented.blocks.forEachIndexed { index, block ->
                    ResultBlockCard(block = block, tag = WizardResultTags.BLOCK_PREFIX + index)
                }
            }
        }
    }
}

@Composable
private fun RowHeader(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = KelinSize.pageHeaderHeight)
            .padding(horizontal = KelinSpacing.pageHorizontal),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "返回",
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.body.size,
            modifier = Modifier
                .clip(RoundedCornerShape(KelinRadius.small))
                .clickable(role = Role.Button, onClick = onBack)
                .padding(horizontal = KelinSpacing.small, vertical = KelinSpacing.xSmall)
                .testTag(WizardResultTags.BACK),
        )
        Text(
            text = title,
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.pageTitle.size,
            lineHeight = KelinTypography.pageTitle.lineHeight,
            modifier = Modifier
                .weight(1f)
                .padding(start = KelinSpacing.small),
        )
    }
}

@Composable
private fun ResultBlockCard(block: WizardResultBlock, tag: String) {
    ResultLine(
        title = block.title,
        text = block.text,
        placeholder = block.placeholder,
        tag = tag,
    )
}

@Composable
private fun ResultLine(
    title: String,
    text: String,
    placeholder: Boolean,
    tag: String,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(KelinRadius.standard))
            .background(KelinColor.surfaceSecondary)
            .padding(KelinSpacing.standard)
            .testTag(tag),
    ) {
        Text(
            text = title,
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.label.size,
        )
        Spacer(modifier = Modifier.height(KelinSpacing.small))
        Text(
            text = text,
            color = if (placeholder) KelinColor.textSecondary else KelinColor.textPrimary,
            fontSize = KelinTypography.body.size,
            lineHeight = KelinTypography.body.lineHeight,
        )
    }
}
