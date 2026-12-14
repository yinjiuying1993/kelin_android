package com.kelin.app.feature.launch

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinLayout
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography

internal object AgreementTags {
    const val SCREEN = "agreement_screen"
    const val START_BUTTON = "agreement_start_button"
    const val CHECKBOX = "agreement_checkbox"
    const val USER_AGREEMENT_LINK = "agreement_user_agreement_link"
    const val PRIVACY_POLICY_LINK = "agreement_privacy_policy_link"
}

/**
 * Standalone Agreement screen mirroring iOS `AgreementView.swift`:
 * `DormantCoreMark`, brand title/subtitle, bottom primary button ("开始孵化"),
 * single-checkbox consent row with clickable 《用户协议》 and 《隐私政策》 sheets.
 */
@Composable
internal fun AgreementScreen(
    isAccepted: Boolean,
    onToggleAccepted: () -> Unit,
    onStartHatch: () -> Unit,
    isSubmitting: Boolean = false,
    errorMessage: String? = null,
    onRetry: (() -> Unit)? = null,
    documentVersion: String = ConsentDocuments.CURRENT_VERSION,
    modifier: Modifier = Modifier,
) {
    var presentedDocument by remember { mutableStateOf<ConsentDocumentKind?>(null) }
    val canSubmit = isAccepted && !isSubmitting

    KelinScreenBackground(
        modifier = modifier.testTag(AgreementTags.SCREEN),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.heightIn(min = KelinSpacing.largeSection).weight(0.55f))

            DormantCoreMark(
                modifier = Modifier.padding(bottom = KelinSpacing.section),
            )

            Text(
                text = "寄灵",
                color = KelinColor.textPrimary,
                fontSize = KelinTypography.largeTitle.size,
                lineHeight = KelinTypography.largeTitle.lineHeight,
                letterSpacing = 4.sp,
            )

            Text(
                text = "相处，会在身上留下痕迹",
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.secondary.size,
                lineHeight = KelinTypography.secondary.lineHeight,
                modifier = Modifier.padding(top = KelinSpacing.small),
            )

            Spacer(modifier = Modifier.weight(1f))

            Column(
                modifier = Modifier
                    .widthIn(max = KelinLayout.standardContentWidth)
                    .fillMaxWidth()
                    .padding(horizontal = KelinSpacing.pageHorizontal)
                    .padding(bottom = KelinSpacing.standard),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AgreementPrimaryButton(
                    text = "开始孵化",
                    isEnabled = canSubmit,
                    isLoading = isSubmitting,
                    onClick = onStartHatch,
                    modifier = Modifier.testTag(AgreementTags.START_BUTTON),
                )

                ConsentRow(
                    isAccepted = isAccepted,
                    onToggle = onToggleAccepted,
                    onOpenDocument = { presentedDocument = it },
                    modifier = Modifier.padding(top = KelinSpacing.standard),
                )

                if (errorMessage != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = KelinSpacing.standard),
                        horizontalArrangement = Arrangement.spacedBy(
                            KelinSpacing.compact,
                            Alignment.CenterHorizontally,
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = errorMessage,
                            color = KelinColor.danger,
                            fontSize = KelinTypography.secondary.size,
                            lineHeight = KelinTypography.secondary.lineHeight,
                        )
                        if (onRetry != null) {
                            Text(
                                text = "再试一次",
                                color = KelinColor.textPrimary,
                                fontSize = KelinTypography.secondary.size,
                                lineHeight = KelinTypography.secondary.lineHeight,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier
                                    .clickable(role = Role.Button, onClick = onRetry)
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    presentedDocument?.let { kind ->
        ConsentDocumentSheet(
            kind = kind,
            version = documentVersion,
            onDismiss = { presentedDocument = null },
        )
    }
}

@Composable
private fun AgreementPrimaryButton(
    text: String,
    isEnabled: Boolean,
    isLoading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(KelinRadius.small)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(KelinSize.primaryButtonHeight)
            .clip(shape)
            .background(if (isEnabled) KelinColor.accent else KelinColor.surfaceSecondary)
            .then(
                if (!isEnabled) {
                    Modifier.border(1.dp, KelinColor.borderSubtle, shape)
                } else {
                    Modifier
                },
            )
            .clickable(enabled = isEnabled, role = Role.Button, onClick = onClick)
            .alpha(if (isLoading) 0.92f else 1f),
        contentAlignment = Alignment.Center,
    ) {
        if (isLoading) {
            KelinLoadingDots(color = KelinColor.textPrimary)
        } else {
            Text(
                text = text,
                color = if (isEnabled) KelinColor.textPrimary else KelinColor.textSecondary.copy(alpha = 0.6f),
                fontSize = KelinTypography.body.size,
                lineHeight = KelinTypography.body.lineHeight,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun ConsentRow(
    isAccepted: Boolean,
    onToggle: () -> Unit,
    onOpenDocument: (ConsentDocumentKind) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = KelinSize.minimumTouchTarget),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (isAccepted) KelinColor.accent else KelinColor.surfaceSecondary)
                .border(
                    width = 1.dp,
                    color = if (isAccepted) KelinColor.accent else KelinColor.borderSubtle,
                    shape = RoundedCornerShape(6.dp),
                )
                .clickable(role = Role.Checkbox, onClick = onToggle)
                .semantics {
                    contentDescription = "我已阅读并同意用户协议和隐私政策"
                    selected = isAccepted
                }
                .testTag(AgreementTags.CHECKBOX),
            contentAlignment = Alignment.Center,
        ) {
            if (isAccepted) {
                Canvas(modifier = Modifier.size(12.dp)) {
                    val path = Path().apply {
                        moveTo(size.width * 0.14f, size.height * 0.52f)
                        lineTo(size.width * 0.42f, size.height * 0.80f)
                        lineTo(size.width * 0.88f, size.height * 0.22f)
                    }
                    drawPath(
                        path = path,
                        color = KelinColor.textPrimary,
                        style = Stroke(
                            width = 2.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = "我已阅读并同意",
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.secondary.size,
                lineHeight = KelinTypography.secondary.lineHeight,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable(onClick = onToggle),
            )
            Text(
                text = "《用户协议》",
                color = KelinColor.accent,
                fontSize = KelinTypography.secondary.size,
                lineHeight = KelinTypography.secondary.lineHeight,
                maxLines = 1,
                modifier = Modifier
                    .clickable(role = Role.Button) { onOpenDocument(ConsentDocumentKind.USER_AGREEMENT) }
                    .padding(horizontal = 2.dp)
                    .testTag(AgreementTags.USER_AGREEMENT_LINK),
            )
            Text(
                text = "和",
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.secondary.size,
                lineHeight = KelinTypography.secondary.lineHeight,
                maxLines = 1,
                modifier = Modifier.clickable(onClick = onToggle),
            )
            Text(
                text = "《隐私政策》",
                color = KelinColor.accent,
                fontSize = KelinTypography.secondary.size,
                lineHeight = KelinTypography.secondary.lineHeight,
                maxLines = 1,
                modifier = Modifier
                    .clickable(role = Role.Button) { onOpenDocument(ConsentDocumentKind.PRIVACY_POLICY) }
                    .padding(horizontal = 2.dp)
                    .testTag(AgreementTags.PRIVACY_POLICY_LINK),
            )
        }
    }
}
