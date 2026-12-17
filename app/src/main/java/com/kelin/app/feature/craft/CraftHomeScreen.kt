package com.kelin.app.feature.craft

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelin.app.core.error.ErrorCopy
import com.kelin.app.domain.model.CraftSkillSummary
import com.kelin.app.domain.model.CraftTreasury
import com.kelin.app.domain.model.SpiritStage
import com.kelin.app.ui.theme.KelinColor
import com.kelin.app.ui.theme.KelinConstrainedContentWidth
import com.kelin.app.ui.theme.KelinRadius
import com.kelin.app.ui.theme.KelinSize
import com.kelin.app.ui.theme.KelinSpacing
import com.kelin.app.ui.theme.KelinTypography
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Composable
internal fun CraftHomeScreen(
    model: CraftFeatureModel,
    spiritStage: SpiritStage = SpiritStage.WHELP,
    scope: CoroutineScope,
    onRedeem: () -> Unit,
    onTeach: () -> Unit,
    onSkill: (CraftSkillSummary) -> Unit,
    modifier: Modifier = Modifier,
) {
    val updates by model.updates.collectAsState()
    updates

    val listState = rememberLazyListState()
    LaunchedEffect(model, listState) {
        snapshotFlow {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            last >= info.totalItemsCount - 2 && info.totalItemsCount > 0
        }.distinctUntilChanged().collect { nearEnd ->
            if (nearEnd) model.loadMore()
        }
    }

    val treasury = model.treasury
    val empty = CraftHomePresentation.showEmptyTeach(model.listState, model.isLoading, model.loadError)
    val listed = CraftHomePresentation.showSkillList(model.listState, model.skills.size)

    KelinConstrainedContentWidth(
        modifier = modifier
            .fillMaxSize()
            .background(KelinColor.backgroundBase)
            .testTag("craft_home"),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(KelinSize.pageHeaderHeight),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = CraftHomePresentation.PAGE_TITLE,
                    color = KelinColor.textPrimary,
                    fontSize = KelinTypography.pageTitle.size,
                    lineHeight = KelinTypography.pageTitle.lineHeight,
                    fontWeight = FontWeight.Medium,
                )
            }

            model.loadError?.let { error ->
                val copy = ErrorCopy.app(error)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = KelinSpacing.pageHorizontal)
                        .padding(bottom = 4.dp)
                        .clip(RoundedCornerShape(KelinRadius.small))
                        .background(KelinColor.surfacePrimary)
                        .padding(KelinSpacing.compact)
                        .testTag("craft_home_error"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = copy.title,
                            color = KelinColor.textPrimary,
                            fontSize = KelinTypography.secondary.size,
                            lineHeight = KelinTypography.secondary.lineHeight,
                        )
                        Text(
                            text = copy.message,
                            color = KelinColor.textSecondary,
                            fontSize = KelinTypography.label.size,
                            lineHeight = KelinTypography.label.lineHeight,
                        )
                    }
                    TextButton(onClick = { scope.launch { model.refresh() } }) {
                        Text(
                            text = CraftHomePresentation.RETRY,
                            color = KelinColor.accent,
                            fontSize = KelinTypography.label.size,
                        )
                    }
                }
            }

            Box(Modifier.weight(1f)) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = KelinSpacing.pageHorizontal,
                        end = KelinSpacing.pageHorizontal,
                        top = 8.dp,
                        bottom = if (empty) KelinSpacing.section else 12.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(KelinSpacing.standard),
                ) {
                    item {
                        TreasuryCard(treasury = treasury, onClick = onRedeem)
                    }
                    if (empty) {
                        item {
                            SkillsHeader(
                                count = 0,
                                trailing = CraftHomePresentation.EMPTY_BADGE,
                                wideTracking = true,
                            )
                        }
                        item {
                            CraftEmptyTeachSection(
                                spiritStage = spiritStage,
                                onTeach = onTeach,
                            )
                        }
                    } else if (listed) {
                        item {
                            SkillsHeader(
                                count = model.skills.size,
                                trailing = CraftHomePresentation.LIST_SORT_HINT,
                                wideTracking = false,
                            )
                        }
                        items(model.skills, key = { it.id }) { skill ->
                            SkillCard(skill = skill, onClick = { onSkill(skill) })
                        }
                        item {
                            Text(
                                text = "✎  ${CraftHomePresentation.FOOTER_HINT}",
                                color = KelinColor.textSecondary.copy(alpha = 0.6f),
                                fontSize = KelinTypography.label.size,
                                lineHeight = KelinTypography.label.lineHeight,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp, bottom = 8.dp),
                            )
                        }
                    }
                }

                if (CraftHomePresentation.showLoadingOverlay(model.isLoading, model.skills.size)) {
                    CircularProgressIndicator(
                        color = KelinColor.accent,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .testTag("craft_home_loading"),
                    )
                }
            }

            if (listed) {
                // iOS CraftView.bottomBar: top 8 + VStack spacing 10 before RoomDockView.
                CraftTeachPrimaryButton(
                    onClick = onTeach,
                    modifier = Modifier
                        .padding(horizontal = KelinSpacing.pageHorizontal)
                        .padding(top = 8.dp, bottom = 10.dp),
                    testTag = "craft_home_teach",
                )
            }
        }
    }
}

@Composable
private fun TreasuryCard(
    treasury: CraftTreasury,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(KelinRadius.standard))
            .background(KelinColor.surfacePrimary)
            .border(1.dp, KelinColor.borderSubtle, RoundedCornerShape(KelinRadius.standard))
            .clickable(onClick = onClick)
            .testTag("craft_treasury_card")
            .semantics {
                contentDescription =
                    "${CraftHomePresentation.TREASURY_TITLE} ${treasury.points} ${CraftHomePresentation.POINTS_UNIT}，${CraftHomePresentation.redeemGapLine(treasury.redeemGap)}"
            },
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 32.dp, y = (-32).dp)
                .size(128.dp)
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

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(KelinSpacing.standard),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // iOS uses SF Symbol leaf.fill @ 17pt semibold accent.
                    Canvas(modifier = Modifier.size(17.dp)) {
                        val w = size.width
                        val h = size.height
                        val leaf = Path().apply {
                            moveTo(w * 0.52f, h * 0.08f)
                            cubicTo(w * 0.95f, h * 0.28f, w * 0.92f, h * 0.72f, w * 0.52f, h * 0.96f)
                            cubicTo(w * 0.12f, h * 0.72f, w * 0.08f, h * 0.28f, w * 0.52f, h * 0.08f)
                            close()
                        }
                        drawPath(leaf, color = KelinColor.accent)
                        drawLine(
                            color = KelinColor.accent.copy(alpha = 0.55f),
                            start = Offset(w * 0.52f, h * 0.22f),
                            end = Offset(w * 0.52f, h * 0.88f),
                            strokeWidth = 1.2f,
                        )
                    }
                    Text(
                        text = CraftHomePresentation.TREASURY_TITLE,
                        color = KelinColor.textSecondary,
                        fontSize = KelinTypography.body.size,
                        lineHeight = KelinTypography.body.lineHeight,
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = "${CraftHomePresentation.TREASURY_ACTION} ›",
                    color = KelinColor.textSecondary,
                    fontSize = KelinTypography.secondary.size,
                    lineHeight = KelinTypography.secondary.lineHeight,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "${treasury.points}",
                        color = KelinColor.textPrimary,
                        fontSize = KelinTypography.largeTitle.size,
                        lineHeight = KelinTypography.largeTitle.lineHeight,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = CraftHomePresentation.POINTS_UNIT,
                        color = KelinColor.textSecondary,
                        fontSize = KelinTypography.body.size,
                        lineHeight = KelinTypography.body.lineHeight,
                        modifier = Modifier.padding(bottom = 3.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = CraftHomePresentation.redeemGapLine(treasury.redeemGap),
                    color = KelinColor.accentCold,
                    fontSize = KelinTypography.secondary.size,
                    lineHeight = KelinTypography.secondary.lineHeight,
                    textAlign = TextAlign.End,
                )
            }

            CraftCapsuleProgressBar(
                progress = CraftHomePresentation.treasuryProgress(treasury),
                height = 6.dp,
            )
        }
    }
}

@Composable
private fun SkillsHeader(count: Int, trailing: String, wideTracking: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = CraftHomePresentation.SKILLS_HEADER,
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.cardTitle.size,
            lineHeight = KelinTypography.cardTitle.lineHeight,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = CraftHomePresentation.itemsLabel(count),
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.label.size,
            lineHeight = KelinTypography.label.lineHeight,
            modifier = Modifier
                .clip(CircleShape)
                .background(KelinColor.surfaceSecondary)
                .padding(horizontal = 8.dp, vertical = 2.dp),
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = trailing,
            color = KelinColor.textSecondary.copy(alpha = if (wideTracking) 0.85f else 0.8f),
            fontSize = KelinTypography.label.size,
            lineHeight = KelinTypography.label.lineHeight,
            letterSpacing = if (wideTracking) 1.sp else 0.sp,
        )
    }
}

@Composable
private fun SkillCard(skill: CraftSkillSummary, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(KelinRadius.standard))
            .background(KelinColor.surfacePrimary)
            .border(1.dp, KelinColor.borderSubtle, RoundedCornerShape(KelinRadius.standard))
            .clickable(onClick = onClick)
            .padding(KelinSpacing.standard)
            .testTag("craft_skill_${skill.id}")
            .semantics { contentDescription = CraftHomePresentation.skillAccessibility(skill) },
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = skill.title,
                        color = KelinColor.textPrimary,
                        fontSize = KelinTypography.cardTitle.size,
                        lineHeight = KelinTypography.cardTitle.lineHeight,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Text(
                        text = CraftHomePresentation.visibilityLabel(skill.isPublic),
                        color = if (skill.isPublic) KelinColor.accent else KelinColor.textSecondary,
                        fontSize = KelinTypography.label.size,
                        lineHeight = KelinTypography.label.lineHeight,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (skill.isPublic) KelinColor.accentSurface else KelinColor.surfaceSecondary,
                            )
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = CraftHomePresentation.rankOrFallback(skill.rankName),
                        color = if (skill.isPublic) KelinColor.accentWarm else KelinColor.textSecondary,
                        fontSize = KelinTypography.label.size,
                        lineHeight = KelinTypography.label.lineHeight,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                if (skill.isPublic) {
                                    KelinColor.accentWarm.copy(alpha = 0.15f)
                                } else {
                                    KelinColor.surfaceSecondary
                                },
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                    Text(
                        text = "•",
                        color = KelinColor.textSecondary.copy(alpha = 0.55f),
                        fontSize = KelinTypography.label.size,
                    )
                    Text(
                        text = CraftHomePresentation.pointsLine(skill.points),
                        color = KelinColor.textSecondary,
                        fontSize = KelinTypography.secondary.size,
                        lineHeight = KelinTypography.secondary.lineHeight,
                    )
                }
            }

            Text(
                text = "›",
                color = KelinColor.textSecondary.copy(alpha = 0.6f),
                fontSize = 18.sp,
                modifier = Modifier.padding(top = 2.dp),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color.White.copy(alpha = 0.05f)),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = CraftHomePresentation.lastTaughtLine(skill.updatedAt),
                color = KelinColor.textSecondary,
                fontSize = KelinTypography.label.size,
                lineHeight = KelinTypography.label.lineHeight,
                modifier = Modifier.weight(1f),
            )
            if (!skill.atMaxRank) {
                CraftHomePresentation.nextRankGapLine(skill.pointsToNext)?.let {
                    Text(
                        text = it,
                        color = KelinColor.accentCold,
                        fontSize = KelinTypography.label.size,
                        lineHeight = KelinTypography.label.lineHeight,
                    )
                }
            }
        }
    }
}

@Composable
internal fun CraftSpiritRequiredScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(KelinColor.backgroundBase)
            .padding(KelinSpacing.section)
            .testTag("craft_spirit_required"),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = CraftHomePresentation.SPIRIT_GATE_TITLE,
            color = KelinColor.textPrimary,
            fontSize = KelinTypography.pageTitle.size,
            lineHeight = KelinTypography.pageTitle.lineHeight,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = com.kelin.app.domain.rules.V3SpiritGateCopy.craftBlocked.message,
            color = KelinColor.textSecondary,
            fontSize = KelinTypography.body.size,
            lineHeight = KelinTypography.body.lineHeight,
            textAlign = TextAlign.Center,
        )
    }
}
