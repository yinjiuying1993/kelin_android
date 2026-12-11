package com.kelin.app.feature.wizard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import com.kelin.app.core.error.AppError
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.domain.rules.WizardSubmitRules
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinConstrainedContentWidth
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography

object WizardWaitingTags {
    const val SCREEN: String = "wizard_waiting"
    const val LINE: String = "wizard_waiting_line"
    const val RETRY: String = "wizard_waiting_retry"
}

/**
 * Waiting page (A5X-T32).
 * There is no back control. A retry button appears only for replayable failures.
 */
@Composable
fun WizardWaitingScreen(
    kind: WizardKind,
    failure: AppError?,
    showsRetry: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = WizardHub.ENTRIES.first { it.kind == kind }.title
    val line = WizardSubmitRules.waitingLine(failure)
    KelinConstrainedContentWidth(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(KelinColor.backgroundEdge)
                .padding(horizontal = KelinSpacing.pageHorizontal)
                .testTag(WizardWaitingTags.SCREEN),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = title,
                color = KelinColor.textPrimary,
                fontSize = KelinTypography.pageTitle.size,
                lineHeight = KelinTypography.pageTitle.lineHeight,
            )
            Spacer(modifier = Modifier.height(KelinSpacing.section))
            if (line.isNotEmpty()) {
                Text(
                    text = line,
                    color = KelinColor.textPrimary,
                    fontSize = KelinTypography.body.size,
                    lineHeight = KelinTypography.body.lineHeight,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(WizardWaitingTags.LINE),
                )
            }
            if (showsRetry) {
                Spacer(modifier = Modifier.height(KelinSpacing.standard))
                Text(
                    text = "再试一次",
                    color = KelinColor.textPrimary,
                    fontSize = KelinTypography.body.size,
                    modifier = Modifier
                        .heightIn(min = KelinSize.secondaryButtonHeight)
                        .clip(RoundedCornerShape(KelinRadius.small))
                        .background(KelinColor.accent.copy(alpha = 0.9f))
                        .clickable(role = Role.Button, onClick = onRetry)
                        .padding(horizontal = KelinSpacing.standard, vertical = KelinSpacing.compact)
                        .testTag(WizardWaitingTags.RETRY),
                )
            }
        }
    }
}
