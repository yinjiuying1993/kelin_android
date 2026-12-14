package com.kelin.app.feature.launch

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography

internal object ConsentSheetTags {
    const val SHEET = "consent_document_sheet"
    const val CLOSE_BUTTON = "consent_document_close"
}

/**
 * Mirrors iOS `ConsentDocumentSheet.swift`:
 * bottom sheet presenting User Agreement or Privacy Policy with version header and structured headings/paragraphs.
 */
@Composable
internal fun ConsentDocumentSheet(
    kind: ConsentDocumentKind,
    version: String = ConsentDocuments.CURRENT_VERSION,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(KelinColor.backgroundEdge.copy(alpha = 0.65f))
                .clickable(onClick = onDismiss),
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(0.88f)
                    .clip(RoundedCornerShape(topStart = KelinRadius.large, topEnd = KelinRadius.large))
                    .background(KelinColor.backgroundBase)
                    .clickable(enabled = false) {}
                    .navigationBarsPadding()
                    .testTag(ConsentSheetTags.SHEET),
            ) {
                // Drag indicator
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(36.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(KelinColor.textSecondary.copy(alpha = 0.35f)),
                    )
                }

                // Header bar matching iOS inline navigationTitle + "关闭" confirmationAction
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = KelinSize.pageHeaderHeight)
                        .padding(horizontal = KelinSpacing.pageHorizontal),
                ) {
                    Text(
                        text = kind.title,
                        color = KelinColor.textPrimary,
                        fontSize = KelinTypography.cardTitle.size,
                        lineHeight = KelinTypography.cardTitle.lineHeight,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.align(Alignment.Center),
                    )
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .testTag(ConsentSheetTags.CLOSE_BUTTON),
                    ) {
                        Text(
                            text = "关闭",
                            color = KelinColor.accent,
                            fontSize = KelinTypography.body.size,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }

                // Scrollable legal blocks
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(
                            horizontal = KelinSpacing.pageHorizontal,
                            vertical = KelinSpacing.section,
                        ),
                    verticalArrangement = Arrangement.spacedBy(KelinSpacing.standard),
                ) {
                    Text(
                        text = "版本 $version",
                        color = KelinColor.textSecondary,
                        fontSize = KelinTypography.secondary.size,
                        lineHeight = KelinTypography.secondary.lineHeight,
                    )

                    kind.blocks.forEach { block ->
                        when (block) {
                            is LegalBlock.Heading -> {
                                Text(
                                    text = block.text,
                                    color = KelinColor.textPrimary,
                                    fontSize = KelinTypography.cardTitle.size,
                                    lineHeight = KelinTypography.cardTitle.lineHeight,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            is LegalBlock.Paragraph -> {
                                Text(
                                    text = block.text,
                                    color = KelinColor.textSecondary,
                                    fontSize = KelinTypography.body.size,
                                    lineHeight = KelinTypography.body.lineHeight,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
