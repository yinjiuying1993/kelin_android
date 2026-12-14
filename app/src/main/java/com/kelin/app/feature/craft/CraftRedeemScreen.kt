package com.kelin.app.feature.craft

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinConstrainedContentWidth
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
internal fun CraftRedeemScreen(
    model: CraftRedeemModel,
    scope: CoroutineScope,
    offline: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val updates by model.updates.collectAsState()
    updates

    LaunchedEffect(model) {
        model.isOffline = offline
        model.load()
    }
    LaunchedEffect(offline) { model.isOffline = offline }
    BackHandler(onBack = onBack)

    val treasury = model.treasury
    val progress = CraftHomePresentation.treasuryProgress(treasury)
    val progressPercent = (progress * 100f).roundToInt()

    KelinConstrainedContentWidth(
        modifier = modifier
            .fillMaxSize()
            .background(KelinColor.backgroundBase)
            .testTag("craft_redeem"),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            CraftPageHeader(
                title = CraftRedeemPresentation.PAGE_TITLE,
                onBack = onBack,
                backTitle = CraftRedeemPresentation.BACK,
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = KelinSpacing.pageHorizontal)
                    .padding(top = 8.dp, bottom = KelinSpacing.section),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (model.isLoading && model.status == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = KelinColor.accent)
                    }
                }

                model.loadError?.let { error ->
                    val copy = ErrorCopy.app(error)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(KelinRadius.small))
                            .background(KelinColor.surfaceSecondary.copy(alpha = 0.9f))
                            .padding(KelinSpacing.standard),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = copy.message,
                            color = KelinColor.accentWarm,
                            fontSize = KelinTypography.secondary.size,
                        )
                        TextButton(onClick = { scope.launch { model.load() } }) {
                            Text(CraftRedeemPresentation.RETRY, color = KelinColor.accent)
                        }
                    }
                }

                model.statusMessage?.let { message ->
                    Text(
                        text = message,
                        color = KelinColor.accentWarm,
                        fontSize = KelinTypography.secondary.size,
                    )
                }

                // Points Hero Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(KelinRadius.standard))
                        .background(KelinColor.surfacePrimary),
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 40.dp, y = (-40).dp)
                            .size(176.dp)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        KelinColor.accent.copy(alpha = 0.14f),
                                        Color.Transparent,
                                    ),
                                ),
                                shape = CircleShape,
                            ),
                    )
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(KelinSpacing.standard),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = CraftRedeemPresentation.HERO_TITLE,
                                    color = KelinColor.textSecondary,
                                    fontSize = KelinTypography.secondary.size,
                                )
                                Spacer(Modifier.weight(1f))
                                Text(
                                    text = CraftRedeemPresentation.HERO_BADGE,
                                    color = KelinColor.accentCold,
                                    fontSize = KelinTypography.label.size,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(KelinColor.surfaceSecondary)
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(top = 12.dp, bottom = 16.dp),
                            ) {
                                Text(
                                    text = "${treasury.points}",
                                    color = KelinColor.textPrimary,
                                    fontSize = 42.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = CraftHomePresentation.POINTS_UNIT,
                                    color = KelinColor.textSecondary,
                                    fontSize = KelinTypography.cardTitle.size,
                                    modifier = Modifier.padding(bottom = 6.dp),
                                )
                            }

                            CraftCapsuleProgressBar(progress = progress, height = 8.dp)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "距 ${treasury.redeemThreshold} 还差 ${treasury.redeemGap} 分",
                                    color = KelinColor.accent,
                                    fontSize = KelinTypography.label.size,
                                )
                                Spacer(Modifier.weight(1f))
                                Text(
                                    text = "$progressPercent% / ${treasury.redeemThreshold}",
                                    color = KelinColor.textSecondary,
                                    fontSize = KelinTypography.label.size,
                                )
                            }
                        }

                        Text(
                            text = CraftRedeemPresentation.heroFootnote(treasury.redeemThreshold),
                            color = KelinColor.textSecondary,
                            fontSize = KelinTypography.secondary.size,
                            lineHeight = KelinTypography.secondary.lineHeight,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(KelinColor.surfaceSecondary.copy(alpha = 0.4f))
                                .padding(horizontal = KelinSpacing.standard, vertical = 12.dp),
                        )
                    }
                }

                // Doll showcase card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(KelinRadius.standard))
                        .background(KelinColor.surfacePrimary)
                        .padding(KelinSpacing.standard),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = CraftRedeemPresentation.DOLL_SECTION_TITLE,
                            color = KelinColor.textPrimary,
                            fontSize = KelinTypography.cardTitle.size,
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = CraftRedeemPresentation.DOLL_BADGE,
                            color = KelinColor.textSecondary,
                            fontSize = KelinTypography.label.size,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(KelinColor.surfaceSecondary)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(144.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        KelinColor.surfaceSecondary,
                                        KelinColor.accentSurface.copy(alpha = 0.6f),
                                    ),
                                ),
                            ),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            KelinColor.surfacePrimary.copy(alpha = 0.35f),
                                            KelinColor.surfacePrimary,
                                        ),
                                    ),
                                ),
                        )
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = CraftRedeemPresentation.DOLL_BANNER_TITLE,
                                color = KelinColor.textPrimary.copy(alpha = 0.9f),
                                fontSize = KelinTypography.label.size,
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = CraftRedeemPresentation.DOLL_BANNER_SUBTITLE,
                                color = KelinColor.accentWarm,
                                fontSize = KelinTypography.label.size,
                            )
                        }
                    }

                    BulletRow(CraftRedeemPresentation.DOLL_BULLET_1)
                    BulletRow(CraftRedeemPresentation.DOLL_BULLET_2)
                }

                // Redeem channel card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(KelinRadius.standard))
                        .background(KelinColor.surfacePrimary)
                        .padding(KelinSpacing.standard),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = CraftRedeemPresentation.CHANNEL_TITLE,
                            color = KelinColor.textPrimary,
                            fontSize = KelinTypography.cardTitle.size,
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = model.statusLabel,
                            color = KelinColor.textSecondary,
                            fontSize = KelinTypography.label.size,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(KelinColor.surfaceSecondary)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(KelinColor.surfaceSecondary.copy(alpha = 0.7f))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = CraftRedeemPresentation.CHANNEL_GUIDE_TITLE,
                            color = KelinColor.accentWarm,
                            fontSize = KelinTypography.label.size,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = CraftRedeemPresentation.channelGuideBody(treasury.redeemThreshold),
                            color = KelinColor.textSecondary,
                            fontSize = KelinTypography.secondary.size,
                            lineHeight = KelinTypography.secondary.lineHeight,
                        )
                    }

                    val canContact = model.isEligibleForContact && !model.hasCompletedRedeem
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(KelinSize.primaryButtonHeight)
                            .clip(RoundedCornerShape(KelinRadius.small))
                            .background(if (canContact) KelinColor.accent else KelinColor.surfaceSecondary)
                            .clickable(enabled = canContact, role = Role.Button) {
                                /* Contact is a server-side handoff placeholder, matching iOS. */
                            }
                            .testTag("craft_redeem_contact"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = model.contactTitle,
                            color = if (canContact) {
                                KelinColor.textPrimary
                            } else {
                                KelinColor.textSecondary.copy(alpha = 0.5f)
                            },
                            fontSize = KelinTypography.cardTitle.size,
                            fontWeight = FontWeight.Medium,
                        )
                    }

                    Text(
                        text = CraftRedeemPresentation.WORKING_HOURS,
                        color = KelinColor.textSecondary.copy(alpha = 0.7f),
                        fontSize = KelinTypography.label.size,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // Boundary note
                Text(
                    text = CraftRedeemPresentation.BOUNDARY_NOTE,
                    color = KelinColor.textSecondary.copy(alpha = 0.6f),
                    fontSize = KelinTypography.label.size,
                    lineHeight = KelinTypography.label.lineHeight,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun BulletRow(text: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .size(6.dp)
                .background(KelinColor.accent, CircleShape),
        )
        Text(
            text = text,
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.secondary.size,
            lineHeight = KelinTypography.secondary.lineHeight,
        )
    }
}
