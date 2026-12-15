package com.kelin.app.feature.wizard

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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelin.app.domain.model.WizardKind
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinConstrainedContentWidth
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography

object WizardHubTags {
    const val SCREEN: String = "wizard_hub"
    const val STATUS: String = "wizard_hub_status"
    const val ENTRY_PREFIX: String = "wizard_hub_entry_"
    const val MOTTO: String = "wizard_hub_motto"
}

private data class WizardEntryVisualSpec(
    val tint: Color,
    val cornerRadius: Dp,
    val minHeight: Dp,
    val borderOpacity: Float,
    val tagGap: Dp,
    val tagPadding: Dp,
)

private fun visualSpec(kind: WizardKind): WizardEntryVisualSpec = when (kind) {
    WizardKind.PEACH -> WizardEntryVisualSpec(
        tint = KelinColor.accentWarm,
        cornerRadius = 22.dp,
        minHeight = 148.dp,
        borderOpacity = 0.25f,
        tagGap = 16.dp,
        tagPadding = 16.dp,
    )
    WizardKind.ZIWEI -> WizardEntryVisualSpec(
        tint = KelinColor.accent,
        cornerRadius = 20.dp,
        minHeight = 132.dp,
        borderOpacity = 0.30f,
        tagGap = 12.dp,
        tagPadding = 14.dp,
    )
    WizardKind.DIVINATION -> WizardEntryVisualSpec(
        tint = Color(0xFF2DD4BF),
        cornerRadius = 22.dp,
        minHeight = 148.dp,
        borderOpacity = 0.25f,
        tagGap = 16.dp,
        tagPadding = 16.dp,
    )
    WizardKind.TAROT -> WizardEntryVisualSpec(
        tint = Color(0xFF38BDF8),
        cornerRadius = 22.dp,
        minHeight = 148.dp,
        borderOpacity = 0.25f,
        tagGap = 16.dp,
        tagPadding = 16.dp,
    )
}

/**
 * Wizard tab root aligned 1:1 with iOS WizardView.
 * Four entries + motto card. No form opens until a spirit is present.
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
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = WizardHub.PAGE_TITLE,
                    color = KelinColor.textPrimary,
                    fontSize = KelinTypography.pageTitle.size,
                    lineHeight = KelinTypography.pageTitle.lineHeight,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = KelinSpacing.pageHorizontal)
                    .padding(top = 12.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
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
                WizardMottoCard()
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
    val spec = visualSpec(entry.kind)
    val shape = RoundedCornerShape(spec.cornerRadius)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = spec.minHeight)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF181D2A), Color(0xFF141724)),
                ),
            )
            .border(1.dp, spec.tint.copy(alpha = spec.borderOpacity), shape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .testTag(WizardHubTags.ENTRY_PREFIX + entry.kind.name.lowercase()),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 32.dp, y = 32.dp)
                .size(176.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(spec.tint.copy(alpha = 0.16f), Color.Transparent),
                    ),
                ),
        )
        if (entry.watermark.isNotEmpty()) {
            Text(
                text = entry.watermark,
                color = spec.tint.copy(alpha = 0.05f),
                fontSize = 104.sp,
                fontFamily = FontFamily.Serif,
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 12.dp),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    spec.tint.copy(alpha = 0.30f),
                                    spec.tint.copy(alpha = 0.10f),
                                ),
                            ),
                        )
                        .border(1.dp, spec.tint.copy(alpha = 0.35f), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    when (entry.kind) {
                        WizardKind.PEACH -> WizardLotusIcon(color = spec.tint, size = 26.dp)
                        WizardKind.ZIWEI -> WizardStarIcon(color = spec.tint, size = 26.dp)
                        WizardKind.DIVINATION -> WizardFramesIcon(color = spec.tint, size = 26.dp)
                        WizardKind.TAROT -> WizardCardsIcon(color = spec.tint, size = 26.dp)
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = entry.title,
                            color = KelinColor.textPrimary,
                            fontSize = KelinTypography.pageTitle.size,
                            lineHeight = KelinTypography.pageTitle.lineHeight,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.5.sp,
                        )
                        if (entry.badge.isNotEmpty()) {
                            Text(
                                text = entry.badge,
                                color = spec.tint,
                                fontSize = KelinTypography.label.size,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(spec.tint.copy(alpha = 0.15f))
                                    .border(1.dp, spec.tint.copy(alpha = 0.30f), CircleShape)
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Text(
                        text = entry.subtitle,
                        color = KelinColor.textSecondary,
                        fontSize = KelinTypography.secondary.size,
                        lineHeight = KelinTypography.secondary.lineHeight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(KelinColor.surfaceSecondary.copy(alpha = 0.9f))
                        .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "→",
                        color = KelinColor.textSecondary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            if (entry.tags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(spec.tagGap))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color.White.copy(alpha = 0.05f)),
                )
                Spacer(modifier = Modifier.height(spec.tagPadding))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    entry.tags.forEach { tag ->
                        Text(
                            text = tag,
                            color = KelinColor.textSecondary,
                            fontSize = KelinTypography.label.size,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(KelinColor.surfaceSecondary.copy(alpha = 0.8f))
                                .border(1.dp, Color.White.copy(alpha = 0.05f), CircleShape)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WizardMottoCard() {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF191C28), Color(0xFF141620), Color(0xFF111219)),
                ),
            )
            .border(1.dp, KelinColor.accent.copy(alpha = 0.20f), shape)
            .testTag(WizardHubTags.MOTTO),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp)
                .height(1.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            KelinColor.accentWarm.copy(alpha = 0.35f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                KelinColor.accentWarm.copy(alpha = 0.20f),
                                KelinColor.surfaceSecondary.copy(alpha = 0.90f),
                                KelinColor.accent.copy(alpha = 0.20f),
                            ),
                        ),
                    )
                    .border(1.dp, KelinColor.accentWarm.copy(alpha = 0.30f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                WizardSparkleIcon(color = KelinColor.accentWarm, size = 18.dp)
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = WizardHub.MOTTO_TITLE,
                        color = KelinColor.textPrimary,
                        fontSize = KelinTypography.secondary.size,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.4.sp,
                    )
                    Text(
                        text = WizardHub.MOTTO_BADGE,
                        color = KelinColor.accentWarm,
                        fontSize = KelinTypography.label.size,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(KelinColor.accentWarm.copy(alpha = 0.10f))
                            .border(1.dp, KelinColor.accentWarm.copy(alpha = 0.30f), CircleShape)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
                Text(
                    text = WizardHub.MOTTO_BODY,
                    color = KelinColor.textSecondary,
                    fontSize = KelinTypography.label.size,
                    lineHeight = 20.sp,
                    letterSpacing = 0.4.sp,
                )
            }
        }
    }
}
