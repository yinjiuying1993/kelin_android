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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinConstrainedContentWidth
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography

object WizardHubTags {
    const val SCREEN: String = "wizard_hub"
    const val STATUS: String = "wizard_hub_status"
    const val ENTRY_PREFIX: String = "wizard_hub_entry_"
}

/**
 * Wizard tab root (A5X-T30).
 * Four entries only. No form until a spirit is present.
 */
@Composable
fun WizardHubScreen(
    canOpen: Boolean,
    statusLine: String?,
    onOpen: (WizardKind) -> Unit,
    modifier: Modifier = Modifier,
) {
    KelinConstrainedContentWidth(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(KelinColor.backgroundBase)
                .testTag(WizardHubTags.SCREEN),
        ) {
            Text(
                text = WizardHub.PAGE_TITLE,
                color = KelinColor.textPrimary,
                fontSize = KelinTypography.pageTitle.size,
                lineHeight = KelinTypography.pageTitle.lineHeight,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = KelinSpacing.pageHorizontal)
                    .padding(top = KelinSpacing.compact, bottom = KelinSpacing.small)
                    .heightIn(min = KelinSize.pageHeaderHeight),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = KelinSpacing.pageHorizontal)
                    .padding(bottom = KelinSpacing.standard),
                verticalArrangement = Arrangement.spacedBy(KelinSpacing.standard),
            ) {
                if (statusLine != null) {
                    Text(
                        text = statusLine,
                        color = KelinColor.textSecondary,
                        fontSize = KelinTypography.secondary.size,
                        lineHeight = KelinTypography.secondary.lineHeight,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(WizardHubTags.STATUS),
                    )
                }
                WizardHub.ENTRIES.forEach { entry ->
                    WizardEntryCardView(
                        entry = entry,
                        enabled = canOpen,
                        onClick = { onOpen(entry.kind) },
                    )
                }
                Spacer(modifier = Modifier.height(KelinSpacing.small))
            }
        }
    }
}

@Composable
private fun WizardEntryCardView(
    entry: WizardEntryCard,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val titleColor = if (enabled) KelinColor.textPrimary else KelinColor.textSecondary
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 96.dp)
            .clip(RoundedCornerShape(KelinRadius.standard))
            .background(KelinColor.surfacePrimary)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(KelinSpacing.standard)
            .testTag(WizardHubTags.ENTRY_PREFIX + entry.kind.name.lowercase()),
    ) {
        Text(
            text = entry.title,
            color = titleColor,
            fontSize = KelinTypography.cardTitle.size,
            lineHeight = KelinTypography.cardTitle.lineHeight,
        )
        Spacer(modifier = Modifier.height(KelinSpacing.small))
        Text(
            text = entry.subtitle,
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.secondary.size,
            lineHeight = KelinTypography.secondary.lineHeight,
        )
    }
}
